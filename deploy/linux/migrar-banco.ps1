# Leva o banco do Windows para o Ubuntu: pg_dump do banco inteiro (todos os schemas) -> scp -> pg_restore no servidor,
# com os objetos do usuário "projecterp" (o da API). Não mexe no banco do Windows.
#   .\migrar-banco.ps1 -Servidor root@192.0.2.124 [-Substituir]
# -Substituir: apaga e recria o banco do servidor antes (só use se quiser jogar fora o que já está lá).
# No fim confere: as mesmas restrições e o mesmo número de linhas em TODAS as tabelas dos dois lados.
param(
    [Parameter(Mandatory = $true)][string]$Servidor,
    [string]$Chave = "$env:USERPROFILE\.ssh\projecterp_ubuntu_ed25519",
    [string]$Banco = 'project_erp',
    [switch]$Substituir
)
$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$pg = if ($env:PG_BIN) { $env:PG_BIN } else { 'C:\Program Files\PostgreSQL\18\bin' }
$env:PGPASSWORD = ((Get-Content "$raiz\.env" | Where-Object { $_ -match '^PG_PASSWORD=' }) -replace '^PG_PASSWORD=', '')
$ssh = @('-i', $Chave, '-o', 'BatchMode=yes', '-o', 'StrictHostKeyChecking=accept-new')

# roda um script bash como root no servidor (em base64 na linha do ssh: pelo "|" o PowerShell 5 manda um BOM)
function Remoto([string]$script) {
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes(($script -replace "`r", '')))
    ssh @ssh $Servidor "echo $b64 | base64 -d | sudo -n bash"
}
function SqlRemoto([string]$sql) { Remoto "sudo -u postgres psql -d $Banco -qAt -v ON_ERROR_STOP=1 <<'FIM'`n$sql`nFIM" }
function SqlLocal([string]$sql) { & "$pg\psql.exe" -h 127.0.0.1 -U postgres -d $Banco -qAt -v ON_ERROR_STOP=1 -c $sql }

# mensagens do banco em português, como no Windows: o PostgreSQL do Ubuntu vem sem a tradução
$mo = Join-Path (Split-Path -Parent $pg) 'share\locale\pt_BR\LC_MESSAGES\postgres-18.mo'
if (Test-Path $mo) {
    Write-Host "== tradução do PostgreSQL"
    Remoto 'mkdir -p /usr/share/locale/pt_BR/LC_MESSAGES' | Out-Null
    scp @ssh $mo "${Servidor}:/usr/share/locale/pt_BR/LC_MESSAGES/postgres-18.mo"
}

$arq = Join-Path $env:TEMP "projecterp_migracao_$(Get-Date -Format yyyyMMdd_HHmmss).dump"
Write-Host "== pg_dump de $Banco (Windows)"
& "$pg\pg_dump.exe" -h 127.0.0.1 -U postgres -d $Banco -Fc -f $arq
if ($LASTEXITCODE) { throw 'pg_dump falhou' }
Write-Host ("   {0:N1} MB" -f ((Get-Item $arq).Length / 1MB))
try {
    Write-Host "== enviando"
    scp @ssh $arq "${Servidor}:/tmp/projecterp.dump"
    if ($LASTEXITCODE) { throw 'scp falhou' }
    $limpar = if ($Substituir) { "sudo -u postgres dropdb --if-exists $Banco; sudo -u postgres createdb -O projecterp $Banco; sudo -u postgres psql -qc `"ALTER DATABASE $Banco SET lc_messages = 'pt_BR.UTF-8'`"" } else { '' }
    Write-Host "== restaurando no servidor"
    Remoto @"
set -e
systemctl stop projecterp-api || true
$limpar
n=`$(sudo -u postgres psql -d $Banco -tAc "SELECT count(*) FROM pg_tables WHERE schemaname NOT IN ('pg_catalog','information_schema')")
if [ "`$n" != "0" ]; then echo "o banco $Banco do servidor já tem `$n tabela(s): rode de novo com -Substituir"; exit 3; fi
# chave estrangeira que os dados antigos não respeitam não volta aqui (o Windows a tem sem conferir os dados): recriada abaixo
sudo -u postgres pg_restore --no-owner --no-acl --role=projecterp -d $Banco -j 4 /tmp/projecterp.dump 2>/tmp/projecterp_restore.log || echo "   `$(grep -c '^pg_restore: error' /tmp/projecterp_restore.log) aviso(s) do pg_restore"
rm -f /tmp/projecterp.dump
"@
    if ($LASTEXITCODE) { throw "restauração falhou (código $LASTEXITCODE)" }

    Write-Host "== chaves estrangeiras que faltaram"
    $q = "SELECT format('ALTER TABLE %I.%I ADD CONSTRAINT %I %s NOT VALID;', n.nspname, t.relname, c.conname, pg_get_constraintdef(c.oid)) FROM pg_constraint c JOIN pg_namespace n ON n.oid = c.connamespace JOIN pg_class t ON t.oid = c.conrelid WHERE c.contype = 'f' ORDER BY 1"
    $todas = SqlLocal $q
    $existem = SqlRemoto "SELECT n.nspname||'.'||t.relname||'.'||c.conname FROM pg_constraint c JOIN pg_namespace n ON n.oid = c.connamespace JOIN pg_class t ON t.oid = c.conrelid WHERE c.contype = 'f'"
    $faltam = @($todas | Where-Object { $m = [regex]::Match($_, '^ALTER TABLE (\S+)\.(\S+) ADD CONSTRAINT (\S+) '); $existem -notcontains ($m.Groups[1].Value.Trim('"') + '.' + $m.Groups[2].Value.Trim('"') + '.' + $m.Groups[3].Value.Trim('"')) })
    Write-Host "   $($faltam.Count) a recriar como NOT VALID (valem para o que for gravado daqui em diante)"
    if ($faltam.Count) { SqlRemoto ("BEGIN;`nSET ROLE projecterp;`n" + ($faltam -join "`n") + "`nCOMMIT;") | Out-Null }

    Write-Host "== conferência"
    $qr = "SELECT count(*) FROM pg_constraint c JOIN pg_namespace n ON n.oid = c.connamespace WHERE n.nspname NOT IN ('pg_catalog','information_schema')"
    Write-Host "   restrições: Windows $(SqlLocal $qr) / servidor $(SqlRemoto $qr)"
    $ql = "SELECT table_schema||'.'||table_name||'='||(xpath('/row/c/text()', query_to_xml(format('select count(*) as c from %I.%I', table_schema, table_name), false, true, '')))[1]::text FROM information_schema.tables WHERE table_type = 'BASE TABLE' AND table_schema NOT IN ('pg_catalog','information_schema') ORDER BY 1"
    $w = SqlLocal $ql; $l = SqlRemoto $ql
    $dif = Compare-Object $w $l
    if ($dif) { $dif | Select-Object -First 20 | Format-Table -AutoSize | Out-String | Write-Host; throw 'número de linhas diferente entre o Windows e o servidor' }
    Write-Host "   $($w.Count) tabelas com o mesmo número de linhas nos dois lados"

    Remoto 'systemctl restart postgresql; systemctl start projecterp-api' | Out-Null
    Write-Host "Banco migrado."
} finally {
    Remove-Item $arq -Force -ErrorAction SilentlyContinue
}
