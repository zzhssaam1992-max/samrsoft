const { app, BrowserWindow, session, shell, Menu } = require('electron');
const path = require('path');

const APP_URL = 'https://dr-hatem.com';
app.setAppUserModelId('com.hussamsoft.shabwa.wounded');

let mainWin = null;

function createWindow() {
  Menu.setApplicationMenu(null);

  // Auto-grant native Windows pop-up notifications & media permissions
  session.defaultSession.setPermissionRequestHandler((webContents, permission, callback) => {
    if (permission === 'notifications' || permission === 'media' || permission === 'fullscreen' || permission === 'clipboard-sanitized-write') {
      return callback(true);
    }
    callback(false);
  });
  session.defaultSession.setPermissionCheckHandler((webContents, permission) => {
    if (permission === 'notifications' || permission === 'media') return true;
    return false;
  });

  mainWin = new BrowserWindow({
    width: 1320,
    height: 840,
    minWidth: 960,
    minHeight: 650,
    title: 'حسام سوفت — نظام إدارة الجرحى والمستشفيات | قوات دفاع شبوة',
    icon: path.join(__dirname, 'assets', 'icon.ico'),
    backgroundColor: '#0c2e1f',
    autoHideMenuBar: true,
    webPreferences: {
      nodeIntegration: false,
      contextIsolation: true,
      spellcheck: false
    }
  });

  mainWin.maximize();

  mainWin.webContents.setWindowOpenHandler(({ url }) => {
    if (url.startsWith('https://dr-hatem.com') || url.startsWith('blob:') || url.startsWith('about:')) {
      return { action: 'allow' };
    }
    shell.openExternal(url);
    return { action: 'deny' };
  });

  mainWin.webContents.on('did-finish-load', () => {
    mainWin.webContents.executeJavaScript(`
      (function(){
        ['pwaInstallBanner','btnInstallAppTop','btnInstallAppLogin'].forEach(function(id){
          var el = document.getElementById(id); if (el) el.classList.add('hidden');
        });
      })();
    `).catch(() => {});
  });

  mainWin.webContents.on('did-fail-load', (event, errorCode, errorDescription, validatedURL, isMainFrame) => {
    if (!isMainFrame) return;
    const offlineHtml = encodeURIComponent(`<!DOCTYPE html><html lang="ar" dir="rtl"><head><meta charset="UTF-8"><style>
      body{margin:0;background:#0c2e1f;color:#fff;font-family:Tahoma,sans-serif;display:flex;align-items:center;justify-content:center;height:100vh;text-align:center;}
      .card{background:#14452f;border:2px solid #c89b3c;border-radius:16px;padding:30px;max-width:420px;}
      h2{color:#f3e6c8;margin-top:0;}p{color:#d7e2dc;line-height:1.8;}
      button{background:#c89b3c;color:#111;border:none;border-radius:10px;padding:12px 26px;font-weight:bold;font-size:15px;cursor:pointer;margin-top:12px;}
    </style></head><body><div class="card"><h2>📡 لا يوجد اتصال بالإنترنت</h2>
      <p>تعذر الاتصال بالنظام على <b>dr-hatem.com</b>.<br>تحقق من اتصال الإنترنت ثم اضغط إعادة المحاولة.</p>
      <button onclick="location.href='${APP_URL}'">🔄 إعادة المحاولة الآن</button></div></body></html>`);
    mainWin.loadURL('data:text/html;charset=utf-8,' + offlineHtml);
  });

  mainWin.loadURL(APP_URL);
}

const gotLock = app.requestSingleInstanceLock();
if (!gotLock) {
  app.quit();
} else {
  app.on('second-instance', () => {
    if (mainWin) {
      if (mainWin.isMinimized()) mainWin.restore();
      mainWin.focus();
    }
  });
  app.whenReady().then(createWindow);
  app.on('window-all-closed', () => {
    if (process.platform !== 'darwin') app.quit();
  });
}
