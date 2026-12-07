# PROJECT_ERP no Ubuntu (só Java)

O servidor roda só a API Java: rotas, painel web, tarefas automáticas e o PostgreSQL 18 na própria
máquina. Nada de Node no servidor.

## 1. Acesso por chave (uma vez, pelo TeamViewer)

No Windows a chave já existe em `%USERPROFILE%\.ssh\projecterp_ubuntu_ed25519` (protegida por senha no `ssh-agent`). No
Ubuntu, num terminal, instale a parte pública para o root (os scripts precisam de root para instalar e reiniciar o
serviço) e desligue o login por senha:

```bash
sudo mkdir -p /root/.ssh && echo 'ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIE/JoVgax8ZNcAOYCZtxM4ypljNZnxGwGVYQsR6fwdAe projecterp-hospedagem' | sudo tee -a /root/.ssh/authorized_keys && sudo chmod 700 /root/.ssh && sudo chmod 600 /root/.ssh/authorized_keys && sudo apt-get install -y openssh-server && hostname -I
```

Depois de testar que entra com a chave (`ssh -i %USERPROFILE%\.ssh\projecterp_ubuntu_ed25519 root@IP`):

```bash
sudo sed -i 's/^#\?PasswordAuthentication.*/PasswordAuthentication no/; s/^#\?PermitRootLogin.*/PermitRootLogin prohibit-password/' /etc/ssh/sshd_config && sudo systemctl restart ssh
```

## 2. Preparar o servidor

```bash
scp -i %USERPROFILE%\.ssh\projecterp_ubuntu_ed25519 deploy\linux\instalar.sh deploy\linux\projecterp-api.service root@IP:/tmp/
```

```bash
ssh -i %USERPROFILE%\.ssh\projecterp_ubuntu_ed25519 root@IP "bash /tmp/instalar.sh"
```

Instala Java 21, PostgreSQL 18, acerta o fuso para São Paulo, cria o usuário de serviço `projecterp`, o banco e o
`/opt/projecterp/.env`. A senha do banco é gerada no próprio servidor e fica só nesse arquivo, legível só pelo serviço.

## 3. Banco e aplicação (do Windows)

```bash
powershell -File deploy\linux\migrar-banco.ps1 -Servidor root@IP
```

```bash
powershell -File deploy\linux\publicar.ps1 -Servidor root@IP
```

O `publicar.ps1` gera o jar e o painel, envia, guarda o jar anterior (`projecterp-api.anterior.jar`) e reinicia o serviço.
Para atualizar depois, é só rodar ele de novo.

O `migrar-banco.ps1` também traz a tradução do PostgreSQL (o do Ubuntu vem sem ela; as mensagens do banco que a API
mostra ficam em português, como no Windows), recria como `NOT VALID` as chaves estrangeiras que os dados antigos não
respeitam (no Windows elas existem sem ter conferido esses dados) e confere o número de linhas de todas as tabelas.

## Conferido

Servidor de teste `192.0.2.124` (Ubuntu 26.04, Java 21, PostgreSQL 18.6), em 15/10/2026: banco com as 1075 tabelas e
as 9928 restrições iguais às do Windows, e `tools/paridade-http.js` com o Node do Windows e o Java do servidor lendo o
MESMO banco (túnel SSH até o PostgreSQL do servidor): 1431/1434 iguais. As 3 diferenças são do ambiente: `/INDEX.HTML`
(o Windows não diferencia maiúsculas em nome de arquivo; o Linux sim) e o endereço do QR do aparelho (no Windows vem do
domínio do ngrok, `tools/ngrok-dominio.txt`; no servidor, sem túnel, é o IP local). A API em Node e as ferramentas de
paridade foram removidas do projeto em 18/10/2026.

## Produção no Ubuntu (desde 15/10/2026 18:02)

Feito com o banco do dia (`migrar-banco.ps1 -Substituir`, parada de ~1,5 min). O ngrok (endereço fixo do
`tools\ngrok-dominio.txt`) roda no próprio servidor: serviço `projecterp-ngrok`, com a configuração da conta em
`/etc/ngrok/ngrok.yml` (só o root lê) e o domínio em `/etc/ngrok/dominio.env`. O Windows pode ficar desligado. Só um
ngrok pode estar no ar com o mesmo domínio: em modo reserva o `tools\ngrok.ps1` do Windows não sobe. Na rede local, o
painel passa a ser `http://192.0.2.124:3000` (os sites 8080/8081 do Windows pararam).

