# API em Java (java-api)

Spring Boot 4 + Java 25 (Maven, `./mvnw`). É a API inteira do PROJECT_ERP: rotas, painel web (`dist/<PAINEL_ENV>`), 404, OPTIONS e as
tarefas automáticas. Ela nasceu da conversão da API em Node (`server.js` + `routes/*.js`), com paridade comprovada
(status, corpo e cabeçalhos) antes da troca; o Node foi removido do projeto em 18/10/2026. Os nomes entre parênteses
na tabela abaixo são os arquivos do Node de onde cada módulo veio.

```
cliente ──► Java :3000 ──► rotas, painel (dist/), 404, OPTIONS e as tarefas
```

## Base nova (ml-7, ADR-004) e a transição

A API trocou de base para a do `hub-api` **um módulo por vez**, sem parar de funcionar
(ADR-004, [plano](../docs/PLANO_ML7_REVISAO.md)). Com o
último grupo (Maya, planilhas e log de alterações) o roteador legado saiu inteiro (`FrontController`, `Router`, `Request`,
`Response`, `RequestPipeline`, `LegacyRoutes`, `Auth.authMW`): tudo é atendido pelo Spring.

```
pedido ─► RequestEntryFilter ─► Spring Security ─► Spring MVC ─┬─ @RestController (MvcRoutes) ─► service ─► DAO (jOOQ)
  (CORS + preflight, cabeçalhos,   (/api/**: sessão, aparelho,   └─ FallbackController: arquivos do painel (PanelFiles),
   porta de administração, 50 MB)   papéis, auditoria/log)          404 do /api e o "Cannot GET" final
```

