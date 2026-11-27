@echo off
chcp 65001 >nul
echo ============================================================
echo   GERADOR DE APK - PHPLAYER ANDROID TV (MUSICAS + VIDEOS)
echo ============================================================
echo.

if exist "gradlew.bat" (
    echo [OK] Gradle Wrapper encontrado! Iniciando compilacao do APK Android TV...
    call gradlew.bat assembleDebug --no-daemon
    if %ERRORLEVEL% EQU 0 (
        goto :success
    )
)

where gradle >nul 2>nul
if %ERRORLEVEL% EQU 0 (
    echo [OK] Gradle global encontrado! Iniciando compilacao do APK Android TV...
    call gradle assembleDebug --no-daemon
    if %ERRORLEVEL% EQU 0 (
        goto :success
    )
)

echo [INFO] Caso nao tenha o JDK 17 configurado no PATH, abra esta pasta no Android Studio:
echo   1. Abra o Android Studio -^> File -^> Open -^> selecione esta pasta (PHPlayerAndroidTV).
echo   2. No menu superior: Build -^> Build Bundle(s) / APK(s) -^> Build APK(s)
echo   3. O APK sera gerado em: app\build\outputs\apk\debug\app-debug.apk
echo   4. Envie para sua Android TV / Google TV / Fire TV / Mi Box via pen drive, Send Files to TV ou ADB.
echo.
pause
exit /b 1

:success
echo.
echo ============================================================
echo   SUCESSO! APK ANDROID TV GERADO EM:
echo   app\build\outputs\apk\debug\app-debug.apk
echo ============================================================
echo.
echo Dica para instalar via rede na sua TV Box / Android TV:
echo   adb connect IP_DA_TV:5555
echo   adb install -r app\build\outputs\apk\debug\app-debug.apk
echo.
explorer "app\build\outputs\apk\debug"
pause
exit /b 0
