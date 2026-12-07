# Rotas em inglês (PE-15)

Em 16/11/2026 todas as rotas passaram do português para o inglês: as **314 rotas da API**, os **endereços das telas do painel**
(`/#/...`) e as **rotas do app** (Expo Router). Os endereços antigos **deixaram de existir** (sem apelidos e sem redirecionamento):
quem chamar um endereço antigo recebe 404. Nada mais mudou: métodos, nomes e expressões dos parâmetros de caminho (`:pk`, `:id(\d+)`...),
valores aceitos nesses parâmetros (`marcacao|abono`, `molde|exportar`...), campos do JSON, query string, cabeçalhos, cookies, SQL e textos
continuam iguais. Segmentos que já estavam em inglês ou que são siglas (`/api/auth`, `/api/sync`, `/api/app`, `/api/health`, `/api/nr1`,
`/api/fiscal`, `afd`, `aej`, `ca`, `cpf`, `qr`...) ficaram como estavam.

O que acompanha a troca:

- **API:** registro das rotas, listas de rotas do aparelho / do almoxarifado / da credencial do colaborador e caminhos livres (`security/Auth`),
  rótulos e filtros do log (`components/http/ApiLog` — o módulo e a ação gravados no log continuam com os nomes de antes, ex.: `API_LOCAIS`,
  `EXCLUIR`), chamadas internas da Maya (`AiController`) e das planilhas (`SpreadsheetsController`), e o `docs/openapi.yaml` regerado (lá o `operationId` e as `tags` saem do caminho, então mudaram junto).
- **Painel:** chamadas à API, tabela de rotas (`web/src/app/routes.tsx`), menu, links, `navigate()`, mapa de telas da Maya
  (`web/src/utils/ai/screens.ts`, os ids das telas não mudaram) e passo a passo (`web/src/constants/tutorials.ts`).
- **App:** chamadas à API, arquivos de rota em `mobile/app/`, `router.push/replace` e parâmetros das rotas (`aba` → `tab`, `destino` → `destination`,
  `origem` → `origin`, `tipo` → `type`, `dia` → `day`). Versão do app: 3.0.0 (versionCode 1) → 3.1.0 (versionCode 2).
- **App 2.x (`ponto-mobile`):** as chamadas à API também foram trocadas (versão 2.4 / versionCode 15 → 2.5 / 16); um aparelho com o 2.x antigo instalado deixa de falar com a API nova.
- **Testes e ferramentas:** `tools/teste` (inclusive a matriz rota × perfil), `tools/*.js`, scripts de `deploy/` e documentação.

## Dados guardados no aparelho e no navegador

Foi conferido tudo o que o app guarda (SQLite cifrado: tabelas `faces`, `tickets` e `meta`; SecureStore): **nenhum item guarda caminho
da API nem nome de rota.** A fila de batidas (`tickets`) guarda só os dados da batida; a fila do almoxarifado (`meta` `epi:fila`) guarda
o tipo da operação (`mov`, `concluir`, `inv`), o corpo e os ids, e o caminho é montado na hora do envio; as fotos do cadastro de faces
pendentes (`rh:pend:<pk>`) guardam o corpo do pedido; as cópias locais (espelho, EPIs, termos, mensagens, documentos pendentes) são guardadas
por chaves próprias, sem caminho. O QR do aparelho leva só o endereço do servidor e o token. Por isso o que ficou na fila no app antigo é enviado
pelo app novo para as rotas novas, sem tradução e sem perda. Na 3.2.0 (ml-7) as tabelas, colunas e chaves locais passaram para o inglês
(`punches`, `ppe:queue`, `projecterp.databaseKey`...) com migração que copia antes de apagar; ver `docs/APP_ML7.md`.

No painel, nada guardado leva rota da API ou endereço de tela (`localStorage`: preferências; `sessionStorage`: conversa da Maya). Única
ressalva: um cartão "Confirmar" da Maya que estava aberto na aba antes da atualização guarda a rota antiga e, se for confirmado depois da
atualização, responde 404 — basta pedir de novo à Maya (nada tinha sido gravado).

## Prefixos principais

| Antes | Agora |
|---|---|
| `/api/usuarios` | `/api/users` |
| `/api/justificativas` | `/api/justifications` |
| `/api/justificativas-cad` | `/api/justifications` |
| `/api/pessoas` | `/api/persons` |
| `/api/ponto` | `/api/clocking` |
| `/api/fechamento` | `/api/closure` |
| `/api/app/comprovante` | `/api/app/receipt` |
| `/api/app/almox` | `/api/app/warehouse` |
| `/api/dispositivos` | `/api/devices` |
| `/api/admin/bases` | `/api/admin/tenants` |
| `/api/admin/importacao` | `/api/admin/import` |
| `/api/cad` | `/api/registrations` |
| `/api/trat` | `/api/timesheet` |
| `/api/rel` | `/api/reports` |
| `/api/rot` | `/api/routines` |
| `/api/documentos` | `/api/documents` |
| `/api/app/documentos` | `/api/app/documents` |
| `/api/app/apuracao` | `/api/app/time-calculation` |
| `/api/app/solicitacoes` | `/api/app/solicitations` |
| `/api/solicitacoes` | `/api/solicitations` |
| `/api/app/credencial` | `/api/app/credential` |
| `/api/app/pessoas` | `/api/app/persons` |
| `/api/app/mensagens` | `/api/app/messages` |
| `/api/locais` | `/api/locations` |
| `/api/fech` | `/api/closure` |
| `/api/rotinas` | `/api/routines` |
| `/api/epi` | `/api/ppe` |
| `/api/app/epi` | `/api/app/ppe` |
| `/api/ia` | `/api/ai` |
| `/api/dash` | `/api/dashboard` |
| `/api/planilhas` | `/api/spreadsheets` |