- **Módulos já migrados:** Calendários (`/api/registrations/calendars`, contrato em
  [docs/contrato/calendars.md](../docs/contrato/calendars.md)); Documentos (`/api/documents`, `/api/app/documents`,
  [docs/contrato/documents.md](../docs/contrato/documents.md)); Pessoas, listas de apoio, justificativas e app/sync
  de pessoas ([persons.md](../docs/contrato/persons.md)); jornada, situações, tolerâncias e escalas
  ([persons-extra.md](../docs/contrato/persons-extra.md)); manutenção geral
  ([maintenance.md](../docs/contrato/maintenance.md)); empresas, horários, tabelas de HE e parâmetros
  ([registrations.md](../docs/contrato/registrations.md)); horas-aula, eventos, mensagens e locais
  ([class-hours.md](../docs/contrato/class-hours.md), [events.md](../docs/contrato/events.md),
  [messages.md](../docs/contrato/messages.md), [locations.md](../docs/contrato/locations.md)); **ponto e jornada**:
  batidas, sync e comprovante ([clocking.md](../docs/contrato/clocking.md)), fiscal AEJ/AFD/ARP
  ([fiscal.md](../docs/contrato/fiscal.md)), tratamento, coletivo e a grade ([timesheet.md](../docs/contrato/timesheet.md)),
  solicitações ([solicitations.md](../docs/contrato/solicitations.md)), fechamento
  ([closure.md](../docs/contrato/closure.md)), apuração do app ([time-calculation.md](../docs/contrato/time-calculation.md)),
  rotinas e exportação para a folha ([routines.md](../docs/contrato/routines.md)), relatórios
  ([reports.md](../docs/contrato/reports.md)) e importação do Saturno em Java com mssql-jdbc
  ([import.md](../docs/contrato/import.md)). Escopo de empresa e de colaborador em
  `services/scope/CompanyScopeService`; motor de cálculo em `dao/calculation/CalculationRoutinesDAO`; grade em
  `services/timesheet/GridService`; trabalho em segundo plano com a sessão de quem pediu (`Credentials.wrap`/`runAs`);
  rosto em `services/face/FaceService` + `utils/FaceUtils` (o que a batida usa do rosto e do NR-1 passa por
  `services/clocking/PunchFaceService`); **acesso**: autenticação, MFA e saúde ([auth.md](../docs/contrato/auth.md)), usuários e aparelhos
  ([users.md](../docs/contrato/users.md)), bases de clientes — base nova por migrações Flyway (trilha única `db/base`, cuja V1 é a estrutura do Saturno; ADR-005),
  sem `pg_dump`/`psql`, e a base a partir de um Saturno lida pelo `SaturnoDAO` (mssql-jdbc; nenhum processo Python)
  ([tenants.md](../docs/contrato/tenants.md)), credencial do colaborador ([credential.md](../docs/contrato/credential.md)),
  gestor de pessoas ([people-manager.md](../docs/contrato/people-manager.md); o cadastro de rosto offline confere a
  liberação por `PeopleManagerService.registrationGrant`) e painel gerencial ([dashboard.md](../docs/contrato/dashboard.md)).
  Sessões, aparelhos e credencial do almoxarifado em `services/auth/SessionService`; MFA pendente e senha vencida são os
  papéis `ROLE_AUTH_MFA_PENDING`/`ROLE_AUTH_PASSWORD_PENDING`; o `X-Almox` dá só `ROLE_WAREHOUSE` (só `WAREHOUSE_ROUTES`).
  **EPI** ([ppe.md](../docs/contrato/ppe.md): `PpeController`, `PpeAppController`, CAEPI por `HttpClient` em
  `cron/CaepiJob`; as rotas de almoxarifado são as `WAREHOUSE_ROUTES`, únicas que o `X-Almox` alcança) e **NR-1**
  ([nr1.md](../docs/contrato/nr1.md): `Nr1Controller`, motor `services/nr1/Nr1Engine`, chave de todas as bases em
  `Nr1KeysDAO`). **Configurações e Maya**: log de alterações e log do sistema ([log.md](../docs/contrato/log.md):
  `LogController`, gravação em `services/log/ChangeLogWriter` chamada pelo `MvcAuditFilter`), planilhas de cadastro
  ([spreadsheets.md](../docs/contrato/spreadsheets.md): um arquivo por cadastro em `services/spreadsheets/sheets`, que
  chamam os services dos módulos direto, sem HTTP interno) e a Maya ([ai.md](../docs/contrato/ai.md): ferramentas sobre
  os services, rotas só pela tabela única `MvcRoutes`). O painel estático (`components/http/PanelFiles`, mesmos
  cabeçalhos, CSP das páginas de erro e ETag `W/"tamanho-mtime"`) e a porta de administração (conector do Tomcat em
  `Main`, regra em `security/AdminPort`, conferida no `RequestEntryFilter`) também. A gravação desse grupo foi conferida
  contra a produção (8684ec2): o `log_api` grava o mesmo módulo, ação, tabela e campos (com `js_dados` `{}` ao lado das
  mudanças e os valores no texto de antes), cada linha da planilha grava como pedido da API para ela mesma (IP
  `127.0.0.1`) e com os valores lidos como cada cadastro lia o texto, e a auditoria da Maya guarda as ações no formato de
  antes (`ChangeLogWriteParityTest`, `SpreadsheetWriteParityTest`). O painel (`web/`) já lê os contratos novos dessas três
  telas. O trim e o número "como o JS" que as auditorias usam ficam em `utils/TextUtils` (`trimSpaces`, `shortestNumber`).
- **Padrão de um módulo migrado:** `controllers/XController` (`@RestController`, `@Secured` com `utils/Roles` em todo
  endpoint, `@Valid`, sem try/catch) → `services/x/XService` (`@Service`, `@Transactional`, sem HTTP) →
  `dao/x/XDAO` (`@Repository`, `TenantDsl`/`MasterDsl` + classes de `jooq/entities`, nada de SQL em string) e
  `dtos/x/*` (records em inglês). Erros: `exceptions/` + `GlobalExceptionHandler` (`{ status, message, code }`).
- **Segurança:** `security/SecurityConfiguration` + `SessionAuthenticationFilter` (os mesmos tokens de hoje) e
  `security/Credentials.current()` (tenant, schema, empresas, login, IP). O schema da base vem **só** da sessão.
