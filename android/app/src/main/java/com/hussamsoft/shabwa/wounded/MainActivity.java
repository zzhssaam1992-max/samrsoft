package com.hussamsoft.shabwa.wounded;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.concurrent.atomic.AtomicInteger;

public class MainActivity extends Activity {

    private static final String APP_URL = "https://dr-hatem.com";
    private static final String CHANNEL_ID = "shabwa_wounded_alerts_v1";
    private static final int FILE_CHOOSER_REQ = 1001;
    private static final int NOTIF_PERM_REQ = 1002;
    private static final AtomicInteger NOTIF_SEQ = new AtomicInteger(100);

    private WebView webView;
    private ProgressBar progressBar;
    private ValueCallback<Uri[]> filePathCallback;

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        createNotificationChannel();
        requestNotificationPermissionIfNeeded();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0c2e1f"));

        webView = new WebView(this);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        root.addView(webView);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        FrameLayout.LayoutParams pbParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                10,
                Gravity.TOP
        );
        progressBar.setLayoutParams(pbParams);
        progressBar.setMax(100);
        progressBar.setVisibility(View.GONE);
        root.addView(progressBar);

        setContentView(root);

        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setAllowFileAccess(true);
        ws.setAllowContentAccess(true);
        ws.setJavaScriptCanOpenWindowsAutomatically(true);
        ws.setSupportMultipleWindows(false);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        ws.setBuiltInZoomControls(false);
        ws.setDisplayZoomControls(false);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        ws.setUserAgentString(ws.getUserAgentString() + " HussamSoftShabwaApp/15.5");

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);

        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();
                String host = uri.getHost();
                if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) {
                    if (host != null && (host.endsWith("dr-hatem.com") || host.equals("localhost") || host.equals("127.0.0.1"))) {
                        return false;
                    }
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (Exception ignored) {}
                    return true;
                }
                if ("tel".equalsIgnoreCase(scheme) || "mailto".equalsIgnoreCase(scheme) || "whatsapp".equalsIgnoreCase(scheme)) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (Exception ignored) {}
                    return true;
                }
                return false;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                progressBar.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progressBar.setVisibility(View.GONE);
                injectNativeBridgeHooks(view);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    showOfflinePage(view);
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progressBar.setProgress(newProgress);
                if (newProgress >= 100) {
                    progressBar.setVisibility(View.GONE);
                }
            }

            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                try {
                    Intent intent = params.createIntent();
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    if (params.getAcceptTypes() != null && params.getAcceptTypes().length > 0 && params.getAcceptTypes()[0].length() > 0) {
                        intent.setType("*/*");
                    } else {
                        intent.setType("*/*");
                    }
                    startActivityForResult(Intent.createChooser(intent, "اختر ملفاً أو صورة"), FILE_CHOOSER_REQ);
                } catch (Exception e) {
                    filePathCallback = null;
                    Toast.makeText(MainActivity.this, "تعذر فتح منتقي الملفات", Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }

            @Override
            public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
                return super.onJsAlert(view, url, message, result);
            }
        });

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition, String mimeType, long contentLength) {
                if (url == null) return;
                if (url.startsWith("blob:") || url.startsWith("data:")) {
                    String safeName = "HussamSoft_File_" + System.currentTimeMillis() + guessExt(mimeType);
                    String js = "javascript:(function(){" +
                            "fetch('" + url.replace("'", "\\'") + "').then(r=>r.blob()).then(b=>{" +
                            "var fr=new FileReader();fr.onloadend=function(){" +
                            "var d=String(fr.result||'');var idx=d.indexOf(',');" +
                            "if(idx>0&&window.AndroidBridge){window.AndroidBridge.saveFile(d.slice(idx+1),'" + safeName + "','" + (mimeType != null ? mimeType : "application/octet-stream") + "');}" +
                            "};fr.readAsDataURL(b);}).catch(function(){});})();";
                    webView.loadUrl(js);
                } else {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    } catch (Exception ignored) {}
                }
            }
        });

        handleIntentNotification(getIntent());
        webView.loadUrl(APP_URL);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntentNotification(intent);
    }

    private void handleIntentNotification(Intent intent) {
        if (intent == null) return;
        final String notifId = intent.getStringExtra("notifId");
        if (notifId != null && !notifId.isEmpty() && webView != null) {
            webView.postDelayed(new Runnable() {
                @Override
                public void run() {
                    webView.evaluateJavascript(
                            "if(typeof handleNotificationClick==='function'&&window.currentUser){handleNotificationClick('" + notifId.replace("'", "") + "');}",
                            null
                    );
                }
            }, 600);
        }
    }

    private void injectNativeBridgeHooks(WebView view) {
        String js = "(function(){" +
                "if(window.__hsAndroidHooked)return;window.__hsAndroidHooked=true;" +
                "var b1=document.getElementById('pwaInstallBanner');if(b1)b1.classList.add('hidden');" +
                "var b2=document.getElementById('btnInstallAppTop');if(b2)b2.classList.add('hidden');" +
                "var b3=document.getElementById('btnInstallAppLogin');if(b3)b3.classList.add('hidden');" +
                "var b4=document.getElementById('btnEnableOsNotifs');if(b4)b4.classList.add('hidden');" +
                "if(typeof v154ShowOsNotification==='function'){" +
                "  var _origOs=v154ShowOsNotification;" +
                "  window.v154ShowOsNotification=function(notif){" +
                "    try{" +
                "      if(window.AndroidBridge&&notif){" +
                "        var disp=(typeof v154NotifMetaDisplay==='function')?v154NotifMetaDisplay(notif):{icon:'🔔',title:'إشعار جديد'};" +
                "        window.AndroidBridge.notify((disp.icon||'')+' '+(disp.title||'دفاع شبوة'),String(notif.message||''),String(notif.id||''));" +
                "      }" +
                "    }catch(e){}" +
                "    try{_origOs(notif);}catch(e){}" +
                "  };" +
                "}" +
                "var _origClick=HTMLAnchorElement.prototype.click;" +
                "HTMLAnchorElement.prototype.click=function(){" +
                "  try{" +
                "    var href=this.getAttribute('href')||'';" +
                "    var dl=this.getAttribute('download')||'';" +
                "    if(window.AndroidBridge&&(href.startsWith('blob:')||href.startsWith('data:'))&&dl){" +
                "      fetch(href).then(function(r){return r.blob();}).then(function(b){" +
                "        var fr=new FileReader();" +
                "        fr.onloadend=function(){" +
                "          var s=String(fr.result||'');var idx=s.indexOf(',');" +
                "          if(idx>0){window.AndroidBridge.saveFile(s.slice(idx+1),dl,b.type||'application/octet-stream');}" +
                "        };" +
                "        fr.readAsDataURL(b);" +
                "      }).catch(function(){});" +
                "      return;" +
                "    }" +
                "  }catch(e){}" +
                "  return _origClick.apply(this,arguments);" +
                "};" +
                "})();";
        view.evaluateJavascript(js, null);
    }

    private void showOfflinePage(WebView view) {
        String offlineHtml = "<!DOCTYPE html><html lang='ar' dir='rtl'><head><meta charset='UTF-8'>" +
                "<meta name='viewport' content='width=device-width,initial-scale=1.0'>" +
                "<style>body{margin:0;background:#0c2e1f;color:#fff;font-family:sans-serif;display:flex;align-items:center;justify-content:center;min-height:100vh;text-align:center;padding:24px;}" +
                ".box{background:#14452f;border:2px solid #c89b3c;border-radius:16px;padding:26px;max-width:360px;width:100%;}" +
                "h2{margin:0 0 10px;color:#f3e6c8;}p{font-size:14px;line-height:1.7;color:#d7e2dc;}" +
                "button{margin-top:16px;background:#c89b3c;color:#111;border:none;border-radius:10px;padding:12px 24px;font-size:15px;font-weight:bold;width:100%;}</style></head>" +
                "<body><div class='box'><h2>📡 لا يوجد اتصال بالإنترنت</h2>" +
                "<p>تعذر الوصول إلى نظام الجرحى والمستشفيات (dr-hatem.com). تحقق من الاتصال بالإنترنت ثم أعد المحاولة.</p>" +
                "<button onclick=\"location.href='" + APP_URL + "'\">🔄 إعادة المحاولة الآن</button></div></body></html>";
        view.loadDataWithBaseURL(null, offlineHtml, "text/html", "UTF-8", null);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    "تنبيهات نظام الجرحى والمستشفيات",
                    NotificationManager.IMPORTANCE_HIGH
            );
            ch.setDescription("إشعارات منبثقة فورية للرسائل والتعاميم والسندات والحالات الجديدة");
            ch.enableLights(true);
            ch.setLightColor(Color.parseColor("#c89b3c"));
            ch.enableVibration(true);
            ch.setVibrationPattern(new long[]{0, 220, 120, 220});
            Uri soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            ch.setSound(soundUri, attrs);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.createNotificationChannel(ch);
            }
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIF_PERM_REQ);
            }
        }
    }

    private String guessExt(String mime) {
        if (mime == null) return ".bin";
        if (mime.contains("pdf")) return ".pdf";
        if (mime.contains("spreadsheet") || mime.contains("excel")) return ".xlsx";
        if (mime.contains("csv")) return ".csv";
        if (mime.contains("json")) return ".json";
        if (mime.contains("png")) return ".png";
        if (mime.contains("jpeg") || mime.contains("jpg")) return ".jpg";
        return ".bin";
    }

    private class AndroidBridge {

        @JavascriptInterface
        public void setOrientation(final String mode) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if ("landscape".equalsIgnoreCase(mode)) {
                        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                    } else if ("portrait".equalsIgnoreCase(mode)) {
                        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
                    } else {
                        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
                    }
                }
            });
        }

        @JavascriptInterface
        public void setFullscreen(final boolean enabled) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        View decor = getWindow().getDecorView();
                        if (enabled) {
                            decor.setSystemUiVisibility(
                                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                    | View.SYSTEM_UI_FLAG_FULLSCREEN
                                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            );
                        } else {
                            decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
                        }
                    } catch (Exception ignored) {}
                }
            });
        }

        @JavascriptInterface
        public void notify(final String title, final String body, final String notifId) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    showHeadsUpNotification(title, body, notifId);
                }
            });
        }

        @JavascriptInterface
        public void saveFile(final String base64Data, final String fileName, final String mimeType) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        byte[] bytes = Base64.decode(base64Data, Base64.DEFAULT);
                        String cleanName = (fileName != null && !fileName.trim().isEmpty())
                                ? fileName.replaceAll("[\\\\/:*?\"<>|]", "_")
                                : ("HussamSoft_" + System.currentTimeMillis() + guessExt(mimeType));
                        String safeMime = (mimeType != null && !mimeType.isEmpty()) ? mimeType : "application/octet-stream";

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            ContentValues cv = new ContentValues();
                            cv.put(MediaStore.Downloads.DISPLAY_NAME, cleanName);
                            cv.put(MediaStore.Downloads.MIME_TYPE, safeMime);
                            cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/HussamSoft");
                            ContentResolver cr = getContentResolver();
                            Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                            if (uri != null) {
                                OutputStream os = cr.openOutputStream(uri);
                                if (os != null) {
                                    os.write(bytes);
                                    os.flush();
                                    os.close();
                                }
                            }
                        } else {
                            File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                            if (!dir.exists()) dir.mkdirs();
                            File out = new File(dir, cleanName);
                            FileOutputStream fos = new FileOutputStream(out);
                            fos.write(bytes);
                            fos.flush();
                            fos.close();
                        }
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Toast.makeText(MainActivity.this, "✅ تم حفظ الملف في التنزيلات: " + cleanName, Toast.LENGTH_LONG).show();
                                showHeadsUpNotification("📥 تم تنزيل الملف", cleanName, "");
                            }
                        });
                    } catch (final Exception e) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Toast.makeText(MainActivity.this, "تعذر حفظ الملف: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            }
                        });
                    }
                }
            }).start();
        }
    }

    private void showHeadsUpNotification(String title, String body, String notifId) {
        try {
            Intent openIntent = new Intent(this, MainActivity.class);
            openIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            if (notifId != null && !notifId.isEmpty()) {
                openIntent.putExtra("notifId", notifId);
            }
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                flags |= PendingIntent.FLAG_IMMUTABLE;
            }
            PendingIntent pi = PendingIntent.getActivity(this, NOTIF_SEQ.incrementAndGet(), openIntent, flags);

            Notification.Builder builder;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder = new Notification.Builder(this, CHANNEL_ID);
            } else {
                builder = new Notification.Builder(this);
                builder.setPriority(Notification.PRIORITY_HIGH);
                builder.setDefaults(Notification.DEFAULT_ALL);
            }

            builder.setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(title != null ? title : "دفاع شبوة - الجرحى")
                    .setContentText(body != null ? body : "")
                    .setStyle(new Notification.BigTextStyle().bigText(body != null ? body : ""))
                    .setAutoCancel(true)
                    .setContentIntent(pi);

            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.notify(NOTIF_SEQ.incrementAndGet(), builder.build());
            }
        } catch (Exception ignored) {}
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_CHOOSER_REQ) {
            if (filePathCallback == null) return;
            Uri[] results = null;
            if (resultCode == Activity.RESULT_OK && data != null) {
                String dataString = data.getDataString();
                if (dataString != null) {
                    results = new Uri[]{Uri.parse(dataString)};
                } else if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    results = new Uri[count];
                    for (int i = 0; i < count; i++) {
                        results[i] = data.getClipData().getItemAt(i).getUri();
                    }
                }
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
