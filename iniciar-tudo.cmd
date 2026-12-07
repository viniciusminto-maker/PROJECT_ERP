@echo off
rem Sobe a API Java (com reinicio automatico), que serve tambem o painel na porta 3000.
rem Chamado pela pasta Inicializar do Windows ao entrar no usuario. Nao duplica o que ja estiver rodando.
rem PRODUCAO NO UBUNTU: com o arquivo producao-ubuntu.txt este PC fica de RESERVA e nao sobe a API
rem (o banco daqui ficou parado na data da troca). Para voltar a ser a producao: apague producao-ubuntu.txt e
rem rode iniciar-local.bat (o link de fora e o Tailscale Funnel do servidor).
cd /d C:\PROJECT_ERP
if exist C:\PROJECT_ERP\producao-ubuntu.txt (
    echo Producao no servidor Ubuntu: este PC esta de reserva, a API daqui nao sobe.
    goto :eof
)
netstat -ano | findstr /r /c:":3000 .*LISTENING" >nul || start "API Java :3000" /min cmd /c C:\PROJECT_ERP\iniciar-api-java.cmd