**Endereço na internet desde 18/10/2026: Tailscale Funnel** — `https://servidor.tailnet-exemplo.ts.net` (fixo, HTTPS, aberto
para qualquer lugar, sem abrir porta no roteador). O ngrok grátis estourou o limite de acessos do mês (ERR_NGROK_727) e
o serviço `projecterp-ngrok` foi desligado (`systemctl disable`). O Tailscale roda como `tailscaled` (conta do dono; o
pacote veio de pkgs.tailscale.com pelo Windows, porque a rede do servidor não alcança esse endereço) e o Funnel guarda a
configuração sozinho: volta no boot. O QR dos aparelhos usa `/opt/projecterp/tools/ngrok-dominio.txt` (= o nome do Funnel).

**Portas 8443 e 10000 (19/10/2026):** a rede da empresa corta o `*.ts.net` na porta 443, mas deixa passar nas outras.
O Funnel publica a API também em `https://servidor.tailnet-exemplo.ts.net:8443` (e `:10000`). Esse endereço com `:8443` funciona
dentro e fora da empresa, e é o que o QR usa (`ngrok-dominio.txt` = `servidor.tailnet-exemplo.ts.net:8443`; a cópia anterior
ficou em `ngrok-dominio.txt.antes-8443`). O vigia religa as três portas se alguma sumir.

**Bases de clientes separadas (28/10/2026; só tailnet desde 29/10/2026, revisão N1):** criação de base e de banco,
cancelar/ativar e importação do Saturno (`/api/admin/*`) só respondem na **porta de administração** da API (`ADMIN_PORT`,
padrão 3100), que escuta só em 127.0.0.1 (`ADMIN_HOST`). Ela NÃO é pública: o acesso é `https://servidor.tailnet-exemplo.ts.net:10000`
por `tailscale serve`, que só atende computadores logados na tailnet (instale o Tailscale e entre na conta). A rede interna
também não alcança a 3100 (firewall). Nas portas 443/8443/3000 essas rotas respondem o mesmo 404 de rota inexistente,
sem dizer o endereço.

```bash
tailscale funnel status          # ver o link
tailscale funnel --bg 3000       # religar o sistema (se o nome sumir do DNS: tailscale funnel reset e religar)
tailscale serve --bg --https=10000 3100    # endereço de administração (bases): só tailnet, nunca funnel
journalctl -u projecterp-vigia       # o que o vigia fez
```

**Firewall (desde 18/10/2026):** `ufw` ativo pelo `/usr/local/sbin/projecterp-firewall.sh` (fonte: `firewall.sh` desta pasta):
SSH, SQL Server (1433) e AnyDesk só das redes internas; Tailscale liberado; a **API (3000) fechada para a rede** — o painel e
os aparelhos usam o link HTTPS. Para reabrir a 3000 na rede interna: `ufw allow from 192.168.0.0/16 to any port 3000 proto tcp`.
**MFA obrigatório para master** (`MFA_MASTER=1` no `.env`): o master sem autenticador só consegue cadastrá-lo.

**Vigia (religa sozinho):** `projecterp-vigia.timer` roda `/usr/local/sbin/projecterp-vigia-link.sh` a cada 3 min (o
`publicar.ps1` atualiza o script; os arquivos `projecterp-vigia.service`/`.timer` desta pasta vão para
`/etc/systemd/system`). Ele confere a API local, o `tailscaled`, a conexão com o Tailscale, a configuração do Funnel e o
nome no DNS público, e só age depois de duas rodadas seguidas com o mesmo problema. O servidor não consegue abrir o
próprio link público (a rede corta), por isso o teste é por dentro. A única coisa que ele não resolve é o Tailscale
deslogado (precisa do login do dono): deixe **Disable key expiry** ligado na máquina `projecterp` no painel do Tailscale.

Backup: `projecterp-backup.timer` faz um `pg_dump` de **cada banco** (e dos papéis, sem senha) todo dia às 02:00 em
`/var/backups/projecterp` (14 dias), **cifrado com age** (`*.dump.age`). O script fica em `/usr/local/sbin/projecterp-backup.sh`
(só o root mexe: a pasta `/opt/projecterp` é do usuário do serviço, que poderia trocar um script de root e virar root).

