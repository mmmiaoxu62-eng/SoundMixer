@echo off
setlocal
set "PROJECT_DIR=%~dp0"
if "%PROJECT_DIR:~-1%"=="\" set "PROJECT_DIR=%PROJECT_DIR:~0,-1%"

set "JDK17_HOME=C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot"
if not exist "%JDK17_HOME%\bin\java.exe" (
    echo [ERROR] JDK 17 not found at "%JDK17_HOME%". Please edit JDK17_HOME in build-apk.bat.
    exit /b 1
)

rem Map an ASCII drive letter to avoid Windows non-ASCII path encoding issues
set "DRIVE=X:"
subst %DRIVE% /D >nul 2>&1
subst %DRIVE% "%PROJECT_DIR%"
if errorlevel 1 (
    echo [ERROR] Failed to map temporary drive %DRIVE%.
    exit /b 1
)

call %DRIVE%\gradlew.bat -p %DRIVE%\ -Dorg.gradle.java.home="%JDK17_HOME%" assembleRelease assembleDebug testDebugUnitTest --no-daemon
set "EXIT_CODE=%ERRORLEVEL%"

if "%EXIT_CODE%"=="0" (
    copy /Y "%PROJECT_DIR%\app\build\outputs\apk\release\app-release.apk" "%PROJECT_DIR%\SoundMixer-release.apk" >nul
    copy /Y "%PROJECT_DIR%\app\build\outputs\apk\debug\app-debug.apk" "%PROJECT_DIR%\SoundMixer-debug.apk" >nul
    echo.
    echo [OK] Release APK: "%PROJECT_DIR%\SoundMixer-release.apk"
    echo [OK] Debug APK:   "%PROJECT_DIR%\SoundMixer-debug.apk"
)

subst %DRIVE% /D >nul 2>&1
exit /b %EXIT_CODE%