- **Banco:** todo DDL em `src/main/resources/db/{base,master}` (Flyway, `db/Migrations`); renome para inglês escrito e
  desligado em `db/rename` ([docs/contrato/banco.md](../docs/contrato/banco.md)). As migrações do master e de TODAS as
  bases rodam na subida, antes de a porta abrir (`Main` → `ScheduledTasks.migrateAtStartup`); uma base que falha fica
  indisponível (`TENANT_UNAVAILABLE`, `/api/health` degradado, detalhe no log) e as outras sobem. Migração publicada não
  é editada nem "reparada" no boot: a correção vai num arquivo novo. Todo acesso a banco é jOOQ (não há mais `Sql`/`Db`).
  O cast integer → boolean das rotinas é pré-requisito do banco (`deploy/sql/prerequisito-banco.sql`, superusuário).
- **Configuração:** `configuration/ApiProperties` (tipada, validada na subida). Variáveis em inglês com os nomes antigos
  aceitos (`configuration/EnvAliases`): `PASSWORD_EXPIRY_DAYS` (`SENHA_EXPIRA_DIAS`),
  `MFA_KEY` (`MFA_CHAVE`), `EMPLOYEE_CREDENTIAL_MODE` (`CREDENCIAL_COLABORADOR`), `ADMIN_INITIAL_PASSWORD`
  (`ADMIN_SENHA_INICIAL`), `ADMIN_INITIAL_TENANT` (`ADMIN_BASE_INICIAL`), `PANEL_ENV` (`PAINEL_ENV`), `PG_TEMPLATE_TENANT`
  (`PG_TENANT_MODELO`), `INTERNAL_HTTPS_*` (`HTTPS_INTERNO_*`), `HOLIDAYS_API_TOKEN` (`FERIADOS_TOKEN`), `AI_*` (`IA_*`),
  `CERT_PFX_PASSWORD_FILE` (`CERT_PFX_SENHA_ARQ`), `DAY_OPENING*` (`ABERTURA_*`), `LOG_FORMAT` (`LOG_FORMATO`),
  `PROJECT_ERP_ROOT` (`PROJECT_ERP_RAIZ`). As demais (`PORT`, `ADMIN_PORT`, `PG_*`, `CORS_ORIGINS`, `MFA_MASTER`...) não mudaram.

### Comandos

```bash
export JAVA_HOME=/c/SCRIPT/tools/jdk-25.0.5+8        # JDK 25
./mvnw spotless:check test package                    # o que o CI roda; jar em target/projecterp-api.jar
./mvnw spotless:apply                                 # formata o Java (palantir)
./mvnw test-compile exec:java@openapi                 # regenera src/test/resources/openapi.yaml (OpenApiTest confere)
./mvnw -q test-compile exec:java@routes               # lista as rotas (legado + Spring MVC)
node tools/jooq/ddl-para-jooq.js && ./mvnw -Pjooq-codegen generate-sources      # regenera jooq/entities
```

**jOOQ sem banco:** não há PostgreSQL nesta máquina (e não se sobe um). O `DDLDatabase` do jOOQ interpreta um DDL; como ele
não entende o dump inteiro (funções plpgsql, `DO`, gatilhos, collation `ci_as`), `tools/jooq/ddl-para-jooq.js` monta em
`target/jooq-ddl/schema.sql`, só com arquivos desta pasta (`db/base`, cuja V1 é a estrutura, e `db/master`), uma cópia com a estrutura (tabelas, colunas, chave primária/única, sem `DEFAULT`, `text`
como `varchar`) em dois schemas lógicos, `tenant` e `master`. Migração nova que cria ou altera tabela = rodar os dois
comandos e commitar `jooq/entities` junto. `--english` aplica também `db/rename` (para quando o renome for ligado).

### Migrar o próximo módulo (etapa 2)

