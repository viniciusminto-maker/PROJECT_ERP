# ml-7 — resposta às revisões do Lincoln (API #7 e app #6, 17/11/2026)

Decisão do Vinicius: **fazer tudo** — limpeza (A), troca de contrato (B) e troca da base da API para o padrão do hub-api (C).
Cada comentário abaixo tem uma ação e uma etapa. A troca de contrato sai **numa versão só** (API + painel + APK 3.2.0), para os
clientes trocarem uma vez, como pedido na revisão.

## Decisões técnicas (registradas no ADR-004)

| Tema | Decisão | Por quê |
|---|---|---|
| Build | Maven (`mvnw` 3.9.12), Java 25, Spring Boot 4.0, Lombok, Log4j2 | igual ao `hub-api` |
| Web | `@RestController` + `@RequestMapping`, DTO (record/Lombok) com `@Valid`, `GlobalExceptionHandler` | sai `Router`/`Request`/`Response`/`FrontController`/`StaticFiles` |
| Segurança | Spring Security: filtro que lê os tokens de hoje (sessão, `Device`, cookie) + `@Secured(ROLE_...)` em todo endpoint, papéis em `utils/Roles` | aparelhos pareados continuam valendo, sem novo pareamento |
| Bloqueio de login | tabela `login_attempts_api` (no banco, não na memória) | funciona com mais de uma instância; o servidor não tem Redis |
| Banco | jOOQ (`DSLContext`, classes geradas em `jooq/entities`, versionadas como no hub-api) e Flyway para **todo** DDL | sai `db/Sql.java`, `Db`/`Sql.Db`, SQL em string e o `CREATE TABLE IF NOT EXISTS` em tempo de execução |
| Multiempresa | schema da empresa por `RenderMapping` do jOOQ, vindo **só** da sessão | mesma regra de hoje, num lugar só |
| Nomes no banco | tabelas e colunas `*_api` (criadas pela API) em inglês por migração Flyway (`ALTER TABLE ... RENAME`, sem copiar dado) | sem perda de dado; tabelas do Saturno (`hs_tb_*`) ficam para decisão do time, como o próprio revisor indicou |
| Enums gravados | valores em inglês com migração `UPDATE` dos registros existentes | enum lê só o valor novo |
| Rotas | camelCase, parâmetros e valores do caminho em inglês, tabela única de rotas + teste | `docs/ROTAS_EM_INGLES.md` vira antigo → novo atualizado |
| JSON | campos em inglês (DTO por resposta) | painel e app mudam juntos |
| JS dentro do Java | sai o pacote `utils/js` (`Js`, `JsDate`, `Json`), `java.time`/`BigDecimal`/Jackson | |
| DOCX | `org.zwobble.mammoth:mammoth` (oficial, BSD-2) no lugar da tradução de 2.649 linhas | |
| Processos externos | Saturno por `mssql-jdbc` (sai o `saturno.py`), CAEPI por `HttpClient` (sai o `curl`), base nova por migrações Flyway (sai `pg_dump`/`psql`) | |
| Configuração | `@ConfigurationProperties` tipado, variáveis de ambiente em inglês (as antigas lidas como apelido durante a transição) | o servidor já tem um `.env`; nada para de subir |
| Logs/comentários | inglês, `@Log4j2`/`@Slf4j`, `log.error(ExUtils.formatEx(e))` | texto de tela continua em PT-BR |
| App | rotas camelCase, chaves locais e tabelas SQLite em inglês **com migração na leitura** (sem perder batida, fila ou a chave do banco cifrado), um núcleo HTTP + `api/<domínio>` | |

## Comentários → ação

### API #7

