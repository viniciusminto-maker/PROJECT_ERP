@echo off
chcp 65001 >nul
cd /d "%~dp0"
title Ponto - Fix + Build

if exist "www\models\face_recognition_model-weights_manifest.json" goto sync
echo ============================================================
echo   BAIXANDO MODELOS DO CDN ORIGINAL (justadudewhohacks)
echo ============================================================
echo.

powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$cdn='https://cdn.jsdelivr.net/gh/justadudewhohacks/face-api.js@master/weights';" ^
  "$dest='C:\PROJECT_ERP\ponto-mobile\www\models';" ^
  "New-Item -ItemType Directory -Force -Path $dest | Out-Null;" ^
  "Get-ChildItem $dest -File -ErrorAction SilentlyContinue | Remove-Item -Force -ErrorAction SilentlyContinue;" ^
  "$mf=@('tiny_face_detector_model-weights_manifest.json','face_landmark_68_model-weights_manifest.json','face_recognition_model-weights_manifest.json');" ^
  "foreach ($m in $mf) {" ^
  "  $o=Join-Path $dest $m;" ^
  "  Invoke-WebRequest \"$cdn/$m\" -OutFile $o -UseBasicParsing;" ^
  "  Write-Host ('MANIFEST OK  ' + $m) -ForegroundColor Green;" ^
  "  $j=Get-Content $o -Raw | ConvertFrom-Json;" ^
  "  foreach ($e in $j) { foreach ($p in $e.paths) {" ^
  "    $wo=Join-Path $dest $p;" ^
  "    Invoke-WebRequest \"$cdn/$p\" -OutFile $wo -UseBasicParsing;" ^
  "    $sz=(Get-Item $wo).Length;" ^
  "    Write-Host ('  PESO OK  ' + $p + '  (' + $sz + ' bytes)') -ForegroundColor Green" ^
  "  } }" ^
  "}"

echo.
echo === Arquivos baixados ===
dir www\models
echo.

:sync
echo === npx cap sync ===
call npx cap sync
echo.

echo === gradlew assembleDebug ===
cd android
rem Gradle 8.14 nao roda no Java 25 do Android Studio: usa o JDK 21
set "JAVA_HOME=C:\Program Files\Android\openjdk\jdk-21.0.8"
set "PATH=%JAVA_HOME%\bin;%PATH%"
call gradlew.bat assembleDebug
cd ..
echo.

echo === APK pronto ===
explorer "%~dp0android\app\build\outputs\apk\debug"
pause