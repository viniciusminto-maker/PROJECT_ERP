@echo off
rem API Java na porta 3000: API, painel web e tarefas automaticas (nao existe mais API em Node).
rem Roda a COPIA conferida em java-api\producao\projecterp-api.jar (o target\ e de desenvolvimento). Precisa do Java 25.
rem Reinicia sozinha se parar. Log em api-java.log.
rem Producao fica no Ubuntu: este PC e reserva (veja iniciar-tudo.cmd e deploy\linux\README.md).
title [API Java :3000]
cd /d C:\PROJECT_ERP

set "JAVA_EXE=java"
if exist "C:\SCRIPT\tools\jdk-25.0.5+8\bin\java.exe" set "JAVA_EXE=C:\SCRIPT\tools\jdk-25.0.5+8\bin\java.exe"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"

if not exist "C:\PROJECT_ERP\java-api\producao\projecterp-api.jar" (
    echo %date% %time% sem java-api\producao\projecterp-api.jar - gerando >> C:\PROJECT_ERP\api-java.log
    call C:\PROJECT_ERP\java-api\gerar.cmd >> C:\PROJECT_ERP\api-java.log 2>&1
    if not exist C:\PROJECT_ERP\java-api\producao mkdir C:\PROJECT_ERP\java-api\producao
    copy /y C:\PROJECT_ERP\java-api\target\projecterp-api.jar C:\PROJECT_ERP\java-api\producao\projecterp-api.jar >> C:\PROJECT_ERP\api-java.log
)

:loop
echo %date% %time% iniciando API Java >> C:\PROJECT_ERP\api-java.log
"%JAVA_EXE%" -jar C:\PROJECT_ERP\java-api\producao\projecterp-api.jar >> C:\PROJECT_ERP\api-java.log 2>&1
echo %date% %time% API Java PAROU (codigo %errorlevel%) - reiniciando em 3s >> C:\PROJECT_ERP\api-java.log
timeout /t 3 /nobreak > nul
goto loop
