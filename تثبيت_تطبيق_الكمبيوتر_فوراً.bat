@echo off
chcp 65001 >nul
title تثبيت تطبيق نظام الجرحى والمستشفيات — قوات دفاع شبوة
echo ======================================================================
echo    تثبيت تطبيق (دفاع شبوة - الجرحى) على الكمبيوتر بضغطة واحدة
echo ======================================================================
echo.

set "APP_DIR=%LOCALAPPDATA%\HussamSoft_Shabwa_App"
if not exist "%APP_DIR%" mkdir "%APP_DIR%"
copy /Y "%~dp0desktop\assets\icon.ico" "%APP_DIR%\icon.ico" >nul 2>&1

set "BROWSER_EXE="
if exist "%ProgramFiles(x86)%\Microsoft\Edge\Application\msedge.exe" set "BROWSER_EXE=%ProgramFiles(x86)%\Microsoft\Edge\Application\msedge.exe"
if exist "%ProgramFiles%\Microsoft\Edge\Application\msedge.exe" set "BROWSER_EXE=%ProgramFiles%\Microsoft\Edge\Application\msedge.exe"
if not defined BROWSER_EXE if exist "%ProgramFiles%\Google\Chrome\Application\chrome.exe" set "BROWSER_EXE=%ProgramFiles%\Google\Chrome\Application\chrome.exe"
if not defined BROWSER_EXE if exist "%ProgramFiles(x86)%\Google\Chrome\Application\chrome.exe" set "BROWSER_EXE=%ProgramFiles(x86)%\Google\Chrome\Application\chrome.exe"

if not defined BROWSER_EXE (
  echo [خطأ] لم يتم العثور على Microsoft Edge أو Google Chrome.
  pause
  exit /b 1
)

set "VBS_FILE=%TEMP%\create_shabwa_app.vbs"
(
  echo Set WshShell = CreateObject("WScript.Shell"^)
  echo DesktopPath = WshShell.SpecialFolders("Desktop"^)
  echo ProgramsPath = WshShell.SpecialFolders("Programs"^)
  echo Set sc1 = WshShell.CreateShortcut(DesktopPath ^& "\نظام الجرحى - قوات دفاع شبوة.lnk"^)
  echo sc1.TargetPath = "%BROWSER_EXE%"
  echo sc1.Arguments = "--app=https://dr-hatem.com --user-data-dir=""%APP_DIR%\Profile"" --class=HussamSoftShabwa"
  echo sc1.IconLocation = "%APP_DIR%\icon.ico,0"
  echo sc1.Description = "حسام سوفت - نظام إدارة الجرحى والمستشفيات | قوات دفاع شبوة"
  echo sc1.Save
  echo Set sc2 = WshShell.CreateShortcut(ProgramsPath ^& "\نظام الجرحى - قوات دفاع شبوة.lnk"^)
  echo sc2.TargetPath = "%BROWSER_EXE%"
  echo sc2.Arguments = "--app=https://dr-hatem.com --user-data-dir=""%APP_DIR%\Profile"" --class=HussamSoftShabwa"
  echo sc2.IconLocation = "%APP_DIR%\icon.ico,0"
  echo sc2.Description = "حسام سوفت - نظام إدارة الجرحى والمستشفيات | قوات دفاع شبوة"
  echo sc2.Save
) > "%VBS_FILE%"

cscript //nologo "%VBS_FILE%"
del /f /q "%VBS_FILE%" >nul 2>&1

echo.
echo ✅ تم التثبيت بنجاح!
echo    - تم إنشاء أيقونة التطبيق على سطح المكتب وفي قائمة ابدأ باسم:
echo      (نظام الجرحى - قوات دفاع شبوة)
echo    - أي تحديث ترفعه على الموقع يتحدث تلقائياً داخل التطبيق فوراً.
echo.
start "" "%BROWSER_EXE%" --app=https://dr-hatem.com --user-data-dir="%APP_DIR%\Profile"
pause
