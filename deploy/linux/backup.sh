#!/usr/bin/env bash
# Backup do PROJECT_ERP (PCN / POL-CRIPTO): cópia diária CIFRADA de todos os bancos e teste de restauração mensal.
#   projecterp-backup.sh                  diário (projecterp-backup.timer, 02:00): pg_dump de cada banco + papéis, cifrado com age; guarda 14 dias
#   projecterp-backup.sh preparar         uma vez: instala o age, cria a chave do servidor e a de recuperação, cifra os backups antigos
#   projecterp-backup.sh testar           teste de restauração (projecterp-restauracao.timer, dia 1 às 04:00): restaura o último backup de
#                                     cada banco numa base temporária, confere tabelas e linhas, apaga a temporária
#   projecterp-backup.sh restaurar ARQUIVO.dump.age BANCO [--chave ARQ]   restaura num banco NOVO (não pode existir)
#   projecterp-backup.sh status
#   projecterp-backup.sh externo          (re)envia para FORA do servidor os backups de hoje (o diário já faz isso sozinho)
# Cópia FORA do servidor (revisão N12): se existir /etc/projecterp-backup/externo.conf, o diário manda os arquivos do dia (já
# cifrados: quem guarda lá fora não consegue abrir) e confere que chegaram. Destino nacional. O arquivo tem UMA das linhas:
#   DESTINO=rclone:NOME_DO_REMOTO:pasta     (bucket/nuvem; remoto criado antes com "rclone config", ex.: S3 em sa-east-1)
#   DESTINO=ssh:usuario@servidor:/pasta     (outro servidor; chave em /etc/projecterp-backup/externo_ed25519, sem senha)
# Cifra com age para DUAS chaves (qualquer uma abre):
#   - a do servidor: guardada cifrada pelo systemd-creds (só abre neste servidor); é a que o teste mensal usa;
#   - a de RECUPERAÇÃO: gerada no "preparar" em /root/PROJECT_ERP-CHAVE-RECUPERACAO-BACKUP.txt; o dono guarda FORA do servidor
#     (cofre de senhas, pendrive no cofre) e apaga daqui. Sem ela, se o servidor morrer, os backups não abrem.
set -euo pipefail
# (as pastas podem ser trocadas por variável só para testar o script sem mexer nos backups de verdade)
DIR=${BK_DIR:-/var/backups/projecterp}
CONF=${BK_CONF:-/etc/projecterp-backup}
DEST=$CONF/destinatarios.txt
# fora do padrão projecterp.* do credstore: o projecterp-cifrar-segredos.sh entrega esses à API, e a API não precisa da chave do backup
CRED=${BK_CRED:-/etc/credstore.encrypted/projecterp-backup.chave}
RECUP=${BK_RECUP:-/root/PROJECT_ERP-CHAVE-RECUPERACAO-BACKUP.txt}
LOGD=${BK_LOG:-/var/log/projecterp}
RETER_DIAS=14
EXTERNO=$CONF/externo.conf
[ "$(id -u)" = 0 ] || { echo "rode com sudo"; exit 1; }
install -d -m 750 "$LOGD"; install -d -m 700 "$DIR"
log() { echo "$(date -Is) $*" | tee -a "$LOGD/backup.log"; }
bancos() { sudo -u postgres psql -Atc "SELECT datname FROM pg_database WHERE NOT datistemplate AND datname <> 'postgres' AND datname NOT LIKE 'projecterp_restauro_teste%' ORDER BY 1"; }
chave_servidor() { systemd-creds decrypt --name=projecterp-backup "$CRED" -; }
# decifra para a saída; quem lê só o começo (pg_restore --list) fecha o cano: esse SIGPIPE (141) não é erro
abrir() { age -d -i <(chave_servidor) "$1" || { local r=$?; [ $r = 141 ] || return $r; }; }
cifrado_pronto() { [ -s "$DEST" ] && [ -s "$CRED" ] && command -v age >/dev/null; }

