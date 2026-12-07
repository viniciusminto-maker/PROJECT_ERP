# Guia de manutenção do PROJECT_ERP

Para quem vai mexer no código, publicar ou cuidar do servidor. O uso do sistema está no [Manual de uso](MANUAL_DE_USO.md),
as rotas na [Documentação da API](API.md) e as tabelas no [Dicionário de dados](DICIONARIO_DE_DADOS.md).

Atualizado em 29/10/2026 (commit `302a1e1`, APK 1.6). As entregas estão no Jira, projeto **ML – PROJECT_ERP**
(<https://acmetecnologia.atlassian.net/browse/ML-1>).

---

## 1. Visão geral

```
 Celular (app Capacitor)  ─┐                         ┌─ PostgreSQL 18 (bancos dos clientes + master)
 Navegador (painel web)   ─┼─ HTTPS (Tailscale Funnel) ─ API Java (Spring Boot/Tomcat) ─┤
 Relógio físico (AFD)     ─┘   :443 / :8443 → 3000      porta 3000 (sistema)           ├─ Ollama (Maya, IA local, 127.0.0.1:11434)
                               :10000       → 3100      porta 3100 (administração)     └─ Python (conversor do Saturno)
```

- **Uma só aplicação**: a `java-api` serve a API (`/api/...`), o painel web (arquivos do `dist/`) e as tarefas automáticas.
  A API antiga em Node foi removida em 18/10/2026; o Node ficou só para build do painel, docs e testes.
- **Multi-cliente (bases)**: cada cliente é uma "base" (tenant) com banco/schema próprio. O banco **master** guarda usuários,
  sessões, aparelhos, a lista de bases (`tenants_api`) e as trilhas de auditoria gerais.
- **Servidor de produção**: Ubuntu `192.0.2.124`, acesso só por chave (`%USERPROFILE%\.ssh\projecterp_ubuntu_ed25519`).
  O Windows antigo é só reserva.
- **Endereços**:
  - sistema: `https://servidor.tailnet-exemplo.ts.net:8443` (funciona dentro e fora da empresa; é o do QR dos aparelhos) e
    `https://servidor.tailnet-exemplo.ts.net` (443, cortado na rede da empresa); interno `http://192.0.2.124:3000`.
  - administração (bases de clientes): `https://servidor.tailnet-exemplo.ts.net:10000`, **só pela tailnet** (`tailscale serve`; precisa do Tailscale logado no computador). Não é pública nem acessível pela rede interna.

## 2. Mapa do repositório

| Pasta | O que é |
|---|---|
| `java-api/` | A aplicação (Java 25, Spring Boot 4.0, Maven `./mvnw`; ADR-004). Fontes em `src/main/java/com/projecterp/ponto`, testes em `src/test` |
| `src/` | Painel web (HTML/CSS/JS puro, sem framework). `index.html` + um `js/*.js` por tela |
| `dist/` | Painel gerado pelo `npm run build` (um por ambiente: `dist/acme`, `dist/empresa2`). Não editar à mão |
| `environments/` | `config.js` de cada ambiente do painel (nome, cores, base padrão) |
| `ponto-mobile/` | App de ponto/EPI (Capacitor). Tela inteira em `www/index.html`; Android em `android/` |
| `apk/` | APKs gerados (`PROJECT_ERP_Ponto_X.Y.apk`) |
| `deploy/linux/` | Instalação, publicação, serviços systemd, firewall, vigia do link, backup, retenção |
| `tools/teste/` | Testes automáticos (`npm test`) em cópia anonimizada do banco |
| `tools/` | Utilitários (anonimizar cópia, testes de senha/NR-1). `ngrok*`, `tunel*`, `cloudflared.exe` são **legado** (o link hoje é o Tailscale) |
| `scripts/` | Build do painel, ícones, dicionário de dados e PDFs da documentação |
| `importacao/` | Conversor do Saturno (SQL Server → PROJECT_ERP), em Python, chamado pela API |
| `migracao/` | Migração única do legado SQL Server → PostgreSQL (rotinas `calculo_*` etc.). Histórico; não roda no dia a dia |
| `sql/` | Scripts SQL avulsos |
| `docs/` | Manual, API, dicionário, mapas de telas (base da Maya), conformidade e este guia |
| `.github/` | CI (segredos, testes Java, SBOM, OSV), CodeQL manual e Dependabot |

Arquivos da raiz como `iniciar-*.cmd/.bat`, `dbconfig.js` e `producao-ubuntu.txt` são do Windows de reserva.

## 3. A API Java por dentro

### 3.1 Caminho de uma requisição

`Aplicacao` registra todas as rotas num objeto `web.Rotas` e põe o servlet `web.Frente` em `/*`. Para cada requisição a `Frente` faz,
nesta ordem:

1. `OPTIONS` → resposta do CORS (`Entrada.cors`).
2. Acha a rota (`Rotas.achar`, sem diferenciar maiúsculas, aceita barra final).
3. Cabeçalhos de segurança (`Entrada.seguranca`).
4. **Porta de administração** (`PortaAdmin.permitir`): `/api/admin/*` fora da `ADMIN_PORT` → 404 com o endereço certo.
5. Corpo JSON (`Entrada.corpo`).
6. Middlewares da rota (ex.: `Auth::api`, `Auth::escopo`, `Admin::soMaster`).
7. Handler da rota. Para `/api`, `LogApi.antes/depois` grava o log de alterações e o log do sistema.
8. Sem rota: `/api` → 404 JSON; o resto → arquivo do painel (`Estatico`).

`Auditoria.entrar/sair` deixa login e IP disponíveis para os gatilhos de auditoria do banco durante a requisição.

### 3.2 Pacotes

Padrão do PROJECT_ERP principal (`hub-api`): `controllers` → `services` → `dao` → banco. Detalhes em `docs/ESTRUTURA_DE_CODIGO.md` e no ADR-003.

| Pacote | Conteúdo |
|---|---|
| raiz | `Main` (sobe tudo, registra as rotas, 2º conector) |
| `configuration` | `AppConfig` (.env + credenciais do systemd), `JsonLog` |
| `cron` | `ScheduledTasks` (tarefas agendadas) |
| `components/http` | Entrada da web no Spring: `RequestEntryFilter` (CORS, preflight, cabeçalhos, porta de administração, 50 MB), `MvcRoutes` (tabela única de rotas, das anotações), `MvcAuditFilter` (log de alterações), `FallbackController`/`PanelFiles` (painel estático e 404) |
| `security` | `SecurityConfiguration` + `SessionAuthenticationFilter` (sessão, aparelho, papéis), `Credentials`, `ClientRequest`, `Mfa`, `Passwords`, `PasswordPolicy`, `AdminPort`, `SessionCookie` |
| `controllers` | Rotas HTTP por assunto (`ClockingController`, `TimesheetController`, `PersonsController`, `PpeController`, `FiscalController`...) |
| `services/<assunto>` | Regra de negócio (sem SQL): ponto, tratamento, fechamento, rotinas, pessoas, EPI, fiscal, NR-1, documentos... |
| `dao/<assunto>` | Todo o SQL, por assunto (ex.: `dao/clocking/ClockingDAO`, `dao/timesheet/TimesheetDAO`, `dao/ppe/PpeDAO`) |
| `dtos`, `model` | Dados entre as camadas e entidades de domínio |
| `db` | `TenantDatabases` (pools Hikari por base), `Sql` (consultas com `$1`), `Db` (pool ou cliente em transação), `Audit`, `Migrations` |
| `utils` | `Roles`, `DateUtils`, `CpfUtils`, `HashUtils`, `Constants`, `pdf`, `docx` (Mammoth), `image` |
| `tools` | `OpenApiGenerator`, `RouteLister` |

### 3.3 Escrevendo uma rota

Padrão antigo das rotas (hoje a rota fica no controller, a regra no service e o SQL no DAO; ver `controllers/SolicitationsController.java`):

```java
public static void registrar(Rotas app) {
    List<Rotas.Mw> site = List.of(Auth::api, Auth::escopo);       // só login do site
    app.get("/api/coisa", Admin.API, (req, res) -> {              // Admin.API = site OU aparelho liberado
        try {
            garantir(req);                                         // tabela própria criada na 1ª vez
            Map<String, Object> r = Sql.query(req.pool(), "SELECT ... WHERE id = $1", id).primeira();
            res.json(Js.obj("ok", true, "item", r));
        } catch (Exception e) { responder(res, e, "coisa"); }      // ErroValidacao → 400; resto → 500
    });
}
```

- Registre a classe em `Aplicacao.rotas()`. A ordem importa quando dois caminhos se sobrepõem (ex.: `/api/log/system` antes de `/api/log`).
- **Middlewares**:
  - `Admin.API` = `Auth::api` + `Auth::escopo`. Aceita o token de aparelho só nas rotas da lista a lista de rotas de aparelho em `security/Auth`;
    rota nova do app **tem que entrar nessa lista**, senão o celular recebe 403.
  - `Admin.MASTER` = só usuário master.
- **`req`**: `req.tenant` (base), `req.pool()` (pool da base), `req.empresas` (empresas liberadas; `null` = todas), `req.master`,
  `req.session.get("login")`, `req.q("x")` (query), `req.b("x")`/`req.body`, `req.params`.
- **Erros de validação**: `throw new ErroValidacao("mensagem para o usuário")`.
- **Transação**: `Sql.transacao(ds, db -> { ... })` ou `Db.Cliente` com `BEGIN/COMMIT/ROLLBACK`.
- **Reaproveitar uma rota existente** (mesma validação, recálculo e log): `IaRotas.chamarApi(req, "POST", "/api/timesheet/allowance", corpo)`.
  É assim que a aprovação de solicitações aplica o tratamento.
- **Escopo de empresa**: toda consulta de pessoa deve respeitar `req.empresas` (`fk_empr_hs_tb_01170 = ANY($n::int[])`).

### 3.4 Banco de dados

- **Tabelas legadas** `hs_tb_NNNNN` vêm do sistema SQL Server (ex.: `hs_tb_01170` pessoas, `hs_tb_01310` marcações,
  `hs_tb_01100` eventos, `hs_tb_01050` empresas, `hs_tb_01981` log do sistema). O cálculo de horas são **rotinas no banco**
  (`calculo_001`, `calculo_002` abono, `calculo_011` lançamento...), chamadas com `CALL`.
- **Tabelas novas da API** terminam em `_api` (ex.: `solicitacoes_api`, `log_api`, `cerca_locais_api`). Cada módulo as cria
  sozinho na 1ª chamada (`CREATE TABLE IF NOT EXISTS` + `ALTER ... ADD COLUMN IF NOT EXISTS`), guardando num `Set` as bases já prontas.
  Faça o DDL **fora** da transação do pedido.
- **Cuidados que já deram problema**:
  - a collation é não determinística: `LIKE` e regex precisam de `COLLATE "C"`;
  - `bytea` volta como mapa, use `Arq.bytes(...)`; `jsonb` volta já convertido (lista/mapa), não faça `Json.parse` de novo;
  - parâmetros são `$1, $2...` (como no `pg` do Node), não `?`.
- **Trilhas imutáveis** (gatilho recusa UPDATE/DELETE/TRUNCATE): `hs_tb_01981`, `log_api`, `ia_auditoria_api`, `bases_ativacoes_api`,
  `nr1_ativacoes_api`. Não tente corrigir linha de auditoria.
- **NSR**: gerado pelo banco por série (REP-P por CNPJ, ou por relógio físico); o banco recusa NSR repetido. A batida grava em
  dois passos (bruto + AFD com COMMIT, depois processa) com fila de 4 por base (`PontoRotas.entrarFila`).
- **Nada é apagado durante o contrato** (decisão do dono). Rosto 5 anos e GPS 2 anos contam **a partir do cancelamento**.
- Depois de mudar o banco, regenere o dicionário: `node scripts/gerar-dicionario.js`.

### 3.5 Configuração (`.env` / variáveis)

A `Config.env` lê, nesta ordem: variável do sistema → credencial cifrada do systemd (`$CREDENTIALS_DIRECTORY`) → `.env`.
No servidor o `.env` fica em `/opt/projecterp/.env` e os segredos (`PG_PASSWORD`, `MFA_CHAVE`) ficam cifrados em
`/etc/credstore.encrypted`. **Nunca** coloque valor de segredo em código, commit ou card.

| Variável | Para quê | Padrão |
|---|---|---|
| `PORT` | porta do sistema | 3000 |
| `ADMIN_PORT` / `ADMIN_HOST` | porta de administração (0 desliga) / interface onde ela escuta (só a máquina; de fora, `tailscale serve :10000`) | 3100 / 127.0.0.1 |
| `PG_HOST`, `PG_PORT`, `PG_USER`, `PG_PASSWORD` | PostgreSQL | — |
| `PG_DB_MASTER`, `PG_SCHEMA_MASTER`, `PG_DB_<BASE>`, `PG_SCHEMA_<BASE>` | bancos fixos | — |
| `PG_TENANT_MODELO`, `PG_BIN` | base modelo e binários do Postgres para criar base nova | — |
| `ADMIN_SENHA_INICIAL`, `ADMIN_BASE_INICIAL` | 1º admin em instalação nova (senha aleatória no log se vazio) | — / acme |
| `SENHA_EXPIRA_DIAS` | validade da senha (a senha é sempre gravada em Argon2id; `SENHA_FORTE` não existe mais) | 90 |
| `MFA_MASTER`, `MFA_CHAVE` | autenticador obrigatório para master / chave que cifra os segredos | — |
| `CORS_ORIGINS` | origens extras liberadas (o painel, o app e a rede interna já passam; sem `Allow-Credentials`) | vazio |
| `CERT_PFX`, `CERT_PFX_SENHA_ARQ` | certificado ICP-Brasil (assina AFD/AEJ e comprovante) e arquivo com a senha | sem: "Sem assinatura" |
| `OLLAMA_URL`, `IA_MODELO`, `IA_LIGADA`, `IA_TIMEOUT_S`, `IA_GPU` | Maya | localhost / qwen2.5:3b |
| `IA_DADOS` | `1` deixa a Maya consultar dados e propor ações; sem ele ela só usa o manual e abre telas (revisão, 29/10/2026) | desligado |
| `FERIADOS_TOKEN` | Invertexto (feriados estaduais) | só nacionais |
| `SATURNO_USER`, `SATURNO_PASSWORD`, `SATURNO_CERT`, `PYTHON` | importação do Saturno | — |
| `PAINEL_ENV` | qual `dist/<ambiente>` servir | — |
| `LOG_FORMATO` | `json` no servidor | — |
| `PROJECT_ERP_RAIZ` | pasta do projeto (onde está o `.env`) | procura sozinha |

### 3.6 Tarefas automáticas (`Tarefas.java`)

- Ao subir: cria/ajusta as tabelas do master e cria o `admin` em instalação nova.
- A cada hora: limpa sessões vencidas.
- 03:15: atualiza a base oficial de CAs (CAEPI do MTE).
- 03:30: consulta feriados (só cache; nenhum calendário muda sozinho).

## 4. Painel web (`src/`)

- `index.html` tem o menu, as seções (`<section id="view-...">`) e carrega um `js/*.js` por tela. Cada arquivo é uma IIFE que
  expõe `window.ALGO = { abrir }` e usa `api()`, `toast()` e `escapeHtml()` do `index.html`.
- **Tela nova**:
  1. crie a `section`, o item de menu (`data-view`), o gancho de abertura e a entrada em `GRUPO_DA_VIEW`;
  2. acrescente a tela em `IaRotas.TELAS` e documente em `docs/MAPA_DE_TELAS_SITE.md`, para a Maya saber dela;
  3. se tiver passo a passo, inclua em `js/tutoriais.js`.
- Estilos em `css/tema-projecterp.css` (tokens do tema) e CSS por módulo.
- **Build**: `npm run build` gera `dist/<ambiente>`. O `publicar.ps1` já faz isso.
- `js/selbusca.js` põe busca em todas as listas de seleção; `js/assistente.js` é a Maya; `js/tutoriais.js` são os passos guiados.

## 5. App (`ponto-mobile/`)

- Capacitor; toda a interface em `www/index.html` (ponto por rosto, espelho, comprovantes, pedidos ao RH, Meus EPIs,
  almoxarifado). Reconhecimento facial no aparelho (face-api/TensorFlow.js em WebGL).
- Funciona **offline**: dados em IndexedDB e fila de pontos/EPI que reenvia sem duplicar (com a hora real).
- O aparelho fala com a API com o **token do aparelho** (QR em Dispositivos). Só as rotas de a lista de rotas de aparelho em `security/Auth` aceitam esse token.
- Testar a interface no navegador: configuração `app-www` do `.claude/launch.json` (servidor estático na porta 8099).
- **Gerar APK** (Windows; o Java padrão da máquina é o 8, então aponte para o 21):

```bash
cd ponto-mobile && npx cap sync android
```

```bash
cd ponto-mobile/android && set JAVA_HOME=C:/Program Files/Android/openjdk/jdk-21.0.8 && gradlew assembleRelease
```

  Copie `android/app/build/outputs/apk/release/app-release.apk` para `apk/PROJECT_ERP_Ponto_X.Y.apk`. Antes, aumente
  `versionCode` e `versionName` em `android/app/build.gradle` (hoje: 16 / 2.5). Desde a 2.3 o APK é o **release**
  (sem depuração, código reduzido pelo R8, regras em `proguard-rules.pro`); sem `keystore.properties` ele é assinado com a
  chave de debug deste PC, a mesma das versões anteriores, para os aparelhos atualizarem sem desinstalar.

  **Cifra local (2.3):** o que o app guarda no aparelho vai cifrado (AES-GCM) com uma chave de dados embrulhada pelo
  Android Keystore (plugin `CofrePlugin`). **Credencial do colaborador (N2):** com o rosto reconhecido, o app pede
  `POST /api/app/credential` e manda `X-Colaborador` nas rotas de um colaborador. Desde 05/11/2026 o servidor **exige** a
  credencial (padrão `exigir`): aparelho no app 2.2 ou anterior recebe 403 nessas rotas até ser atualizado. Só em emergência,
  `CREDENCIAL_COLABORADOR=aviso` no `.env` do servidor volta a aceitar o app antigo (e avisa no log).

  **Senha de administrador sem internet (2.4):** o servidor não manda mais verificador de senha nenhum ao aparelho
  (`/api/sync/admins` traz só os logins; a coluna `ds_senha_off` é zerada na subida). Sem internet, o app aceita só quem já
  confirmou a senha **naquele aparelho** com internet ao menos uma vez.

  **Release assinado** (revisão de 29/10/2026): crie `ponto-mobile/android/keystore.properties` (fora do git) com
  `storeFile`, `storePassword`, `keyAlias` e `keyPassword` da chave da empresa e rode `gradlew assembleRelease`; sem o
  arquivo, só o debug é assinado (chave de debug). O app não faz backup do Android (`allowBackup=false`) e só fala http com
  `localhost` e `192.0.2.124` (`res/xml/network_security_config.xml`); aparelho ligado por http passa sozinho para o https
  do servidor (`basePublica` do `/api/auth/me`).

  **Desde o app 2.1 (30/10/2026) não há http:** a porta 3000 fechou na rede interna. Como a rede da empresa bloqueia o link do
  Tailscale, por dentro vale `https://192.0.2.124:3443` com o certificado da casa (`projecterp-https-interno.sh` no servidor;
  a autoridade pública está em `deploy/certificado/` e fixada no app em `res/raw/projecterp_interno_ca.crt`). O app troca sozinho
  entre `https://192.0.2.124:3443` (Wi-Fi da empresa) e `https://servidor.tailnet-exemplo.ts.net:8443` (fora). O certificado do
  servidor vale 2 anos: `sudo projecterp-https-interno.sh renovar` (mesma autoridade, o app continua confiando). Nos PCs do
  escritório o painel abre em `https://192.0.2.124:3443` depois de instalar `deploy/certificado/PROJECT_ERP-autoridade-rede-interna.crt`
  em "Autoridades de Certificação Raiz Confiáveis" (duplo clique no arquivo > Instalar certificado > Computador local).

## 6. Testes

```bash
npm test
```

Formata, compila e testa o Java (`mvnw spotless:check test package`), testa o conversor do Saturno, cria a **cópia anonimizada** `projecterp_teste_auto`, sobe a API
nela (porta 3299; administração 3399), roda `tools/teste/casos/*.js` e `tools/teste-senhas.js`, e apaga a cópia.
Último resultado: 137 ok, 0 falhas (28/10/2026). Detalhes e como escrever caso novo: [tools/teste/README.md](../tools/teste/README.md).

- Testes Java: `SegurancaTest`, `LogJsonTest`, `ComprovanteTest` (assinatura PAdES e PDF adulterado), `MayaBaseTest` (respostas da Maya).
- **Regra**: teste só em cópia anonimizada; nunca grave dado real em teste.
- No PowerShell, não passe a saída por `Select-Object -First` (corta o processo). Redirecione para arquivo.
- O CI do GitHub roda gitleaks, `mvnw spotless:check test package` (JDK 25), o teste do Saturno, SBOM e OSV a cada push.

## 7. Publicar

1. `npm test` passando.
2. Commit (o `publicar.ps1` recusa árvore suja; se sobrar `importacao/__pycache__/*.pyc`, restaure com `git checkout`).
3. Push para os dois remotos (`origin` e `acme`).
4. Publicar:

```bash
powershell -File deploy\linux\publicar.ps1 -Servidor root@192.0.2.124
```

Com `-DoCI` (revisão N13) ele não gera nada nesta máquina: baixa o pacote (jar + painel) que o CI gerou para o commit atual,
confere o sha256 e só publica se o CI passou nesse commit. Precisa do GitHub CLI (`gh auth login`). O registro marca
`origem=ci-run-<n>` ou `origem=local`. Proteja a branch `main` no GitHub (Settings > Branches: exigir o CI verde antes do merge).

**Mudança de estrutura no banco** (revisão N10): arquivo novo `java-api/src/main/resources/db/base/V<n>__descricao.sql` (bases
de cliente) ou `db/master/...` (master). Roda sozinho ao subir (master) e no primeiro acesso a cada base (`db/Migracoes`);
o histórico fica em `migracoes_base_api` / `migracoes_master_api`. Nunca edite um arquivo já publicado: crie o próximo
(a API não repara checksum na subida; um arquivo publicado editado faz a base ficar indisponível, com o erro no log).
Todas as bases migram na subida, antes de a porta abrir.

Ele gera o jar e o painel, envia, guarda o jar anterior (`/opt/projecterp/projecterp-api.anterior.jar`), atualiza os scripts de
root (vigia, backup), reinicia o serviço, confere o `/api/health` e registra a publicação. Termina com `no ar (<commit>)`.

**Voltar a versão anterior** (no servidor):

```bash
cp /opt/projecterp/projecterp-api.anterior.jar /opt/projecterp/projecterp-api.jar && systemctl restart projecterp-api
```

Depois de publicar, crie/atualize o card no Jira (projeto ML): tipo Tarefa, descrição em tópicos e `Commit: <hash>`.

## 8. Servidor (operação)

| Item | Onde / como |
|---|---|
| API | serviço `projecterp-api` (`/opt/projecterp`, usuário `projecterp`); drop-in `/etc/systemd/system/projecterp-api.service.d/admin.conf` (`ADMIN_URL`) |
| Logs | `journalctl -u projecterp-api -f`; só erros: `journalctl -u projecterp-api -o cat \| jq 'select(.nivel=="erro")'` (2 GB / 180 dias) |
| Link público | Tailscale Funnel: 443 e 8443 → 3000 (públicos). Administração: `tailscale serve` 10000 → 3100 (só tailnet). `tailscale funnel status` / `tailscale serve status` |
| Vigia | `projecterp-vigia.timer` (3 em 3 min) religa API, `tailscaled`, Funnel e DNS; `journalctl -u projecterp-vigia`. Não resolve Tailscale deslogado (precisa do dono) |
| Firewall | `ufw` por `/usr/local/sbin/projecterp-firewall.sh` (fonte `deploy/linux/firewall.sh`): 22, 3000, 3100, 1433 e AnyDesk só das redes internas |
| Backup | `projecterp-backup.timer` 02:00, `/var/backups/projecterp`, 14 dias, cifrado com age (chave do servidor + chave de recuperação do dono). Cópia FORA do servidor pelo `/etc/projecterp-backup/externo.conf` (`DESTINO=rclone:...` ou `ssh:...`). `sudo projecterp-backup.sh status` |
| Teste de restauração | `projecterp-restauracao.timer` dia 1 às 04:00; resultado em `/var/log/projecterp/restauracao.log` |
| Maya | serviço `ollama` (127.0.0.1:11434), modelo `qwen2.5:3b` na GTX 1650. `ollama ps` |
| Cliente cancelado | Bases › Cancelar (só tira do ar). Zip e descarte só à mão: `projecterp-encerrar-cliente.sh` / `projecterp-retencao.sh --descartar` |
| Alerta | `projecterp-alerta.timer` (5 em 5 min): API, PostgreSQL, `/api/health`, backup do dia, teste de restauração, disco > 85% e Funnel. `journalctl -t projecterp-alerta`; `sudo projecterp-alerta.sh status` |
| SQL Server (1433) e AnyDesk | são do dono, não mexer |

**Alerta por e-mail.** O `projecterp-alerta.sh` (fonte `deploy/linux/alerta.sh`, instalado pelo `publicar.ps1`) sempre registra no journal.
Para receber e-mail, o responsável cria `/etc/projecterp-alerta/alerta.conf` (dono root, `chmod 600`) com as linhas
`SMTP_URL=smtps://servidor:465` (ou `smtp://servidor:587`, que exige STARTTLS), `SMTP_USER=`, `SMTP_SENHA_ARQ=/etc/projecterp-alerta/smtp.senha`,
`PARA=` (um ou mais, separados por vírgula) e `DE=`. A senha fica **só** no arquivo apontado por `SMTP_SENHA_ARQ`, digitada pelo
responsável (`sudo install -m 600 /dev/null /etc/projecterp-alerta/smtp.senha` e depois editar), nunca no script nem no `.conf`.
Opcionais: `HEARTBEAT_URL=` (monitor externo, ex.: healthchecks.io: o servidor dá um "ping" a cada 5 min e o monitor avisa se ele
parar de chegar, ou seja, servidor ou internet fora), `URL_PUBLICA=https://servidor.tailnet-exemplo.ts.net:8443` (avisa se o certificado vence
em menos de 14 dias) e `LIMITE_DISCO=85`. Teste com `sudo projecterp-alerta.sh testar`. O e-mail só sai quando a situação muda (inclusive
"normalizado") ou a cada 6 h enquanto o problema continuar (estado em `/var/lib/projecterp-alerta/ultimo`).

Instalação do zero e histórico do servidor: [deploy/linux/README.md](../deploy/linux/README.md).

## 9. Problemas conhecidos e como resolver

| Sintoma | Causa provável | O que fazer |
|---|---|---|
| Link público não abre | Funnel caiu, nome sumiu do DNS ou Tailscale deslogado | `tailscale funnel status`; `journalctl -u projecterp-vigia`; se deslogado, o dono entra no Tailscale |
| Na empresa não abre, fora abre | a rede da empresa corta `*.ts.net` na 443 | usar `:8443` (ou `http://192.0.2.124:3000` na rede interna) |
| "Bases de clientes ficam só no endereço de administração" | abriu Bases pela porta normal | usar `:10000` ou `192.0.2.124:3100` |
| Celular recebe 403 "rota não permitida para dispositivo" | rota do app fora de a lista de rotas de aparelho em `security/Auth` | incluir o padrão da rota na lista e publicar |
| Batidas lentas ou erro com muita gente batendo | pool ocupado | a fila (4 por base) segura; ver `journalctl` por "timeout" e o tamanho do pool em `Bases` |
| AFD/comprovante "Sem assinatura" | certificado não instalado | instalar o .pfx (`CERT_PFX`/`CERT_PFX_SENHA_ARQ`), card ML-34 |
| Maya fora / lenta | Ollama parado ou caiu para CPU | `systemctl status ollama`; `ollama ps` (deve mostrar 100% GPU) |
| Maya ensina caminho errado | falta sinônimo ou trecho no mapa de telas | ajustar `IaRotas.SINONIMOS`, o prompt ou `docs/MAPA_DE_TELAS_*.md`; acrescentar pergunta no `MayaBaseTest` |
| Busca com acento/maiúscula não acha | collation não determinística | `COLLATE "C"` com `lower()`/`unaccent` na consulta |
| `npm test` para com "nome real na cópia" | anonimização incompleta | conferir `tools/anonimizar-copia.sql`; nunca seguir com dado real |
| `publicar.ps1` recusa | árvore suja | commit ou restaurar o `.pyc` do Saturno |
| `mvnw` falha no Windows | Java antigo no PATH | `JAVA_HOME` no JDK 25 (ex.: `C:\SCRIPT\tools\jdk-25.0.5+8`) |

## 10. Regras do projeto

- Teste só em cópia anonimizada; dado de produção só muda com aprovação explícita do dono.
- Não ler nem copiar segredos (`.env`, pgpass, certificados). Senhas são digitadas pelo responsável.
- Nada de cliente é descartado durante o contrato.
- O campo `codfolha` é **Folha**, nunca "Matrícula".
- Integração SmarAPD/Saturno da folha é outro projeto (`C:\Projects\INTEGRACAO_SMARAPD_SATURNO`).
- Toda tela ou rota nova: atualizar o mapa de telas (Maya), o manual e, se for do app, a lista de rotas de aparelho em `security/Auth`.
- Cadastro novo (ou campo novo num cadastro): incluir em `controllers/SpreadsheetsController.java` (Configurações › Planilhas). Cada
  cadastro ali é uma lista de colunas + exportar (lê pela rota de lista/detalhe) + gravar (chama a rota de criar/alterar do próprio
  cadastro com `AiController.callApi`, então validação e log são os mesmos da tela). O teste `casos/12-planilhas.js` confere que
  todo cadastro gera modelo e exportação.