## API — tabela completa (314 rotas)

| Método | Antes | Agora |
|---|---|---|
| GET | `/api/auth/mfa` | `/api/auth/mfa` |
| POST | `/api/auth/mfa/iniciar` | `/api/auth/mfa/start` |
| POST | `/api/auth/mfa/ativar` | `/api/auth/mfa/activate` |
| POST | `/api/auth/mfa/desligar` | `/api/auth/mfa/disable` |
| POST | `/api/usuarios/:id(\d+)/mfa-desligar` | `/api/users/:id(\d+)/mfa-disable` |
| POST | `/api/auth/login` | `/api/auth/login` |
| POST | `/api/auth/refresh` | `/api/auth/refresh` |
| POST | `/api/auth/logout` | `/api/auth/logout` |
| GET | `/api/auth/me` | `/api/auth/me` |
| POST | `/api/auth/base` | `/api/auth/tenant` |
| GET | `/api/health` | `/api/health` |
| GET | `/api/version` | `/api/version` |
| GET | `/api/lookups` | `/api/lookups` |
| POST | `/api/lookups/:tipo` | `/api/lookups/:tipo` |
| GET | `/api/justificativas` | `/api/justifications` |
| GET | `/api/justificativas-cad/:tipo(marcacao\|abono)` | `/api/justifications/:tipo(marcacao\|abono)` |
| POST | `/api/justificativas-cad/:tipo(marcacao\|abono)` | `/api/justifications/:tipo(marcacao\|abono)` |
| PUT | `/api/justificativas-cad/:tipo(marcacao\|abono)/:id(\d+)` | `/api/justifications/:tipo(marcacao\|abono)/:id(\d+)` |
| DELETE | `/api/justificativas-cad/:tipo(marcacao\|abono)/:id(\d+)` | `/api/justifications/:tipo(marcacao\|abono)/:id(\d+)` |
| GET | `/api/pessoas` | `/api/persons` |
| GET | `/api/pessoas/:pk(\d+)` | `/api/persons/:pk(\d+)` |
| GET | `/api/pessoas/sugestoes` | `/api/persons/suggestions` |
| GET | `/api/pessoas/cpf-vinculos` | `/api/persons/cpf-links` |
| POST | `/api/pessoas` | `/api/persons` |
| PUT | `/api/pessoas/:pk(\d+)` | `/api/persons/:pk(\d+)` |
| GET | `/api/pessoas/:pk/image` | `/api/persons/:pk/image` |
| POST | `/api/pessoas/:pk/face` | `/api/persons/:pk/face` |
| POST | `/api/app/faces/autorizacao` | `/api/app/faces/authorization` |
| POST | `/api/sync/faces/cadastro` | `/api/sync/faces/registration` |
| GET | `/api/sync/admins` | `/api/sync/admins` |
| POST | `/api/app/cpf` | `/api/app/cpf` |
| DELETE | `/api/pessoas/:pk/face` | `/api/persons/:pk/face` |
| GET | `/api/pessoas/buscar` | `/api/persons/search` |
| POST | `/api/ponto/reconhecer` | `/api/clocking/recognize` |
| POST | `/api/ponto/registrar` | `/api/clocking/register` |
| GET | `/api/ponto/dias` | `/api/clocking/days` |
| GET | `/api/ponto/dia` | `/api/clocking/day` |
| GET | `/api/ponto/periodo` | `/api/clocking/period` |
| GET | `/api/fechamento/colaboradores` | `/api/closure/employees` |
| GET | `/api/sync/faces` | `/api/sync/faces` |
| POST | `/api/sync/faces` | `/api/sync/faces` |
| POST | `/api/sync/faces/amostra` | `/api/sync/faces/sample` |
| POST | `/api/sync/pontos` | `/api/sync/punches` |
| GET | `/api/app/comprovante` | `/api/app/receipt` |
| POST | `/api/app/almox/credencial` | `/api/app/warehouse/credential` |
| GET | `/api/usuarios` | `/api/users` |
| POST | `/api/usuarios` | `/api/users` |
| PUT | `/api/usuarios/:id(\d+)` | `/api/users/:id(\d+)` |
| POST | `/api/auth/senha` | `/api/auth/password` |
| POST | `/api/usuarios/:id(\d+)/nova-senha` | `/api/users/:id(\d+)/new-password` |
| DELETE | `/api/usuarios/:id(\d+)` | `/api/users/:id(\d+)` |
| POST | `/api/usuarios/:id(\d+)/reativar` | `/api/users/:id(\d+)/reactivate` |
| GET | `/api/dispositivos` | `/api/devices` |
| POST | `/api/dispositivos` | `/api/devices` |
| DELETE | `/api/dispositivos/:id(\d+)` | `/api/devices/:id(\d+)` |
| POST | `/api/dispositivos/:id(\d+)/reativar` | `/api/devices/:id(\d+)/reactivate` |
| POST | `/api/dispositivos/:id(\d+)/qr` | `/api/devices/:id(\d+)/qr` |
| GET | `/api/admin/bases` | `/api/admin/tenants` |
| GET | `/api/admin/bases/contagem` | `/api/admin/tenants/count` |
| GET | `/api/admin/bases/cancelamentos` | `/api/admin/tenants/cancellations` |
| POST | `/api/admin/bases/:id/cancelar` | `/api/admin/tenants/:id/cancel` |
| POST | `/api/admin/bases/:id/ativar` | `/api/admin/tenants/:id/activate` |
| GET | `/api/admin/bases/ativacoes` | `/api/admin/tenants/activations` |
| GET | `/api/admin/bases/ativacoes/:pk(\d+)/anexo` | `/api/admin/tenants/activations/:pk(\d+)/attachment` |
| GET | `/api/admin/bases/job/:id` | `/api/admin/tenants/job/:id` |
| GET | `/api/admin/bases/:id/empresas` | `/api/admin/tenants/:id/companies` |
| POST | `/api/admin/bases` | `/api/admin/tenants` |
| GET | `/api/admin/importacao/origens` | `/api/admin/import/sources` |
| GET | `/api/admin/importacao/:base/padroes` | `/api/admin/import/:base/defaults` |
| POST | `/api/admin/importacao/cadastro` | `/api/admin/import/registration` |
| GET | `/api/cad/eventos` | `/api/registrations/events` |
| GET | `/api/cad/cidades` | `/api/registrations/cities` |
| GET | `/api/cad/quem-usa/:tipo(empresa\|horario\|escala\|parametro)/:id(\d+)` | `/api/registrations/used-by/:tipo(empresa\|horario\|escala\|parametro)/:id(\d+)` |
| GET | `/api/cad/empresas` | `/api/registrations/companies` |
| GET | `/api/cad/empresas/:id(\d+)` | `/api/registrations/companies/:id(\d+)` |
| GET | `/api/cad/empresas/:id(\d+)/logo` | `/api/registrations/companies/:id(\d+)/logo` |
| POST | `/api/cad/empresas` | `/api/registrations/companies` |
| PUT | `/api/cad/empresas/:id(\d+)` | `/api/registrations/companies/:id(\d+)` |
| DELETE | `/api/cad/empresas/:id(\d+)` | `/api/registrations/companies/:id(\d+)` |
| GET | `/api/cad/horarios` | `/api/registrations/schedules` |
| GET | `/api/cad/horarios/:id(\d+)` | `/api/registrations/schedules/:id(\d+)` |
| POST | `/api/cad/horarios` | `/api/registrations/schedules` |
| PUT | `/api/cad/horarios/:id(\d+)` | `/api/registrations/schedules/:id(\d+)` |
| DELETE | `/api/cad/horarios/:id(\d+)` | `/api/registrations/schedules/:id(\d+)` |
| GET | `/api/cad/tabelas-he` | `/api/registrations/overtime-tables` |
| GET | `/api/cad/tabelas-he/:id(\d+)` | `/api/registrations/overtime-tables/:id(\d+)` |
| GET | `/api/cad/parametros` | `/api/registrations/parameters` |
| GET | `/api/cad/parametros/:id(\d+)` | `/api/registrations/parameters/:id(\d+)` |
| POST | `/api/cad/parametros` | `/api/registrations/parameters` |
| PUT | `/api/cad/parametros/:id(\d+)` | `/api/registrations/parameters/:id(\d+)` |
| GET | `/api/cad/parametros/:id(\d+)/simples` | `/api/registrations/parameters/:id(\d+)/simple` |
| PUT | `/api/cad/parametros/:id(\d+)/simples` | `/api/registrations/parameters/:id(\d+)/simple` |
| POST | `/api/cad/parametros/simples` | `/api/registrations/parameters/simple` |
| DELETE | `/api/cad/parametros/:id(\d+)` | `/api/registrations/parameters/:id(\d+)` |
| GET | `/api/trat/colaboradores` | `/api/timesheet/employees` |
| GET | `/api/trat/grade` | `/api/timesheet/grid` |
| POST | `/api/trat/marcacoes` | `/api/timesheet/punches` |
| POST | `/api/trat/marcacoes/lote` | `/api/timesheet/punches/batch` |
| POST | `/api/trat/marcacoes/:id(\d+)/:acao(desconsiderar\|restaurar\|excluir)` | `/api/timesheet/punches/:id(\d+)/:acao(desconsiderar\|restaurar\|excluir)` |
| POST | `/api/trat/dias/:campo(atividade\|horario\|parametro)` | `/api/timesheet/days/:campo(atividade\|horario\|parametro)` |
| POST | `/api/trat/abono` | `/api/timesheet/allowance` |
| POST | `/api/trat/lancamento` | `/api/timesheet/posting` |
| GET | `/api/trat/sobreaviso` | `/api/timesheet/on-call` |
| POST | `/api/trat/sobreaviso` | `/api/timesheet/on-call` |
| POST | `/api/trat/sobreaviso/excluir` | `/api/timesheet/on-call/delete` |
| POST | `/api/trat/calcular` | `/api/timesheet/calculate` |
| POST | `/api/trat/restaurar` | `/api/timesheet/restore` |
| GET | `/api/trat/sugestoes` | `/api/timesheet/suggestions` |
| POST | `/api/trat/sugestoes/aprovar` | `/api/timesheet/suggestions/approve` |
| GET | `/api/trat/opcoes` | `/api/timesheet/options` |
| GET | `/api/rel/filtros` | `/api/reports/filters` |
| POST | `/api/rel/espelho` | `/api/reports/time-card` |
| POST | `/api/rel/fechamento` | `/api/reports/closure` |
| POST | `/api/rel/ocorrencias` | `/api/reports/occurrences` |
| POST | `/api/rel/totalizador` | `/api/reports/totals` |
| POST | `/api/rel/banco-horas` | `/api/reports/hour-bank` |
| POST | `/api/rot/folha` | `/api/routines/payroll` |
| POST | `/api/documentos/converter` | `/api/documents/convert` |
| POST | `/api/documentos` | `/api/documents` |
| GET | `/api/documentos/pessoas` | `/api/documents/persons` |
| GET | `/api/documentos` | `/api/documents` |
| GET | `/api/documentos/painel` | `/api/documents/panel` |
| GET | `/api/documentos/:id(\d+)` | `/api/documents/:id(\d+)` |
| DELETE | `/api/documentos/:id(\d+)` | `/api/documents/:id(\d+)` |
| POST | `/api/documentos/:id(\d+)/excluir` | `/api/documents/:id(\d+)/delete` |
| GET | `/api/documentos/:id(\d+)/original` | `/api/documents/:id(\d+)/original` |
| GET | `/api/documentos/assinaturas/:aid(\d+)/:item(foto\|assinatura\|arquivo)` | `/api/documents/signatures/:aid(\d+)/:item(foto\|assinatura\|arquivo)` |
| GET | `/api/documentos/filtros` | `/api/documents/filters` |
| GET | `/api/documentos/busca` | `/api/documents/search` |
| POST | `/api/documentos/lote` | `/api/documents/batch` |
| GET | `/api/app/documentos` | `/api/app/documents` |
| GET | `/api/app/documentos/:aid(\d+)` | `/api/app/documents/:aid(\d+)` |
| POST | `/api/app/documentos/:aid(\d+)/assinar` | `/api/app/documents/:aid(\d+)/sign` |
| GET | `/api/app/apuracao` | `/api/app/time-calculation` |
| GET | `/api/app/apuracao/pdf` | `/api/app/time-calculation/pdf` |
| GET | `/api/pessoas/:pk(\d+)/jornada` | `/api/persons/:pk(\d+)/workday` |
| POST | `/api/pessoas/:pk(\d+)/jornada` | `/api/persons/:pk(\d+)/workday` |
| PUT | `/api/pessoas/:pk(\d+)/jornada/:id(\d+)` | `/api/persons/:pk(\d+)/workday/:id(\d+)` |
| PUT | `/api/pessoas/:pk(\d+)/jornada` | `/api/persons/:pk(\d+)/workday` |
| DELETE | `/api/pessoas/:pk(\d+)/jornada/:id(\d+)` | `/api/persons/:pk(\d+)/workday/:id(\d+)` |
| GET | `/api/pessoas/:pk(\d+)/situacoes` | `/api/persons/:pk(\d+)/situations` |
| POST | `/api/pessoas/:pk(\d+)/situacoes` | `/api/persons/:pk(\d+)/situations` |
| PUT | `/api/pessoas/:pk(\d+)/situacoes/:id(\d+)` | `/api/persons/:pk(\d+)/situations/:id(\d+)` |
| DELETE | `/api/pessoas/:pk(\d+)/situacoes/:id(\d+)` | `/api/persons/:pk(\d+)/situations/:id(\d+)` |
| GET | `/api/cad/tolerancias/:tipo(atrasos\|hextra)` | `/api/registrations/tolerances/:tipo(atrasos\|hextra)` |
| POST | `/api/cad/tolerancias/:tipo(atrasos\|hextra)` | `/api/registrations/tolerances/:tipo(atrasos\|hextra)` |
| GET | `/api/cad/escalas` | `/api/registrations/rosters` |
| GET | `/api/cad/escalas/:id(\d+)` | `/api/registrations/rosters/:id(\d+)` |
| POST | `/api/cad/escalas` | `/api/registrations/rosters` |
| PUT | `/api/cad/escalas/:id(\d+)` | `/api/registrations/rosters/:id(\d+)` |
| DELETE | `/api/cad/escalas/:id(\d+)` | `/api/registrations/rosters/:id(\d+)` |
| GET | `/api/cad/horas-aula` | `/api/registrations/class-hours` |
| POST | `/api/cad/horas-aula` | `/api/registrations/class-hours` |
| PUT | `/api/cad/horas-aula/:id(\d+)` | `/api/registrations/class-hours/:id(\d+)` |
| DELETE | `/api/cad/horas-aula/:id(\d+)` | `/api/registrations/class-hours/:id(\d+)` |
| GET | `/api/cad/horas-aula/:id(\d+)/professores` | `/api/registrations/class-hours/:id(\d+)/teachers` |
| GET | `/api/cad/horas-aula/pessoas` | `/api/registrations/class-hours/persons` |
| GET | `/api/pessoas/:pk(\d+)/aulas` | `/api/persons/:pk(\d+)/classes` |
| POST | `/api/pessoas/:pk(\d+)/aulas` | `/api/persons/:pk(\d+)/classes` |
| DELETE | `/api/pessoas/:pk(\d+)/aulas` | `/api/persons/:pk(\d+)/classes` |
| POST | `/api/app/solicitacoes` | `/api/app/solicitations` |
| GET | `/api/app/solicitacoes` | `/api/app/solicitations` |
| POST | `/api/app/solicitacoes/:id(\d+)/cancelar` | `/api/app/solicitations/:id(\d+)/cancel` |
| GET | `/api/solicitacoes` | `/api/solicitations` |
| GET | `/api/solicitacoes/:id(\d+)/foto` | `/api/solicitations/:id(\d+)/photo` |
| POST | `/api/solicitacoes/:id(\d+)/recusar` | `/api/solicitations/:id(\d+)/reject` |
| POST | `/api/solicitacoes/:id(\d+)/aprovar` | `/api/solicitations/:id(\d+)/approve` |
| POST | `/api/app/credencial` | `/api/app/credential` |
| GET | `/api/pessoas/:pk(\d+)/gestor-pessoas` | `/api/persons/:pk(\d+)/people-manager` |
| POST | `/api/pessoas/:pk(\d+)/gestor-pessoas` | `/api/persons/:pk(\d+)/people-manager` |
| POST | `/api/app/pessoas/gestor` | `/api/app/persons/manager` |
| POST | `/api/app/pessoas/lista` | `/api/app/persons/list` |
| POST | `/api/app/pessoas/foto` | `/api/app/persons/photo` |
| POST | `/api/sync/faces/remover` | `/api/sync/faces/remove` |
| GET | `/api/rot/manut/opcoes` | `/api/routines/maintenance/options` |
| GET | `/api/rot/manut/pessoas` | `/api/routines/maintenance/persons` |
| POST | `/api/rot/manut/aplicar` | `/api/routines/maintenance/apply` |
| GET | `/api/rot/manut/historico` | `/api/routines/maintenance/history` |
| GET | `/api/rot/manut/historico/:seq(\d+)` | `/api/routines/maintenance/history/:seq(\d+)` |
| POST | `/api/rot/manut/desfazer/:seq(\d+)` | `/api/routines/maintenance/undo/:seq(\d+)` |
| GET | `/api/rot/manut/lotes` | `/api/routines/maintenance/batches` |
| POST | `/api/rot/manut/lotes` | `/api/routines/maintenance/batches` |
| DELETE | `/api/rot/manut/lotes/:id(\d+)` | `/api/routines/maintenance/batches/:id(\d+)` |
| GET | `/api/pessoas/:pk(\d+)/mensagens` | `/api/persons/:pk(\d+)/messages` |
| POST | `/api/pessoas/:pk(\d+)/mensagens` | `/api/persons/:pk(\d+)/messages` |
| DELETE | `/api/pessoas/mensagens/:id(\d+)` | `/api/persons/messages/:id(\d+)` |
| GET | `/api/app/mensagens` | `/api/app/messages` |
| POST | `/api/app/mensagens/:id(\d+)/lida` | `/api/app/messages/:id(\d+)/read` |
| GET | `/api/pessoas/:pk(\d+)/cerca` | `/api/persons/:pk(\d+)/geofence` |
| POST | `/api/pessoas/:pk(\d+)/cerca` | `/api/persons/:pk(\d+)/geofence` |
| DELETE | `/api/pessoas/:pk(\d+)/cerca` | `/api/persons/:pk(\d+)/geofence` |
| GET | `/api/locais/filtros` | `/api/locations/filters` |
| GET | `/api/locais/colaboradores` | `/api/locations/employees` |
| GET | `/api/locais/pessoa/:pk(\d+)` | `/api/locations/person/:pk(\d+)` |
| GET | `/api/locais/inconsistencias.csv` | `/api/locations/inconsistencies.csv` |
| GET | `/api/cad/eventos-cadastro` | `/api/registrations/event-registrations` |
| GET | `/api/cad/eventos-cadastro/:id(\d+)` | `/api/registrations/event-registrations/:id(\d+)` |
| GET | `/api/cad/resumos` | `/api/registrations/summaries` |
| POST | `/api/cad/resumos` | `/api/registrations/summaries` |
| POST | `/api/cad/eventos-cadastro` | `/api/registrations/event-registrations` |
| PUT | `/api/cad/eventos-cadastro/:id(\d+)` | `/api/registrations/event-registrations/:id(\d+)` |
| DELETE | `/api/cad/eventos-cadastro/:id(\d+)` | `/api/registrations/event-registrations/:id(\d+)` |
| GET | `/api/fech/empresas` | `/api/closure/companies` |
| GET | `/api/fech/job/:id` | `/api/closure/job/:id` |
| POST | `/api/fech/fechar` | `/api/closure/close` |
| POST | `/api/fech/periodo` | `/api/closure/period` |
| POST | `/api/fech/reabrir` | `/api/closure/reopen` |
| POST | `/api/fech/voltar` | `/api/closure/revert` |
| POST | `/api/fech/auto` | `/api/closure/auto` |
| POST | `/api/fech/abrir` | `/api/closure/open` |
| GET | `/api/fech/historico` | `/api/closure/history` |
| GET | `/api/fech/bh` | `/api/closure/hour-bank` |
| POST | `/api/fech/quitar` | `/api/closure/settle` |
| POST | `/api/fech/desfazer-quitacao` | `/api/closure/undo-settlement` |
| GET | `/api/rotinas/job/:id` | `/api/routines/job/:id` |
| GET | `/api/rotinas/pessoas` | `/api/routines/persons` |
| POST | `/api/rotinas/recalcular` | `/api/routines/recalculate` |
| POST | `/api/rotinas/afd/importar` | `/api/routines/afd/import` |
| POST | `/api/rotinas/limpeza` | `/api/routines/cleanup` |
| GET | `/api/rotinas/diario` | `/api/routines/daily` |
| GET | `/api/rotinas/progabono` | `/api/routines/allowance-schedules` |
| GET | `/api/rotinas/progabono/:id(\d+)` | `/api/routines/allowance-schedules/:id(\d+)` |
| POST | `/api/rotinas/progabono` | `/api/routines/allowance-schedules` |
| DELETE | `/api/rotinas/progabono/:id(\d+)` | `/api/routines/allowance-schedules/:id(\d+)` |
| GET | `/api/epi/ca/:ca` | `/api/ppe/ca/:ca` |
| GET | `/api/epi/caepi/status` | `/api/ppe/ca-registry/status` |
| GET | `/api/epi/materiais` | `/api/ppe/materials` |
| GET | `/api/epi/materiais/:id(\d+)` | `/api/ppe/materials/:id(\d+)` |
| GET | `/api/epi/materiais/:id(\d+)/foto` | `/api/ppe/materials/:id(\d+)/photo` |
| POST | `/api/epi/materiais` | `/api/ppe/materials` |
| PUT | `/api/epi/materiais/:id(\d+)` | `/api/ppe/materials/:id(\d+)` |
| POST | `/api/epi/materiais/:id(\d+)/foto` | `/api/ppe/materials/:id(\d+)/photo` |
| GET | `/api/epi/cargos` | `/api/ppe/job-titles` |
| GET | `/api/epi/perfis` | `/api/ppe/profiles` |
| POST | `/api/epi/perfis` | `/api/ppe/profiles` |
| GET | `/api/epi/apoio` | `/api/ppe/support` |
| POST | `/api/epi/almox` | `/api/ppe/warehouse` |
| POST | `/api/epi/param` | `/api/ppe/params` |
| GET | `/api/epi/estoque` | `/api/ppe/stock` |
| POST | `/api/epi/estoque/entrada` | `/api/ppe/stock/entry` |
| GET | `/api/epi/colaboradores` | `/api/ppe/employees` |
| GET | `/api/epi/colaboradores/:pk(\d+)` | `/api/ppe/employees/:pk(\d+)` |
| POST | `/api/epi/mov` | `/api/ppe/movements` |
| GET | `/api/epi/mov` | `/api/ppe/movements` |
| GET | `/api/epi/mov/:id(\d+)` | `/api/ppe/movements/:id(\d+)` |
| POST | `/api/epi/mov/:id(\d+)/cancelar` | `/api/ppe/movements/:id(\d+)/cancel` |
| POST | `/api/epi/mov/:id(\d+)/concluir` | `/api/ppe/movements/:id(\d+)/complete` |
| GET | `/api/epi/mov/:id(\d+)/termo` | `/api/ppe/movements/:id(\d+)/term` |
| POST | `/api/epi/mov/termos` | `/api/ppe/movements/terms` |
| GET | `/api/epi/inventario` | `/api/ppe/inventory` |
| POST | `/api/epi/inventario` | `/api/ppe/inventory` |
| GET | `/api/epi/inventario/:id(\d+)/termo` | `/api/ppe/inventory/:id(\d+)/term` |
| GET | `/api/app/epi` | `/api/app/ppe` |
| GET | `/api/app/epi/termo/:id(\d+)` | `/api/app/ppe/term/:id(\d+)` |
| GET | `/api/app/epi/foto/:id(\d+)` | `/api/app/ppe/photo/:id(\d+)` |
| POST | `/api/app/epi/requisicao` | `/api/app/ppe/request` |
| GET | `/api/epi/gestores/:pk(\d+)` | `/api/ppe/managers/:pk(\d+)` |
| POST | `/api/epi/gestores/:pk(\d+)` | `/api/ppe/managers/:pk(\d+)` |
| GET | `/api/epi/gestores` | `/api/ppe/managers` |
| GET | `/api/app/epi/g/pend` | `/api/app/ppe/manager/pending` |
| GET | `/api/app/epi/g/colaboradores` | `/api/app/ppe/manager/employees` |
| GET | `/api/app/epi/g/colaboradores/:pk(\d+)` | `/api/app/ppe/manager/employees/:pk(\d+)` |
| GET | `/api/app/epi/g/materiais` | `/api/app/ppe/manager/materials` |
| POST | `/api/app/epi/g/mov` | `/api/app/ppe/manager/movements` |
| GET | `/api/app/epi/g/apoio` | `/api/app/ppe/manager/support` |
| POST | `/api/app/epi/g/mov/:id(\d+)/cancelar` | `/api/app/ppe/manager/movements/:id(\d+)/cancel` |
| GET | `/api/app/epi/g/inventario` | `/api/app/ppe/manager/inventory` |
| GET | `/api/app/epi/g/painel` | `/api/app/ppe/manager/panel` |
| GET | `/api/app/epi/g/offline` | `/api/app/ppe/manager/offline` |
| GET | `/api/epi/offline` | `/api/ppe/offline` |
| GET | `/api/app/epi/g/movs` | `/api/app/ppe/manager/movements` |
| GET | `/api/app/epi/g/mov/:id(\d+)` | `/api/app/ppe/manager/movements/:id(\d+)` |
| GET | `/api/app/epi/g/mov/:id(\d+)/termo` | `/api/app/ppe/manager/movements/:id(\d+)/term` |
| GET | `/api/app/epi/g/inventario/:id(\d+)/termo` | `/api/app/ppe/manager/inventory/:id(\d+)/term` |
| GET | `/api/app/epi/g/ca/:ca` | `/api/app/ppe/manager/ca/:ca` |
| POST | `/api/app/epi/g/materiais` | `/api/app/ppe/manager/materials` |
| PUT | `/api/app/epi/g/materiais/:id(\d+)` | `/api/app/ppe/manager/materials/:id(\d+)` |
| POST | `/api/app/epi/g/materiais/:id(\d+)/foto` | `/api/app/ppe/manager/materials/:id(\d+)/photo` |
| POST | `/api/app/epi/g/inventario` | `/api/app/ppe/manager/inventory` |
| POST | `/api/app/epi/g/mov/:id(\d+)/concluir` | `/api/app/ppe/manager/movements/:id(\d+)/complete` |
| GET | `/api/epi/relatorio/:tipo(painel\|estoque\|movimentos)` | `/api/ppe/report/:tipo(painel\|estoque\|movimentos)` |
| GET | `/api/epi/painel` | `/api/ppe/panel` |
| GET | `/api/ia/status` | `/api/ai/status` |
| GET | `/api/ia/auditoria` | `/api/ai/audit` |
| POST | `/api/ia/chat` | `/api/ai/chat` |
| GET | `/api/nr1/empresas` | `/api/nr1/companies` |
| PUT | `/api/nr1/empresas/:id(\d+)` | `/api/nr1/companies/:id(\d+)` |
| POST | `/api/nr1/leitura` | `/api/nr1/reading` |
| GET | `/api/nr1/dados` | `/api/nr1/data` |
| GET | `/api/nr1/pessoa` | `/api/nr1/person` |
| GET | `/api/nr1/termo` | `/api/nr1/term` |
| GET | `/api/nr1/chaves` | `/api/nr1/keys` |
| PUT | `/api/nr1/chaves/:base/:empresa` | `/api/nr1/keys/:base/:empresa` |
| GET | `/api/fiscal/reps` | `/api/fiscal/reps` |
| GET | `/api/fiscal/certificado` | `/api/fiscal/certificate` |
| GET | `/api/fiscal/config` | `/api/fiscal/config` |
| POST | `/api/fiscal/config` | `/api/fiscal/config` |
| POST | `/api/fiscal/aej` | `/api/fiscal/aej` |
| POST | `/api/fiscal/afd` | `/api/fiscal/afd` |
| GET | `/api/dash/dados` | `/api/dashboard/data` |
| POST | `/api/trat/coletivo/pendencias` | `/api/timesheet/collective/pending` |
| GET | `/api/cad/calendarios` | `/api/registrations/calendars` |
| GET | `/api/cad/calendarios/cidades` | `/api/registrations/calendars/cities` |
| GET | `/api/cad/calendarios/sugestoes` | `/api/registrations/calendars/suggestions` |
| GET | `/api/cad/calendarios/:id(\d+)` | `/api/registrations/calendars/:id(\d+)` |
| POST | `/api/cad/calendarios` | `/api/registrations/calendars` |
| PUT | `/api/cad/calendarios/:id(\d+)` | `/api/registrations/calendars/:id(\d+)` |
| GET | `/api/log/sistema` | `/api/log/system` |
| GET | `/api/log/sistema/csv` | `/api/log/system/csv` |
| GET | `/api/log` | `/api/log` |
| GET | `/api/log/csv` | `/api/log/csv` |
| GET | `/api/planilhas` | `/api/spreadsheets` |
| GET | `/api/planilhas/:chave/:tipo(molde\|exportar)` | `/api/spreadsheets/:chave/:tipo(molde\|exportar)` |
| POST | `/api/planilhas/:chave/importar` | `/api/spreadsheets/:chave/import` |