preparar() {
  command -v age >/dev/null || DEBIAN_FRONTEND=noninteractive apt-get install -y -q age >/dev/null
  install -d -m 700 "$CONF" /etc/credstore.encrypted
  if [ ! -s "$CRED" ]; then
    local tmp; tmp=$(mktemp -d); chmod 700 "$tmp"
    age-keygen -o "$tmp/k" 2>/dev/null
    age-keygen -y "$tmp/k" > "$CONF/servidor.pub"
    systemd-creds encrypt --name=projecterp-backup "$tmp/k" "$CRED"; chmod 600 "$CRED"
    shred -u "$tmp/k"; rmdir "$tmp"
    log "chave do servidor criada (cifrada em $CRED)"
  fi
  if [ ! -s "$CONF/recuperacao.pub" ]; then
    umask 077; age-keygen -o "$RECUP" 2>/dev/null; umask 022
    age-keygen -y "$RECUP" > "$CONF/recuperacao.pub"
    log "chave de RECUPERAÇÃO criada em $RECUP: o dono copia para fora do servidor e apaga com: sudo shred -u $RECUP"
  fi
  cat "$CONF/servidor.pub" "$CONF/recuperacao.pub" > "$DEST"; chmod 644 "$CONF"/*.pub "$DEST"
  # backups antigos em texto: cifra, confere que abre e só então apaga o original
  local n=0
  for f in "$DIR"/*.dump; do
    [ -e "$f" ] || continue
    age -R "$DEST" -o "$f.age.tmp" "$f"
    # confere: decifrado inteiro, é o mesmo arquivo
    [ "$(abrir "$f.age.tmp" | sha256sum)" = "$(sha256sum < "$f")" ] || { log "ERRO: $f cifrado não confere; original mantido"; rm -f "$f.age.tmp"; continue; }
    touch -r "$f" "$f.age.tmp"; mv "$f.age.tmp" "$f.age"; chmod 600 "$f.age"; shred -u "$f"; n=$((n + 1))
  done
  [ $n = 0 ] || log "$n backup(s) antigo(s) cifrado(s) e conferido(s); os originais em texto foram apagados"
  log "preparado: backups cifrados para $(wc -l < "$DEST") chave(s)"
}

diario() {
  cifrado_pronto || { log "ERRO: backup cifrado não preparado (rode: sudo projecterp-backup.sh preparar)"; exit 1; }
  local st; st=$(date +%Y%m%d_%H%M) ; local total=0
  for db in $(bancos); do
    local arq="$DIR/${db}_${st}.dump.age"
    sudo -u postgres pg_dump -Fc -d "$db" | age -R "$DEST" -o "$arq.tmp"
    mv "$arq.tmp" "$arq"; chmod 600 "$arq"; total=$((total + 1))
    log "backup: $arq ($(du -h "$arq" | cut -f1)) sha256=$(sha256sum "$arq" | cut -c1-16)"
  done
  # papéis (usuários do Postgres), sem as senhas: na restauração a senha vem do credstore
  sudo -u postgres pg_dumpall --globals-only --no-role-passwords | age -R "$DEST" -o "$DIR/papeis_${st}.sql.age"; chmod 600 "$DIR/papeis_${st}.sql.age"
  find "$DIR" -maxdepth 1 \( -name '*.dump.age' -o -name 'papeis_*.sql.age' -o -name '*.dump' \) -mtime +$RETER_DIAS -delete
  # segredos cifrados da API (só abrem NESTE servidor; em outro, recadastre o MFA e as senhas)
  if ls /etc/credstore.encrypted/projecterp.* >/dev/null 2>&1; then install -d -m 700 "$DIR/credstore"; cp -a /etc/credstore.encrypted/projecterp.* "$DIR/credstore/"; fi
  rm -f "$DIR/mfa.chave"
  [ ! -f "$RECUP" ] || log "AVISO: a chave de recuperação ainda está no servidor ($RECUP). Guarde fora e apague."
  log "backup diário ok: $total banco(s)"
  externo "$st" || log "ERRO: cópia fora do servidor falhou (os backups locais estão ok)"
}

# manda para fora os arquivos com o carimbo do dia ($1 = AAAAMMDD_HHMM; vazio = os de hoje) e confere tamanho a tamanho
externo() {
  local st=${1:-$(date +%Y%m%d)}
  if [ ! -s "$EXTERNO" ]; then log "AVISO: sem cópia FORA do servidor (configure $EXTERNO — revisão N12)"; return 0; fi
  local destino; destino=$(grep -oP '^DESTINO=\K.*' "$EXTERNO" | head -1)
  local arqs=("$DIR"/*_"$st"*.age); [ -e "${arqs[0]}" ] || { log "externo: nenhum arquivo de $st"; return 1; }
  case "$destino" in
    rclone:*)
      local rem=${destino#rclone:}
      command -v rclone >/dev/null || DEBIAN_FRONTEND=noninteractive apt-get install -y -q rclone >/dev/null
      for a in "${arqs[@]}"; do rclone copyto --config "$CONF/rclone.conf" "$a" "$rem/$(basename "$a")" || return 1; done
      rclone check --config "$CONF/rclone.conf" --size-only --one-way "$DIR" "$rem" --include "*_${st}*.age" >/dev/null 2>&1 || { log "externo: conferência no destino falhou"; return 1; } ;;
    ssh:*)
      local alvo=${destino#ssh:} chave=$CONF/externo_ed25519
      [ -s "$chave" ] || { log "externo: falta a chave $chave"; return 1; }
      rsync -a --chmod=F600 -e "ssh -i $chave -o BatchMode=yes -o StrictHostKeyChecking=accept-new" "${arqs[@]}" "$alvo/" || return 1
      local host=${alvo%%:*} pasta=${alvo#*:}
      for a in "${arqs[@]}"; do
        local lt rt; lt=$(stat -c %s "$a"); rt=$(ssh -i "$chave" -o BatchMode=yes "$host" stat -c %s "$pasta/$(basename "$a")" 2>/dev/null || echo 0)
        [ "$lt" = "$rt" ] || { log "externo: $(basename "$a") não conferiu no destino ($lt x $rt)"; return 1; }
      done ;;
    *) log "externo: DESTINO inválido em $EXTERNO (use rclone:... ou ssh:...)"; return 1 ;;
  esac
  log "cópia fora do servidor ok: ${#arqs[@]} arquivo(s) em ${destino%%:*}"
}

testar() {
  cifrado_pronto || { log "ERRO: backup cifrado não preparado"; exit 1; }
  local falhas=0 base ok
  for db in $(bancos); do
    # data logo depois do nome: project_erp_2026... (não pega o project_erp_ia_...)
    local arq; arq=$(ls -1t "$DIR/${db}"_[0-9]*.dump.age 2>/dev/null | head -1 || true)
    [ -n "$arq" ] || { log "RESTAURAÇÃO FALHOU: $db sem backup"; falhas=$((falhas + 1)); continue; }
    base="projecterp_restauro_teste_$$"; ok=1
    sudo -u postgres dropdb --if-exists "$base"; sudo -u postgres createdb "$base"
    # o backup decifrado vai direto para o pg_restore (nada em texto no disco)
    local lista esperadas err restauradas vazias=""
    if lista=$(abrir "$arq" | sudo -u postgres pg_restore --list); then
      esperadas=$(grep -c ' TABLE DATA ' <<< "$lista" || true)
      err=$( (abrir "$arq" | sudo -u postgres pg_restore -d "$base") 2>&1 | grep -c '^pg_restore: error' || true)
      restauradas=$(sudo -u postgres psql -Atd "$base" -c "SELECT count(*) FROM pg_tables WHERE schemaname NOT IN ('pg_catalog','information_schema')" </dev/null)
      [ "$esperadas" -le "$restauradas" ] || ok=0
      # as 5 maiores tabelas do banco em uso têm linhas no restaurado
      while IFS='|' read -r sch tab _; do
        [ -n "$tab" ] || continue
        local n; n=$(sudo -u postgres psql -Atd "$base" -c "SELECT count(*) FROM \"$sch\".\"$tab\"" </dev/null 2>/dev/null || echo 0)
        [ "${n:-0}" -gt 0 ] || { vazias="$vazias $sch.$tab"; ok=0; }
      done < <(sudo -u postgres psql -Atd "$db" -c "SELECT n.nspname, c.relname, c.reltuples::bigint FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
               WHERE c.relkind = 'r' AND n.nspname NOT IN ('pg_catalog','information_schema') AND c.reltuples > 0 ORDER BY c.reltuples DESC LIMIT 5" </dev/null)
      log "restauração $db <- $(basename "$arq"): $restauradas tabela(s) (esperadas $esperadas), $err erro(s) do pg_restore${vazias:+, VAZIAS:$vazias}"
    else
      ok=0; log "não foi possível decifrar/ler $(basename "$arq")"
    fi
    sudo -u postgres dropdb --if-exists "$base"
    if [ $ok = 1 ]; then echo "$(date -Is) OK $db $(basename "$arq")" >> "$LOGD/restauracao.log"
    else echo "$(date -Is) FALHOU $db $(basename "$arq")" >> "$LOGD/restauracao.log"; log "RESTAURAÇÃO FALHOU: $db"; falhas=$((falhas + 1)); fi
  done
  [ $falhas = 0 ] && log "teste de restauração ok" || { log "teste de restauração: $falhas falha(s)"; exit 1; }
}

restaurar() {
  local arq=${1:?arquivo .dump.age} db=${2:?banco novo} chave=""
  [ "${3:-}" = "--chave" ] && chave=${4:?arquivo da chave}
  if sudo -u postgres psql -Atc "SELECT 1 FROM pg_database WHERE datname = '$db'" | grep -q 1; then echo "o banco $db já existe: escolha um nome novo"; exit 1; fi
  sudo -u postgres createdb "$db"
  if [ -n "$chave" ]; then age -d -i "$chave" "$arq"; else abrir "$arq"; fi | sudo -u postgres pg_restore -d "$db"
  log "restaurado $arq em $db"
}

case "${1:-diario}" in
  diario) diario ;;
  preparar) preparar ;;
  testar) testar ;;
  restaurar) shift; restaurar "$@" ;;
  externo) externo "${2:-}" ;;
  status)
    echo "cifrado: $(cifrado_pronto && echo sim || echo NÃO)"; [ -s "$DEST" ] && echo "chaves: $(wc -l < "$DEST")"
    [ -f "$RECUP" ] && echo "ATENÇÃO: chave de recuperação ainda no servidor ($RECUP)"
    [ -s "$EXTERNO" ] && echo "cópia externa: $(grep -oP '^DESTINO=\K[^:]*' "$EXTERNO")" || echo "ATENÇÃO: sem cópia fora do servidor ($EXTERNO)"
    grep -E 'cópia fora do servidor|externo:' "$LOGD/backup.log" 2>/dev/null | tail -2
    ls -1t "$DIR"/*.age 2>/dev/null | head -4; tail -3 "$LOGD/restauracao.log" 2>/dev/null || true ;;
  *) echo "uso: $0 [diario|preparar|testar|restaurar ARQ BANCO [--chave ARQ]|externo [AAAAMMDD]|status]"; exit 2 ;;
esac
