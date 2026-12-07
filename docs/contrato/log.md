# Contrato: Log de alterações e log do sistema (Configurações)

Formato e regras gerais: [calendars.md](calendars.md). Código: `controllers/LogController`, `services/log/`
(`ChangeLogService` para as consultas e o CSV, `ChangeLogWriter` para a gravação, `ChangeLogRules` com as regras sem
banco), `dao/log/ChangeLogDAO` (jOOQ: `log_api`, `hs_tb_01981`, o registro antes/depois), `dtos/log/LogDTO`,
`components/http/MvcAuditFilter` (chama a gravação em toda rota autenticada).

O log é da base inteira: só usuário **sem restrição de empresa** consulta (como antes). Papel `ROLE_LOG_READ`, que todo
usuário do painel tem; usuário restrito a empresas: 403 `FORBIDDEN` com a mesma mensagem ("O log é da base inteira: só
usuários sem restrição de empresa consultam."). Aparelho: 403 `DEVICE_ROUTE_FORBIDDEN`.

## Rotas

Os caminhos não mudam; mudam os parâmetros, os campos e os erros.

| Método | Rota | Papel |
|---|---|---|
| GET | `/api/log` | `ROLE_LOG_READ` |
| GET | `/api/log/csv` | `ROLE_LOG_READ` |
| GET | `/api/log/system` | `ROLE_LOG_READ` |
| GET | `/api/log/system/csv` | `ROLE_LOG_READ` |

## Parâmetros

### `/api/log` e `/api/log/csv`

| Antes | Agora | Validação |
|---|---|---|
| `de` | `from` | `aaaa-mm-dd` (antes, inválida era ignorada; agora **400** `INVALID_FIELDS`) |
| `ate` | `to` | idem (inclui o dia inteiro) |
| `modulo` | `module` | até 40, igual ao valor gravado (`API_CADASTRO`...) |
| `acao` | `action` | até 40 (`CRIAR`, `ALTERAR`, `EXCLUIR`...) |
| `usuario` | `user` | login exato |
| `pessoa` | `personId` | inteiro positivo |
| `q` | `q` | parte da rota, das mudanças ou dos dados (sem diferenciar maiúsculas), até 200 |
| `pagina` | `page` | inteiro (menor que 1 vale 1); 100 por página. Não numérico: **400** |

### `/api/log/system` e `/api/log/system/csv`

| Antes | Agora | Validação |
|---|---|---|
| `de`, `ate` | `from`, `to` | `aaaa-mm-dd` (400 se inválida) |
| `tipo` | `type` | parte do texto, sem diferenciar maiúsculas |
| `tabela` | `table` | idem |
| `obs` | `observation` | idem |
| `login` | `login` | idem |
| `ip` | `ip` | idem |
| `usuario` | `user` | idem (usuário do Saturno) |
| `id` | `id` | número exato |
| `pagina` | `page` | como acima |

## Campos

### GET `/api/log`

| Antes | Agora |
|---|---|
| `{ ok, total, pagina, items, modulos, usuarios }` | `{ total, page, items, modules, users }` |
| `items[].id` | `id` |
| `items[].quando` | `at` (data e hora local, `aaaa-mm-ddTHH:mm:ss...`, sem fuso) |
| `items[].usuario` | `user` |
| `items[].ip` | `ip` |
| `items[].modulo` | `module` |
| `items[].acao` | `action` |
| `items[].metodo` | `method` |
| `items[].rota` | `route` |
| `items[].tabela` | `table` |
| `items[].registro` | `record` |
| `items[].pessoa` | `personId` |
| `items[].nome` | `personName` |
| `items[].cracha` | `badge` |
| `items[].mudancas` | `changes` (`{ campo: [antes, depois] }`, só na edição de um cadastro comparado campo a campo) |
| `items[].dados` | `data` (o corpo sem segredos, CPF/PIS mascarados, quando não há comparação) |

### GET `/api/log/system`

| Antes | Agora |
|---|---|
| `{ ok, total, pagina, items, tipos }` | `{ total, page, items, types }` |
| `items[].id` | `id` |
| `items[].quando` | `at` |
| `items[].tipo` | `type` (`I`, `U`, `D`, `C`) |
| `items[].tabela` | `table` |
| `items[].obs` | `observation` |
| `items[].login` | `login` |
| `items[].ip` | `ip` |
| `items[].usuario` | `user` |

### CSV

Igual ao de antes: `text/csv; charset=utf-8`, BOM, separador `;`, aspas em todo campo, até 50.000 linhas, arquivo
`log-<base>.csv` / `log-sistema-<base>.csv`, as mesmas colunas e cabeçalhos em português ("quando;usuario;ip;modulo;
acao;colaborador;cracha;rota;o que mudou / dados" e "id;quando;tipo;tabela;observação;login;ip;usuário").

## A gravação (sem rota própria)

Comportamento igual ao do `ApiLog` legado, agora para **toda** rota (antes a gravação das rotas migradas passava pelo
mesmo `ApiLog` por um adaptador):

- toda escrita (POST/PUT/PATCH/DELETE) que deu certo grava quem, de onde, o módulo, a ação, o colaborador e, na edição
  dos cadastros comparados campo a campo (pessoas, empresas, horários, parâmetros, eventos, hora-aula, calendários,
  materiais de EPI), **só o que mudou**; a mesma linha vai para `hs_tb_01981` com o prefixo do módulo;
- fora do log, como antes: sync dos aparelhos, reconhecimento, login/refresh/logout, a conversa da Maya, o próprio log,
  relatórios e a checagem automática do fechamento;
- nunca grava senha, token, foto, assinatura, arquivo nem amostra de rosto; CPF/PIS/RG/CTPS ficam com os 2 últimos dígitos;
- **os valores gravados de módulo e ação continuam os de antes** (`API_CADASTRO`, `API_PLANILHAS`, `ALTERAR`, `IMPORTAR`...),
  de propósito: o log antigo e os filtros da tela seguem valendo, e o banco não muda nesta etapa (o renome para inglês
  está desligado);
- **gravação igual à da produção (auditoria de gravação):** `js_dados` sempre preenchido (`{}` quando há
  `js_mudancas`); valores comparados e mostrados como antes (vazio = `null`, `false`, `0` ou `""`; datas no formato
  "Mon Nov 23 2026 10:00:00 GMT-0300 (...)", horas `HH:mm:ss`, números sem `.0`); a observação do `hs_tb_01981` com o mesmo
  JSON; um resumo do corpo acima de 4.000 caracteres não grava a linha (o corte antigo invalidava o JSON); as rotas novas
  `newPassword`/`disableMfa` gravam `NOVA_SENHA`/`MFA_DESLIGAR`; cada linha da importação de planilha grava com o IP
  `127.0.0.1` (antes era um pedido da API para ela mesma);
- a lista das rotas comparadas campo a campo (`ChangeLogRules.TRACKED`) é conferida pelo `RouteTablesTest` contra as
  rotas registradas.

## O que muda para quem consome

- Painel: `web/src/components/logs/Logs.tsx` já usa o contrato novo (`utils/changeLog/params.ts`).
- `tools/teste`: `casos/05-cadastros.js` (`/api/log?q=...&action=ALTERAR`, `personId`, `user`, `changes`) e
  `casos/09-documentos-log.js` (`/api/log/system?table=...&observation=...&type=D`, `observation`) usam o contrato novo.