## Painel — endereços das telas (`/#/...`)

| Antes | Agora |
|---|---|
| `/#/tratamento/coletivo` | `/#/timesheet/collective` |
| `/#/tratamento` | `/#/timesheet` |
| `/#/solicitacoes` | `/#/solicitations` |
| `/#/rotinas/diario` | `/#/routines/daily` |
| `/#/rotinas/programacao-abonos` | `/#/routines/allowance-schedules` |
| `/#/rotinas/recalculo` | `/#/routines/recalculation` |
| `/#/rotinas/importar-afd` | `/#/routines/import-afd` |
| `/#/rotinas/limpeza` | `/#/routines/cleanup` |
| `/#/rotinas/folha` | `/#/routines/payroll` |
| `/#/rotinas/manutencao` | `/#/routines/maintenance` |
| `/#/rotinas/gerar-faces` | `/#/routines/generate-faces` |
| `/#/paineis/gerencial` | `/#/dashboards/management` |
| `/#/paineis/absenteismo` | `/#/dashboards/absenteeism` |
| `/#/paineis/nr1` | `/#/dashboards/nr1` |
| `/#/nr1/chaves` | `/#/nr1/keys` |
| `/#/log/alteracoes` | `/#/log/changes` |
| `/#/log/sistema` | `/#/log/system` |
| `/#/bases` | `/#/tenants` |
| `/#/planilhas` | `/#/spreadsheets` |
| `/#/relatorios/locais` | `/#/reports/locations` |
| `/#/relatorios/espelho` | `/#/reports/time-card` |
| `/#/relatorios/fechamento` | `/#/reports/closure` |
| `/#/relatorios/ocorrencias` | `/#/reports/occurrences` |
| `/#/relatorios/banco-horas` | `/#/reports/hour-bank` |
| `/#/relatorios/totalizador` | `/#/reports/totals` |
| `/#/relatorios` | `/#/reports` |
| `/#/ponto` | `/#/clock-in` |
| `/#/fechamento` | `/#/closure` |
| `/#/documentos/lista` | `/#/documents/list` |
| `/#/documentos/busca` | `/#/documents/search` |
| `/#/documentos/publicar` | `/#/documents/publish` |
| `/#/documentos` | `/#/documents` |
| `/#/epi/painel` | `/#/ppe/dashboard` |
| `/#/epi/entregar` | `/#/ppe/deliver` |
| `/#/epi/materiais` | `/#/ppe/materials` |
| `/#/epi/perfis` | `/#/ppe/profiles` |
| `/#/epi/estoque` | `/#/ppe/stock` |
| `/#/epi/movimentos` | `/#/ppe/movements` |
| `/#/epi/config` | `/#/ppe/config` |
| `/#/epi` | `/#/ppe` |
| `/#/pessoas/novo` | `/#/persons/new` |
| `/#/pessoas` | `/#/persons` |
| `/#/cadastros/empresas` | `/#/registrations/companies` |
| `/#/cadastros/horarios` | `/#/registrations/schedules` |
| `/#/cadastros/escalas` | `/#/registrations/rosters` |
| `/#/cadastros/horas-aula` | `/#/registrations/class-hours` |
| `/#/cadastros/eventos` | `/#/registrations/events` |
| `/#/cadastros/calendarios` | `/#/registrations/calendars` |
| `/#/cadastros/parametros` | `/#/registrations/parameters` |
| `/#/cadastros/justificativas` | `/#/registrations/justifications` |
| `/#/usuarios` | `/#/users` |
| `/#/dispositivos` | `/#/devices` |
| `/#/conta` | `/#/account` |
| `/#/relatorios/:tipo` | `/#/reports/:tipo` (o valor também mudou: os 5 relatórios acima) |
| `/#/documentos/:id` | `/#/documents/:id` |
| `/#/pessoas/:pk` | `/#/persons/:pk` |
| `/#/fiscal/afd`, `/#/fiscal/aej`, `/#/` | iguais |