| # | Comentário | Ação | Etapa |
|---|---|---|---|
| 1 | rotas em kebab-case | camelCase em todas | B |
| 2 | parâmetros/valores do caminho em PT | `:type(punch|allowance)` etc. | B |
| 3 | JSON em PT, `Js.obj` | DTO em inglês por resposta | B/C |
| 4 | tabelas/colunas `*_api` em PT | migração Flyway de renome | B |
| 5 | enums gravados em PT | migração de valores + enum | B |
| 6 | service registrando rota (`Nr1KeyService`...) e service → controller | rotas nos controllers, service sem HTTP | C |
| 7 | controller com tabela/DAO | controller → service → DAO | C |
| 8 | `respond(...)` em 20 controllers | `GlobalExceptionHandler` | C |
| 9 | `iso`/`br`/`today`/`864e5` copiados | `utils/DateUtils` | A |
| 10 | `transaction()` em 12 DAOs, duas `Db` | `@Transactional` | C |
| 11 | filtros SQL repetidos (ativo, empresa, CPF) | condições jOOQ compartilhadas (`PersonConditions`) | C |
| 12 | métodos de DAO com o mesmo SQL | um método por consulta | C |
| 13 | `READY` + `createX()` (DDL em requisição) | Flyway | C |
| 14 | CPF/hash/base64 duplicados | `utils/CpfUtils`, `EncryptUtils` | A |
| 15 | listas de rotas em regex (`Auth`, `ApiLog`, `AiController`) | `@Secured` no endpoint + tabela única de rotas + teste | C |
| 16 | `Mammoth` reimplementado | biblioteca oficial | C |
| 17 | números e textos de regra soltos; usuário `1` na auditoria | `utils/Constants`, `enums/`, usuário real gravado | A |
| 18 | métodos gigantes | passos nomeados | A/C |
| 19 | Express escrito à mão | Spring MVC | C |
| 20 | comentários/logs em PT e menções ao Node | inglês, sem Node | A |
| 21 | controllers `final` + `register(Router)` | `@RestController` | C |
| 22 | services `static` | `@Service` com injeção | C |
| 23 | DAOs `static` com SQL em string | `@Repository` + jOOQ | C |
| 24 | `authMW` + estado em memória | Spring Security + bloqueio no banco | C |
| 25 | logger à mão, concatenação | `@Log4j2`/`@Slf4j`, `ExUtils` | C |
| 26 | `AppConfig.env(...)` espalhado | `@ConfigurationProperties` | C |
| 27 | Python/curl/pg_dump | Java | C |
| 28 | Gradle/21/Boot 3.5, sem jOOQ, Spotless | Maven/25/Boot 4, jOOQ; formatação continua no CI | C |
| 29 | pacote `Js` | removido | C |
| 30 | `Sql.java` com parsers próprios | removido (jOOQ) | C |

### App #6

| # | Comentário | Ação |
|---|---|---|
| 1 | `api/client.ts`, `api/panel.ts`, telas em PT | nomes em inglês |
| 2 | `setInterval` | timers com intervalo nomeado |
| 3 | números soltos (`864e5`, timeouts) | `constants/` (`DAY_MS`, `*_TIMEOUT_MS`) |
| 4 | HTTP dentro das telas, rotas repetidas | `api/<domínio>` + objeto de rotas por domínio |
| 5 | login duplicado, três pilhas HTTP | um núcleo HTTP (`request`) + domínios em cima |
| 6 | colunas do banco na tela (`PK_ID_HS_TB_01170`) | mapper na borda da API |
| 7 | tipos/protocolo da WebView em PT | inglês |
| 8 | comentários em PT | inglês |
| 9 | Prettier com aspas duplas | aspas simples, igual ao hub-app |
| 10 | `toBrDate`/`initials`/`dayOf` duplicados | um só em `utils/` |
| 11 | `AppProvider` com regra demais | regras em `services/`, `value` memoizado, `enrich` via `setPeople` |
| 12 | `storage` importando componente | `pbkdf2` em `utils/`, tipos em `types/` |
| 13 | rotas kebab-case | `clockIn.tsx`, `hrFaces.tsx`, `ppeMenu.tsx` |
| 14 | SQLite em PT | `punches`... com migração versionada |
| 15 | fila de EPI em PT | chaves novas, leitura compatível |
| 16 | SecureStore em PT | chaves novas, cópia antes de apagar (a chave do banco cifrado nunca se perde) |
| 17 | chips copiados 5× | `ChipGroup` |
| 18 | `/api/auth/me` e `errorMessage` repetidos | `deviceInfoOf`, `errorMessage` |
| 19 | contagem regressiva duplicada | `useCountdown` |
| 20 | boilerplate de WebView | `useWebViewBridge` |
| 21 | carregador de PDF repetido | `usePdfLoader` |

### Revisões anteriores (#5/#6 da API, painel, app #2/#4/#5)

Cobertas pelos itens acima: nomes em inglês, SQL fora da mão (jOOQ + Flyway), Spring para HTTP, lógica fora dos componentes,
enums em vez de string, estilos no fim do arquivo. A WebView continua só onde não há alternativa nativa equivalente
(motor de reconhecimento facial); assinatura e PDF passam a componentes nativos se a troca não mudar o resultado.

## Etapas e conferência

1. **Base**: Maven, Boot 4, Java 25, Security, `GlobalExceptionHandler`, jOOQ gerado, Flyway com todo o DDL e os renomes.
2. **Módulos** (um por vez, com o contrato novo): auth/usuários → pessoas → ponto/batidas → tratamento → cadastros → fechamento →
   relatórios → EPI → documentos → NR-1 → planilhas/IA → bases/admin.
3. **Painel e app** no contrato novo; APK 3.2.0.
4. **Bateria `tools/teste`** traduzida pela tabela antigo → novo (mesmos casos, mesmos resultados esperados) e rodando no CI.
5. **Publicação** só com ok explícito: Java 25 no servidor, migração do banco, APK 3.2.0 em todos os aparelhos antes.