1. Ler o controller, service e DAO legados do módulo; listar rotas, parâmetros, campos de entrada e saída, mensagens e
   status de cada uma.
2. Escrever `docs/contrato/<módulo>.md` no formato de `calendars.md` (rotas camelCase, parâmetros e valores do caminho em
   inglês, campos em inglês, erros no formato novo).
3. Papéis em `utils/Roles` (`ROLE_<DOMÍNIO>_READ/WRITE/...`) e em `Roles.forPanelUser`/`forDevice` conforme quem acessa hoje;
   se aparelho acessa, o padrão da rota entra em `SecurityConfiguration.DEVICE_ROUTES`.
4. DAO em jOOQ (`TenantDsl`/`MasterDsl`, `PersonConditions` para pessoa ativa e escopo de empresa); service `@Service` com a
   regra (IDOR/escopo de empresa com `Credentials`); DTOs records com Jakarta Validation; controller `@RestController`.
5. Apagar as classes legadas do módulo e acertar quem chamava (ex.: as planilhas e a Maya chamam o service direto; rota
   citada fora do controller entra numa tabela conferida pelo `RouteTablesTest`). Se o módulo tinha `ensure*`/`READY`
   com valores iniciais, levar para migração Flyway.
6. Pacotes do módulo nas listas `MIGRATED_SERVICES`/`MIGRATED_DAOS` do `ArchitectureTest`; testes de service (DAO mockado)
   e um teste web como `CalendarsWebTest`; adaptar os casos de `tools/teste`.
7. `./mvnw spotless:apply`, `./mvnw compile exec:java@openapi` (só as rotas do módulo mudam), `./mvnw spotless:check test
   package`; ApiLog: se a rota de edição está em `ApiLog.TABLES`, conferir o caminho novo.

## Módulos

| Módulo | Rotas |
|---|---|
| Autenticação e saúde (`server.js`) | `POST /api/auth/login`, `refresh`, `logout`, `base`, `senha`, `mfa/*` · `GET /api/auth/me`, `/api/auth/mfa` · `GET /api/health`, `/api/version` |
| Núcleo: pessoas (`rotas/nucleo/PessoasRotas`) | lookups, justificativas, pessoas (lista, cadastro, sugestões, CPF, busca), foto (`/image` em JPEG/PNG/WebP), rosto, autorização offline, `/api/sync/admins`, `/api/app/cpf` |
| Núcleo: batidas (`server.js` + `routes/batida.js`) | reconhecer e registrar (REP-P/ARP + NR-1), dias, marcação, abono, virada, sync do app |
| Núcleo: administração | usuários, nova senha, desligar MFA, dispositivos e QR, credencial do almoxarifado |
| Cadastros (`cadastros.js`, `eventos.js`, `calendarios.js`, `pessoas-extra.js`) | empresas (+ logo), horários, tabelas de HE, parâmetros (+ assistente), eventos e resumos, calendários e feriados, jornada, situações, tolerâncias, escalas |
| Apoio (`dashboard.js`, `coletivo.js`, `mensagens.js`, `locais.js`, `nr1-api.js`) | painel, tratamento coletivo, mensagens do app, locais e cerca virtual (+ CSV), NR-1 (com a chave por empresa) |
| Tratamento, relatórios, rotinas (`tratamento.js`, `relatorios.js`, `rotinas.js`) | grade, marcações, abonos, cálculo · espelho, fechamento, ocorrências, totalizador, banco de horas · recálculo, AFD, limpeza, programação de abonos |
| Fechamento (`fechamento.js`) | todas as rotas, inclusive fechar com publicação para assinar, período, reabrir, voltar e o automático |
| Documentos e EPI (`documentos.js`, `epi.js`) | documentos e assinaturas (PDF/HTML/ZIP), materiais e EPI (58 rotas, CAEPI, termos, inventário, app do gestor, Excel/PDF) |
| Fiscal, bases, importação, Maya (`fiscal.js`, `afd-repp.js`, `bases.js`, `importacao.js`, `ia.js`) | AEJ, AFD, ARP · bases de clientes (Flyway `db/base`, Saturno pelo `SaturnoDAO`) · Saturno · Maya (Ollama, com auditoria) |
| Middlewares (`server.js`) | CORS (com o preflight), cabeçalhos de segurança, JSON de até 50 MB, `authMW`, escopo por empresa, `soMaster`, tratador de erro |
| Painel e tarefas | painel `dist/<PAINEL_ENV>` igual ao `express.static` (`web/Estatico`), 404 do `/api` e o "Cannot GET" final, rotas sem diferenciar maiúsculas e com barra final, e as tarefas (`Tarefas`): tabelas da API e admin ao subir, limpeza de sessões a cada hora, base CAEPI a cada 6 h; a Maya é aquecida ao subir (`IaRotas`) |