## App — rotas (Expo Router, `mobile/app/`)

| Antes | Agora | Tela |
|---|---|---|
| `/ponto` | `/clockIn` | Marcação de ponto (reconhecimento facial) |
| `/espelho` | `/timesheet` | Meu espelho |
| `/comprovantes` | `/receipts` | Comprovantes |
| `/documentos` | `/documents` | Documentos para assinar |
| `/pedidos` | `/requests` | Pedidos ao RH |
| `/parear` | `/pair` | Conectar o aparelho (QR) |
| `/epi` | `/ppe` | Meus EPIs |
| `/epimenu` | `/ppeMenu` | Menu de materiais e EPIs |
| `/almox` | `/warehouse` | Almoxarifado |
| `/rosto-rh` | `/hrFaces` | Cadastro de faces (RH) |
| `/menu` | `/menu` | Menu (não mudou) |
| `/` | `/` | Abertura (index, não mudou) |

Parâmetros das rotas do app: `aba` → `tab` (almoxarifado), `destino` → `destination` e `origem` → `origin` (Meus EPIs; o valor
`epimenu` virou `ppeMenu`), `tipo` → `type` e `dia` → `day` (pedidos ao RH), `msg` → `reason` (tela de conectar; o valor
`desconectado` virou `disconnected`). Arquivos de rota em camelCase (`clockIn.tsx`, `hrFaces.tsx`, `ppeMenu.tsx`), como no hub-app.
