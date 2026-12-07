# Publica a aplicação no Ubuntu: gera o jar e o painel, empacota o que o Java lê em tempo de execução e reinicia o serviço.
#   .\publicar.ps1 -Servidor usuario@192.0.2.249 [-SemGerar]
# Vai para /opt/projecterp: projecterp-api.jar, dist/<PAINEL_ENV> (o painel TypeScript), src/css/tema-projecterp.css (documentos, de recursos/documentos), docs/MANUAL_DE_USO.md (Maya),
# importacao/ (Saturno). O .env do servidor não é tocado (a senha do banco nasce e fica lá).
# Só publica o que está commitado (árvore limpa); -PermitirAlteracoes fura isso e fica marcado no registro.
# Cada publicação vai para /var/log/projecterp/publicacoes.log no servidor: quando, commit, quem e o sha256 do jar.
param(
    [Parameter(Mandatory = $true)][string]$Servidor,
    [string]$Chave = "$env:USERPROFILE\.ssh\projecterp_ubuntu_ed25519",
    [string]$Painel = 'acme',
    [switch]$SemGerar,
    [switch]$DoCI,   # revisão N13: publica o pacote que o CI gerou para ESTE commit (precisa do gh logado), não o gerado nesta máquina
    [switch]$PermitirAlteracoes
)
$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$ssh = @('-i', $Chave, '-o', 'BatchMode=yes', '-o', 'StrictHostKeyChecking=accept-new')
$pacote = Join-Path $env:TEMP "projecterp_publicar.tgz"
$tmp = Join-Path $env:TEMP "projecterp_publicar"
Push-Location $raiz
try {
    $git = (Get-Command git -ErrorAction SilentlyContinue).Source
    if (-not $git) { $git = Get-ChildItem "$env:LOCALAPPDATA\GitHubDesktop\app-*\resources\app\git\cmd\git.exe" -ErrorAction SilentlyContinue | Select-Object -Last 1 -ExpandProperty FullName }
    if (-not $git) { throw 'git não encontrado: a publicação precisa saber o commit' }
    $commit = (& $git rev-parse --short HEAD).Trim()
    $pendente = & $git status --porcelain
    if ($pendente -and -not $PermitirAlteracoes) { throw "Há alterações sem commit (git status). Faça o commit antes de publicar, ou use -PermitirAlteracoes.`n$($pendente -join "`n")" }
    $estado = if ($pendente) { 'com-alteracoes' } else { 'limpo' }
    $autor = ((& $git config user.email) -replace '[^A-Za-z0-9@._-]', '')
    if (-not $autor) { $autor = $env:USERNAME -replace '[^A-Za-z0-9._-]', '' }
    $origem = 'local'
    if ($DoCI) {
        # o CI tem de ter passado neste commit; o jar e o painel vêm do artefato dele (com o sha256 conferido)
        $gh = (Get-Command gh -ErrorAction SilentlyContinue).Source
        if (-not $gh) { throw 'gh (GitHub CLI) não encontrado: instale e faça "gh auth login", ou publique sem -DoCI' }
        if ($pendente) { throw '-DoCI exige árvore limpa (o pacote é o do commit)' }
        $sha = (& $git rev-parse HEAD).Trim()
        $run = & $gh run list --workflow CI --commit $sha --status success --limit 1 --json databaseId --jq '.[0].databaseId'
        if (-not $run) { throw "o CI ainda não passou no commit $commit (Actions > CI)" }
        $ci = Join-Path $env:TEMP 'projecterp_ci'
        Remove-Item -Recurse -Force $ci -ErrorAction SilentlyContinue
        & $gh run download $run --name "pacote-$sha" --dir $ci
        if ($LASTEXITCODE) { throw 'download do pacote do CI falhou' }
        $esperado = ((Get-Content "$ci\projecterp-api.jar.sha256") -split ' ')[0]
        $real = (Get-FileHash "$ci\projecterp-api.jar" -Algorithm SHA256).Hash.ToLower()
        if ($esperado -ne $real) { throw 'sha256 do jar do CI não confere' }
        $SemGerar = $true; $origem = "ci-run-$run"
    }
    if (-not $SemGerar) {
        Write-Host "== jar"
        # o mesmo do gerar.cmd (que chamado daqui não acha a própria pasta)
        if (-not $env:JAVA_HOME -and (Test-Path 'C:\SCRIPT\tools\jdk-25.0.5+8')) { $env:JAVA_HOME = 'C:\SCRIPT\tools\jdk-25.0.5+8' }
        Push-Location java-api
        try { .\mvnw.cmd -B -q package -DskipTests } finally { Pop-Location }
        if ($LASTEXITCODE) { throw 'mvnw package falhou' }
        Write-Host "== painel"
        # painel (React + TypeScript, web/) primeiro: o build.js copia para a raiz de dist/<ambiente>
        npm ci --prefix web; if ($LASTEXITCODE) { throw 'npm ci do painel novo falhou' }
        npm run build --prefix web; if ($LASTEXITCODE) { throw 'build do painel novo falhou' }
        npm run build
        if ($LASTEXITCODE) { throw 'npm run build falhou' }
    }
    Remove-Item -Recurse -Force $tmp -ErrorAction SilentlyContinue
    New-Item -ItemType Directory "$tmp\dist", "$tmp\src\css", "$tmp\docs" | Out-Null
    if ($DoCI) { Copy-Item "$env:TEMP\projecterp_ci\projecterp-api.jar" $tmp; Copy-Item -Recurse "$env:TEMP\projecterp_ci\dist\$Painel" "$tmp\dist\$Painel" }
    else { Copy-Item java-api\target\projecterp-api.jar $tmp; Copy-Item -Recurse "dist\$Painel" "$tmp\dist\$Painel" }
    Copy-Item recursos\documentos\tema-projecterp.css "$tmp\src\css"   # estilos dos documentos (no servidor continuam em src/css)
    Copy-Item docs\MANUAL_DE_USO.md "$tmp\docs"
    if (Test-Path importacao) { Copy-Item -Recurse importacao "$tmp\importacao" }
    New-Item -ItemType Directory "$tmp\scripts" | Out-Null
    Copy-Item deploy\linux\backup.sh, deploy\linux\encerrar-cliente.sh, deploy\linux\vigia-link.sh, deploy\linux\simulacao-sql.sh, deploy\linux\retencao.sh, deploy\linux\cifrar-segredos.sh, deploy\linux\alerta.sh, deploy\linux\papeis.sh, deploy\linux\papeis.sql, deploy\linux\https-interno.sh "$tmp\scripts"
    Copy-Item deploy\sql\prerequisito-banco.sql "$tmp\scripts"   # pré-requisito do banco (cast integer->boolean das rotinas)
    # migração SQL Server -> PostgreSQL (simulação no servidor): só os scripts e as rotinas convertidas
    New-Item -ItemType Directory "$tmp\migracao" | Out-Null
    Copy-Item migracao\*.py, migracao\levels.json "$tmp\migracao"; Copy-Item -Recurse migracao\pg "$tmp\migracao\pg"
    # pax: guarda o horário dos arquivos com os milissegundos (o ETag do painel usa o mtime em ms, como no Windows)
    tar --format pax -czf $pacote -C $tmp .
    Write-Host ("== enviando ({0:N1} MB)" -f ((Get-Item $pacote).Length / 1MB))
    scp @ssh $pacote "${Servidor}:/tmp/projecterp_publicar.tgz"
    if ($LASTEXITCODE) { throw 'scp falhou' }
    $remoto = @"
set -e
cd /opt/projecterp
rm -rf dist.novo && mkdir dist.novo && tar -xzf /tmp/projecterp_publicar.tgz -C dist.novo
rm -f /tmp/projecterp_publicar.tgz
[ -f projecterp-api.jar ] && cp -f projecterp-api.jar projecterp-api.anterior.jar
mv -f dist.novo/projecterp-api.jar projecterp-api.jar
rm -rf dist src docs importacao.novo
mv dist.novo/dist dist && mv dist.novo/src src && mv dist.novo/docs docs
[ -d dist.novo/importacao ] && rm -rf importacao && mv dist.novo/importacao importacao
# pré-requisito de cada banco do .env (idempotente; sem ele as rotinas que gravam 0/1 em coluna boolean falham)
for db in `$(grep -hoE '^PG_DB_[A-Z0-9_]+=.+' /opt/projecterp/.env | cut -d= -f2 | tr -d '"' | sort -u); do sudo -u postgres psql -v ON_ERROR_STOP=1 -q -d "`$db" -f dist.novo/scripts/prerequisito-banco.sql && echo "pre-requisito ok: `$db" || echo "!! pre-requisito falhou: `$db"; done
# scripts que rodam como root ficam FORA de /opt/projecterp (pasta do usuário do serviço, que poderia trocá-los e virar root)
for s in backup encerrar-cliente vigia-link simulacao-sql retencao cifrar-segredos alerta papeis https-interno; do tr -d '\r' < dist.novo/scripts/`$s.sh > /usr/local/sbin/projecterp-`$s.sh; chown root:root /usr/local/sbin/projecterp-`$s.sh; chmod 700 /usr/local/sbin/projecterp-`$s.sh; done
if grep -q '/opt/projecterp/backup.sh' /etc/systemd/system/projecterp-backup.service 2>/dev/null; then sed -i 's#/opt/projecterp/backup.sh#/usr/local/sbin/projecterp-backup.sh#' /etc/systemd/system/projecterp-backup.service; systemctl daemon-reload; fi
rm -f /opt/projecterp/backup.sh
# retenção dos clientes encerrados (rosto 5 anos, GPS 2 anos depois do cancelamento): roda todo dia às 03:30
if [ ! -f /etc/systemd/system/projecterp-retencao.timer ]; then
  printf '[Unit]\nDescription=PROJECT_ERP - descarte de rosto/GPS de clientes encerrados (prazo vencido)\n[Service]\nType=oneshot\nExecStart=/usr/local/sbin/projecterp-retencao.sh\n' > /etc/systemd/system/projecterp-retencao.service
  printf '[Unit]\nDescription=PROJECT_ERP - retencao diaria\n[Timer]\nOnCalendar=*-*-* 03:30\nPersistent=true\n[Install]\nWantedBy=timers.target\n' > /etc/systemd/system/projecterp-retencao.timer
  systemctl daemon-reload; systemctl enable --now projecterp-retencao.timer
fi
# backup cifrado (age, chave do servidor + de recuperação) e teste de restauração todo dia 1 às 04:00
/usr/local/sbin/projecterp-backup.sh preparar > /tmp/projecterp-preparar.log 2>&1 && tail -2 /tmp/projecterp-preparar.log || { echo "!! backup: preparar falhou"; tail -5 /tmp/projecterp-preparar.log; }
if [ ! -f /etc/systemd/system/projecterp-restauracao.timer ]; then
  printf '[Unit]\nDescription=PROJECT_ERP - teste de restauracao do backup (restaura numa base temporaria, confere e apaga)\nAfter=postgresql.service\n[Service]\nType=oneshot\nExecStart=/usr/local/sbin/projecterp-backup.sh testar\n' > /etc/systemd/system/projecterp-restauracao.service
  printf '[Unit]\nDescription=PROJECT_ERP - teste de restauracao mensal\n[Timer]\nOnCalendar=*-*-01 04:00\nPersistent=true\n[Install]\nWantedBy=timers.target\n' > /etc/systemd/system/projecterp-restauracao.timer
  systemctl daemon-reload; systemctl enable --now projecterp-restauracao.timer
fi
# alerta a cada 5 min (API, banco, backup, disco, Funnel): e-mail pelo /etc/projecterp-alerta/alerta.conf; sem ele, só journal
if [ ! -f /etc/systemd/system/projecterp-alerta.timer ]; then
  printf '[Unit]\nDescription=PROJECT_ERP - alerta (API, banco, backup, disco, Funnel) por e-mail\n[Service]\nType=oneshot\nExecStart=/usr/local/sbin/projecterp-alerta.sh\n' > /etc/systemd/system/projecterp-alerta.service
  printf '[Unit]\nDescription=PROJECT_ERP - alerta a cada 5 min\n[Timer]\nOnCalendar=*:0/5\nPersistent=false\n[Install]\nWantedBy=timers.target\n' > /etc/systemd/system/projecterp-alerta.timer
  systemctl daemon-reload; systemctl enable --now projecterp-alerta.timer
fi
# log operacional (journald): persistente, até 2 GB e 180 dias. A trilha de auditoria fica no banco (hs_tb_01981, sem prazo).
install -d /etc/systemd/journald.conf.d
J='[Journal]\nStorage=persistent\nSystemMaxUse=2G\nMaxRetentionSec=180day\n'
if [ "`$(printf "`$J")" != "`$(cat /etc/systemd/journald.conf.d/projecterp.conf 2>/dev/null)" ]; then printf "`$J" > /etc/systemd/journald.conf.d/projecterp.conf; systemctl restart systemd-journald; fi
tr -d '\r' < dist.novo/scripts/papeis.sql > /usr/local/share/projecterp-papeis.sql && chmod 644 /usr/local/share/projecterp-papeis.sql
rm -rf /usr/local/share/projecterp-migracao && cp -r dist.novo/migracao /usr/local/share/projecterp-migracao && chown -R root:root /usr/local/share/projecterp-migracao && chmod -R go-w /usr/local/share/projecterp-migracao
rm -rf dist.novo
chown -R projecterp:projecterp /opt/projecterp
# o tar gerado no Windows chega com 666/777: nada em /opt/projecterp pode ser gravável por outros usuários (o jar roda como serviço)
chmod -R go-w /opt/projecterp
install -d -m 750 /var/log/projecterp
echo "`$(date -Is) commit=$commit arvore=$estado origem=$origem autor=$autor jar_sha256=`$(sha256sum projecterp-api.jar | cut -d' ' -f1)" >> /var/log/projecterp/publicacoes.log
chmod 640 /var/log/projecterp/publicacoes.log
systemctl restart projecterp-api
for i in `$(seq 1 60); do curl -fs http://127.0.0.1:`$(grep -oP '^PORT=\K.*' .env || echo 3000)/api/health >/dev/null && { echo "no ar ($commit)"; if grep -q '^PG_USER_MASTER=' .env; then sleep 3; /usr/local/sbin/projecterp-papeis.sh reaplicar >/tmp/projecterp-papeis.log 2>&1 || echo "!! papeis: reaplicar falhou (veja /tmp/projecterp-papeis.log)"; fi; exit 0; }; sleep 1; done
echo "a API não respondeu em 60 s"; journalctl -u projecterp-api -n 40 --no-pager; exit 4
"@
    Write-Host "== instalando no servidor"
    # em base64 na linha do ssh: pelo "|" o PowerShell 5 manda um BOM e o bash não reconhece a 1ª linha
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes(($remoto -replace "`r", '')))
    ssh @ssh $Servidor "echo $b64 | base64 -d | sudo -n bash"
    if ($LASTEXITCODE) { throw "publicação falhou (código $LASTEXITCODE)" }
} finally {
    Pop-Location
    Remove-Item -Force $pacote -ErrorAction SilentlyContinue
    Remove-Item -Recurse -Force $tmp -ErrorAction SilentlyContinue
}