PDF, Excel e ZIP usam `utils/pdf/PdfLib` (pdf-lib sobre o PDFBox), a biblioteca oficial do mammoth em Java
(`org.zwobble.mammoth:mammoth`, Word → HTML, em `utils/docx/DocxConverter` com a proteção contra zip bomb), Apache POI e
`java.util.zip`.

Diferenças conhecidas em relação ao Express de antes, todas fora do uso normal:
- o Tomcat escreve `Content-Type` sem o espaço depois do `;` (é o mesmo cabeçalho);
- uma URL com `%` inválido (ex.: `/a%zz`) o Tomcat recusa sozinho com 400; o Express dava 404/400.

## O que ainda vem do legado

O pacote `utils/js` (`Js`, `Json`, `JsDate`, que imitavam o JavaScript) saiu com o último módulo. Continuam, só para
quem ainda não foi para o jOOQ (abertura do dia, motor de cálculo de `CalculationEngineDAO`, subida do master em
`MasterSchemaDAO`/`MasterBootstrapService`, pools em `TenantDatabases` e a checagem do NSR em `Audit`):

- `db/Sql` e `db/Db`: SQL em texto com `$1`, valores Java (int4 `Integer`, datas `java.time`, `int8`/`numeric` como
  texto) e `BEGIN`/`COMMIT`/`ROLLBACK` na mesma conexão.

As respostas HTTP mantêm o que o painel e o app esperam: `configuration/JsonEtagFilter` (o mesmo ETag fraco e 304 das
respostas JSON) e `components/http/PanelFiles` (os mesmos cabeçalhos dos arquivos do painel).

## Testes

```bash
java-api\mvnw.cmd spotless:check test package
```

Testes sem banco (senhas, autenticador, utils, migrações, configuração, arquitetura e o contexto Spring inteiro com o
piloto de calendários). Rodam também no CI.

```bash
node tools/teste-senhas.js paridade_t http://127.0.0.1:3200
```

Numa **cópia** do banco (`paridade_t`), contra a Java na porta 3200: senhas Argon2id, aparelho só
com usuários do próprio cliente, token só no cabeçalho, chave do NR-1, MFA e auditoria da Maya. O teste recusa rodar no
banco real. Apague a cópia depois.

## Senhas dos usuários

Gravadas sempre em Argon2id (`security/Passwords`, `Argon2PasswordEncoder` do Spring Security, m=19456 t=2 p=1).
PBKDF2 e o sha256 sem sal de antes só são CONFERIDOS e regravados em Argon2id no primeiro login certo
(`AuthService.upgradeOldHash`). `ds_senha_off` está aposentado: nada da senha sai do servidor.

## Rodar

```bash
java-api\gerar.cmd
```

Gera `target/projecterp-api.jar` (JDK 25, ex.: `C:\SCRIPT\tools\jdk-25.0.5+8`).

```bash
iniciar-api-java.cmd
```

Sobe a API na 3000 com a **cópia conferida** `java-api\producao\projecterp-api.jar` e reinicia sozinha se parar. A produção
roda no Ubuntu (`deploy/linux/`); este Windows é reserva.