- O backup abre com **qualquer uma de duas chaves**:
  - a do **servidor** fica cifrada pelo systemd-creds em `/etc/credstore.encrypted/projecterp-backup.chave` e só abre nesta máquina;
  - a de **recuperação** é criada em `/root/PROJECT_ERP-CHAVE-RECUPERACAO-BACKUP.txt`. **O dono copia para fora do servidor**
    (cofre de senhas ou pendrive guardado) e apaga com `sudo shred -u /root/PROJECT_ERP-CHAVE-RECUPERACAO-BACKUP.txt`.
    Enquanto ela estiver no servidor, o log do backup avisa. Sem ela, se o servidor morrer, os backups não abrem.
- **Teste de restauração:** `projecterp-restauracao.timer` roda todo dia 1 às 04:00. Ele restaura o último backup de cada banco
  numa base temporária, confere as tabelas e as linhas das maiores e apaga a base. Resultado em
  `/var/log/projecterp/restauracao.log`; uma falha deixa o serviço `projecterp-restauracao` em erro.
- Comandos:

```bash
sudo projecterp-backup.sh status
sudo projecterp-backup.sh testar
sudo projecterp-backup.sh restaurar /var/backups/projecterp/project_erp_AAAAMMDD_HHMM.dump.age project_erp_restaurado
sudo projecterp-backup.sh restaurar ARQUIVO.dump.age BANCO_NOVO --chave /caminho/PROJECT_ERP-CHAVE-RECUPERACAO-BACKUP.txt
```

O último comando é para outro servidor, com a chave de recuperação.

Logs: a API grava uma linha JSON por evento (`ts`, `nivel`, `origem`, `msg`). Para ver só os erros:

```bash
journalctl -u projecterp-api -o cat | jq 'select(.nivel=="erro")'
```

O journald guarda até 2 GB e 180 dias (`/etc/systemd/journald.conf.d/projecterp.conf`). Esse é o log operacional; a trilha
de auditoria fica no banco (`hs_tb_01981`, `ia_auditoria_api`, `nr1_ativacoes_api`), sem prazo e sem alteração.

**Cliente cancelou** (nada é descartado por prazo; decisão de 16/10/2026):

```bash
sudo /usr/local/sbin/projecterp-encerrar-cliente.sh BASE                # zip conferido do banco do cliente + tira ele do ar
sudo /usr/local/sbin/projecterp-encerrar-cliente.sh --servidor-todo     # zip de todos os bancos + remove a aplicação
```

O zip vai para `/var/backups/projecterp/encerrados` (copie para fora do servidor). O banco só sai do Postgres com
`--remover-banco`, depois do zip conferido. Se a base divide banco/schema com outro cliente, o script para.

**Revisão de conformidade (16/10/2026)** — só na Java: NR-1 desligado por padrão (chave por empresa na tela do NR-1,
master + base legal), senhas Argon2id, token só no cabeçalho, aparelho só recebe usuários do próprio cliente, MFA
(menu do usuário → Autenticador; `MFA_MASTER=1` no `.env` obriga o master), auditoria da Maya (`GET /api/ai/audit`).
Ver `docs/conformidade/`.

**Windows de reserva**: com `producao-ubuntu.txt` o `iniciar-tudo.cmd` não sobe a API nem os sites; o banco de lá ficou
parado na hora da troca. Para voltar a produção ao Windows: leve o banco de volta (pg_dump no servidor + pg_restore no
Windows), apague `producao-ubuntu.txt` e rode `iniciar-local.bat` (os scripts do ngrok e do túnel da Cloudflare foram removidos em 30/10/2026; o link de fora é o Tailscale Funnel). Lembre que no servidor as
senhas viram Argon2id no primeiro login (sempre, sem variável): a reserva roda o jar novo (`iniciar-api-java.cmd`, cópia em
`java-api\producao`, trocada em 18/10/2026).

Maya: Ollama no próprio servidor (instalador oficial `https://ollama.com/install.sh`, serviço `ollama`, ouve só em
127.0.0.1:11434) com `IA_MODELO=qwen2.5:3b` no `/opt/projecterp/.env`. O 7B do Windows não cabe nos 4 GB da GTX 1650 do
servidor; o 3B cabe inteiro na placa (`ollama ps`: 100% GPU) e responde em segundos.

## No dia a dia

- estado e log: `systemctl status projecterp-api` e `journalctl -u projecterp-api -f`
- voltar a versão anterior: `cp /opt/projecterp/projecterp-api.anterior.jar /opt/projecterp/projecterp-api.jar && systemctl restart projecterp-api`
- a Maya precisa do Ollama no servidor (`OLLAMA_URL` no `.env`); sem ele, o resto funciona e a Maya avisa que está fora.
