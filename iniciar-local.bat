@echo off
chcp 65001 >nul
title PROJECT_ERP - rede local
rem Sobe a API Java (porta 3000, com reinicio automatico): API e painel no mesmo endereco.
rem Nao duplica o que ja estiver rodando.
call C:\PROJECT_ERP\iniciar-tudo.cmd
for /f "tokens=2 delims=:" %%a in ('ipconfig ^| findstr /c:"IPv4"') do set IP=%%a
set IP=%IP: =%
echo.
echo ==================================================
echo   PROJECT_ERP no ar (rede local)
echo   Neste PC:   http://localhost:3000
echo   Na rede:    http://%IP%:3000   (painel, API e app)
echo ==================================================
echo.
pause
