# Contrato: Pessoas, listas de apoio, justificativas e app (ml-7, etapa 2)

Segue as regras gerais de [calendars.md](calendars.md) (sucesso = DTO direto, erro = `{ status, message, code, errors|details }`,
validação 400 `INVALID_FIELDS`, regra 422 `BUSINESS_RULE`, inexistente 404 `NOT_FOUND`, duplicado 409 `DUPLICATED`).

Código: `controllers/PersonsController`, `LookupsController`, `PersonsAppController`; `services/persons/PersonsService`,
`PersonFormReader`, `PersonFacesService`, `LookupsService`, `DeviceAccessService`; `dao/persons/PersonsDAO`, `LookupsDAO`,
`OfflineAccessDAO` (master); `dtos/persons/*`; `model/PersonSearchRanking`; `enums/LookupType`, `enums/JustificationType`.
O rosto usa `services/face/FaceService` + `utils/FaceUtils` (jOOQ). Escopo de empresa: `services/scope/CompanyScopeService`.

## Papéis e escopo

| Papel | Quem tem | Rotas |
|---|---|---|
| `ROLE_PERSONS_READ` | todo usuário do painel | GET de pessoas, listas, justificativas, foto |
| `ROLE_PERSONS_WRITE` | todo usuário do painel | POST/PUT/DELETE de pessoas, rosto, listas, justificativas; liberação do cadastro de faces offline |
| `ROLE_DEVICE` (+ `ROLE_USER`) | aparelho (e sessão do painel, como antes) | `POST /api/app/cpf`, `POST /api/sync/faces/registration` |
| `ROLE_DEVICE` | só aparelho | `GET /api/sync/admins` (sessão do painel: 403 `FORBIDDEN`, antes 403 "somente aparelho") |

Aparelho em rota do painel: 403 `DEVICE_ROUTE_FORBIDDEN` (como antes). As rotas de aparelho estão em
`SecurityConfiguration.DEVICE_ROUTES`.

Escopo de empresa (antes no `Auth.scope`, agora no service, mesmas mensagens, 403 `COMPANY_FORBIDDEN`):
`/api/persons/{id}` e subrotas (`image`, `face`), `cpfLinks?personId=`, `personId` do cadastro de faces offline e o
`companyCode` do corpo de POST/PUT de pessoa. A lista, a busca, as sugestões e `GET /api/lookups` filtram pelas empresas do
usuário, como antes.

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/lookups` | igual | READ |
| POST | `/api/lookups/:tipo` | `/api/lookups/{type}` (`departments`, `costCenters`, `jobTitles`, `calendars`, `lateTolerances`, `overtimeTolerances`, `locations`), responde **201** | WRITE |
| GET | `/api/justifications` | igual (justificativas de abono) | READ |
| GET | `/api/justifications/:tipo(marcacao\|abono)` | `/api/justifications/{type}` (`punch` \| `allowance`) | READ |
| POST | `/api/justifications/:tipo` | `/api/justifications/{type}` | WRITE |
| PUT | `/api/justifications/:tipo/:id` | `/api/justifications/{type}/{id}` | WRITE |
| DELETE | `/api/justifications/:tipo/:id` | `/api/justifications/{type}/{id}` | WRITE |
| GET | `/api/persons` | igual | READ |
| GET | `/api/persons/:pk` | `/api/persons/{id}` | READ |
| GET | `/api/persons/suggestions` | igual | READ |
| GET | `/api/persons/cpf-links?cpf=&pk=` | `/api/persons/cpfLinks?cpf=&personId=` | READ |
| POST | `/api/persons` | igual (responde **201**) | WRITE |
| PUT | `/api/persons/:pk` | `/api/persons/{id}` | WRITE |
| GET | `/api/persons/:pk/image?format=&w=` | `/api/persons/{id}/image?format=&w=` | READ |
| POST | `/api/persons/:pk/face` | `/api/persons/{id}/face` | WRITE |
| DELETE | `/api/persons/:pk/face` | `/api/persons/{id}/face` | WRITE |
| GET | `/api/persons/search?cracha=&cpf=` | `/api/persons/search?badge=&cpf=` | READ |
| POST | `/api/app/faces/authorization` | igual | WRITE (painel) |
| POST | `/api/sync/faces/registration` | igual | DEVICE/USER |
| GET | `/api/sync/admins` | igual | DEVICE |
| POST | `/api/app/cpf` | igual | DEVICE/USER |

Total de rotas não muda (21 → 21). As rotas `/api/persons/{pk}/workday|situations|classes|messages|geofence|people-manager`
são de outros módulos.

## Campos

### GET /api/lookups

| Antes | Agora |
|---|---|
| `{ ok, empresas, departamentos, centroscusto, cargos, horarios, parametros, calendarios, tolatrasos, tolhextra, localizacoes }` | `{ companies, departments, costCenters, jobTitles, schedules, parameters, calendars, lateTolerances, overtimeTolerances, locations }` |
| item `{ id, codigo, label }` | `{ id, code, label }` (`code` sempre texto: departamento e centro de custo têm código texto no Saturno) |

### POST /api/lookups/{type}

| Antes | Agora |
|---|---|
| corpo `codigo`, `descricao` | `code` (inteiro), `description` (gravada com até 200) |
| sem código/descrição: 400 "código e descrição obrigatórios" | 400 `INVALID_FIELDS`, mesma mensagem |
| tipo desconhecido: 400 "tipo desconhecido" | a rota não existe para outro valor (404 do roteador) |
| `{ ok, id, codigo, label }` (200) | `{ id, code, label }` (**201**) |

### Justificativas

| Antes | Agora |
|---|---|
| GET: `{ ok, items: [{ id, codigo, descricao }] }` (e `label` em `/api/justifications`) | `[ { id, code, description } ]` (as duas rotas) |
| POST/PUT corpo `descricao` | `description` (gravada em maiúsculas, até 100; menos de 3 letras: **422** "Digite a descrição da justificativa (pelo menos 3 letras).") |
| POST `{ ok, id, codigo, descricao, existia: true }` | `{ id, code, description, alreadyExisted: true }` |
| POST `{ ok, id, codigo, descricao, mensagem }` | `{ id, code, description, alreadyExisted: false, message }` |
| PUT/DELETE `{ ok, mensagem }` | `{ message }` (mesmos textos) |
| inexistente: 404 "Justificativa não encontrada." | 404 `NOT_FOUND`, mesma mensagem |

Novo: criar, alterar e excluir justificativa grava no log do sistema (`hs_tb_01981`) com o login e o IP da sessão.

### GET /api/persons (lista)

| Antes | Agora |
|---|---|
| `page`, `pageSize` (1..200, padrão 30), `q` | iguais |
| `status=todos\|ativos\|desligados` | `status=all\|active\|dismissed` (outro valor: 400) |
| `face=com\|sem` | `face=with\|without` |
| `sort=pk\|nome\|cracha\|cpf\|empresa\|departamento\|cargo\|admissao\|status\|face` | `sort=id\|name\|badge\|cpf\|company\|department\|jobTitle\|admissionDate\|dismissed\|face` (outro valor: por nome / relevância, como antes) |
| `dir=asc\|desc` | igual |
| `{ ok, page, pageSize, total, pages, items }` | `{ page, pageSize, total, pages, items }` |
| item = todas as colunas de `hs_tb_01170` (`p.*`) + `PK_ID_HS_TB_01170`, `CRACHA`, `NOME`, `CPF`, `EMPRESA`, `DEPARTAMENTO`, `CARGO`, `DESLIGADO`, `FACE_ID`, `HAS_FACE`, `HAS_DESCRIPTOR` | `{ id, badge, payrollCode, name, cpf, company, department, jobTitle, admissionDate (aaaa-mm-dd), dismissed, faceId, hasPhoto, hasDescriptor }` (as colunas cruas do Saturno saem da resposta) |

### GET /api/persons/{id}

| Antes (`pessoa.*`) | Agora (objeto direto) |
|---|---|
| `{ ok, pessoa }` | `{ ... }` |
| `pk` | `id` |
| `nome`, `cracha`, `codfolha`, `pis` | `name`, `badge`, `payrollCode`, `pis` (texto; vazio = `""`) |
| `empresa`, `departamento`, `centrocusto`, `cargo`, `horario`, `parametros`, `calendario`, `tolatrasos`, `tolhextra`, `localizacao` (códigos) | `companyCode`, `departmentCode`, `costCenterCode`, `jobTitleCode`, `scheduleCode`, `parameterCode`, `calendarCode`, `lateToleranceCode`, `overtimeToleranceCode`, `locationCode` (texto ou `null`) |
| `admissao`, `dtnascimento` | `admissionDate`, `birthDate` (`aaaa-mm-dd` ou `""`) |
| `salario` | `salary` |
| `tipo` (texto "0".."3") | `category` (inteiro: 0 mensalista, 1 horista, 2 estagiário, 3 professor) |
| `basemensal` (horas, 2 casas) | `monthlyHours` |
| `cpf`, `vinculo` | `cpf` (11 últimos dígitos), `linkNumber` (`""` sem duplo vínculo) |
| `sexo`, `dddtelefone`, `telefone`, `dddecelular`, `celular`, `email` | `sex`, `phoneAreaCode`, `phone`, `mobileAreaCode`, `mobile`, `email` |
| `insalubridade`, `periculosidade`, `duplovinculo` | `unhealthy`, `hazardous`, `dualLink` |
| inexistente: 404 "não encontrada" | 404 `NOT_FOUND`, mesma mensagem |

### GET /api/persons/suggestions

| Antes (`sugestoes.*`) | Agora (objeto direto) |
|---|---|
| `empresa`, `departamento`, `centrocusto`, `cargo`, `horario`, `parametros`, `calendario`, `tolatrasos`, `tolhextra` | `companyCode`, `departmentCode`, `costCenterCode`, `jobTitleCode`, `scheduleCode`, `parameterCode`, `calendarCode`, `lateToleranceCode`, `overtimeToleranceCode` |
| `cracha`, `codfolha` | `badge`, `payrollCode` (o próximo crachá livre) |
| `basemensal` | `monthlyHours` (padrão 220) |
| `dddtelefone`, `dddecelular` | `phoneAreaCode`, `mobileAreaCode` |

### GET /api/persons/cpfLinks

| Antes | Agora |
|---|---|
| `?cpf=&pk=` | `?cpf=&personId=` |
| `{ ok, outros, sugestao, semNumero }` | `{ others, suggestedLinkNumber, withoutNumber }` |
| `outros[].{pk,nome,cracha,empresa,duplo,vinculo}` | `others[].{id,name,badge,company,dualLink,linkNumber}` (`linkNumber` `""` sem número) |
| `semNumero[].{cracha,empresa,sugerido}` | `withoutNumber[].{badge,company,suggestedLinkNumber}` |

### POST / PUT /api/persons (corpo)

| Antes | Agora | Validação (mesmas regras de antes) |
|---|---|---|
| `nome`, `cracha`, `admissao` | `name`, `badge`, `admissionDate` | faltando: **422** "Preencha: nome, crachá, admissão." |
| `codfolha` | `payrollCode` | vazio = crachá |
| `cracha` com mais de 18 dígitos | | **422** "Crachá muito longo (máximo 18 dígitos)." |
| crachá de outra pessoa | | **409** `DUPLICATED` "O crachá N já é de NOME." |
| `dtnascimento` | `birthDate` | depois da admissão: **422** |
| `pis`, `cpf`, `sexo`, `salario` | `pis`, `cpf`, `sex`, `salary` | |
| `basemensal` | `monthlyHours` (texto ou número, vírgula aceita) | ≥ 1000 = minutos; vazio = 220 h |
| `tipo` | `category` | fora de 0..3 = 0 |
| `empresa` ... `localizacao` (códigos) | `companyCode` ... `locationCode` | faltando: **422** "Escolha: empresa, departamento, centro de custo, cargo, horário, parâmetro." (horário só no POST; o PUT não troca o horário) |
| `duplovinculo`, `vinculo` | `dualLink`, `linkNumber` | CPF ativo em outro cadastro sem duplo vínculo: **409** `DUPLICATED` com `details: { field: "dualLink", suggestion: N }` (antes `campo`, `sugestao`); duplo vínculo sem CPF ou sem número: **422**; número já usado: **409** |
| `dddtelefone`, `telefone`, `dddecelular`, `celular`, `email` | `phoneAreaCode`, `phone`, `mobileAreaCode`, `mobile`, `email` | |
| `insalubridade`, `periculosidade` | `unhealthy`, `hazardous` | |
| resposta `{ ok, id, aviso }` | `{ id, warning }` (POST **201**) | PUT de inexistente: 404 "Colaborador não encontrado." |

Antes os erros do formulário eram 400 (e 500 com `e.getMessage()` em erro inesperado); agora 422/409 como acima.

### Foto e rosto

| Antes | Agora |
|---|---|
| GET image `?format=jpeg\|png\|webp&w=` | igual; `Cache-Control: private, max-age=300` |
| sem foto: 404 sem corpo | 404 `NOT_FOUND` "Sem foto." |
| POST face corpo `imageBase64`, `descriptors`, `descriptor`, `forcar` | `imageBase64` (obrigatório: 400), `descriptors`, `descriptor`, `force` |
| POST face `{ ok, hasDescriptor }` | `{ hasDescriptor }` |
| rosto parecido: 409 `{ ok:false, duplicado:true, parecido:{pk,nome,similaridade}, error }` | 409 `FACE_DUPLICATED`, `message` igual, `details: { personId, name, similarity }` |
| DELETE face `{ ok, updated }` | `{ updated }` |

### GET /api/persons/search

| Antes | Agora |
|---|---|
| `?cracha=&cpf=` | `?badge=&cpf=` |
| sem os dois: 400 "informe crachá ou CPF" | 400 `INVALID_FIELDS`, mesma mensagem |
| `{ ok, pessoa: { pk, nome, cracha, cpf, hasFace } }` | `{ id, name, badge, cpf, hasPhoto }` |
| não achou: 404 "não encontrada" | 404 `NOT_FOUND` |

### App e sincronização

| Rota | Antes | Agora |
|---|---|---|
| POST `/api/app/faces/authorization` | `{ ok, grant, expira }` | `{ grant, expiresAt }` (30 dias, como antes) |
| POST `/api/sync/faces/registration` | corpo `pk`, `grant`, `imageBase64`, `descriptors`, `forcar`, `feitoEm` | `personId`, `grant`, `imageBase64`, `descriptors`, `force`, `doneAt` |
| | liberação recusada: 401/403 `{ erroGrant: true }`; `credencialColaborador: true` | mesmo status, `code: GRANT_INVALID` \| `EMPLOYEE_CREDENTIAL` \| `NOT_FOUND` \| `FORBIDDEN`, mesmas mensagens |
| | `{ ok, hasDescriptor }` | `{ hasDescriptor }` |
| GET `/api/sync/admins` | `{ ok, items: [{ login }] }` | `[ { login } ]` |
| POST `/api/app/cpf` | corpo `cpf` | igual |
| | `{ ok, pessoa: { chave, nome, cpfHash, vinculos: [{ pk (texto), folha, cracha, empresa, cargo, cnpj, vinculo }] } }` | `{ key, name, cpfHash, links: [{ id (inteiro), payrollCode, badge, company, jobTitle, cnpj, linkNumber }] }` |
| | CPF inválido: 400; nenhum ativo: 404; mais de 10 por minuto: 429 | 400 `INVALID_FIELDS`, 404 `NOT_FOUND`, 429 `TOO_MANY_ATTEMPTS` (mesmas mensagens) |

## Banco (sem mudança nesta etapa)

`hs_tb_01170`, `hs_tb_01175`, `hs_tb_01050`, `hs_tb_01060`, `hs_tb_01150`, `hs_tb_01160`, `hs_tb_01140`, `hs_tb_01120`,
`hs_tb_01130`, `hs_tb_01090`, `hs_tb_01080`, `hs_tb_01400`, `hs_tb_01210`, `hs_tb_01180` (Saturno), `faces` e, no master,
`faces_grants_api`, `usuarios_api`, `usuarios_empresas_api`. Nenhum valor inicial era gravado em tempo de execução: não há
migração nova deste módulo.

## O que muda para quem consome

- Painel (etapa 3): `web/src/components/persons/*` (`Persons.tsx`, `usePerson.ts`, `NewItem.tsx`, `personComplements.ts`),
  `registrations/Justifications.tsx`, `useJustifications.ts`, `routines/Maintenance.tsx`, `routines/GenerateFaces.tsx`,
  `home/Home.tsx`, `logs/Logs.tsx`, `timesheet/useTimesheetData.ts` (`/api/justifications/punch`), `clocking/useClockIn.ts`,
  `ppe/useDeliveryPerson.ts`.
- App (etapa 3): `mobile/components/Gate.tsx`, `hooks/useCpfConfirmation.ts` (`/api/app/cpf`), `hooks/useHrFaceCapture.ts`,
  `services/sync.ts` (`/api/sync/faces/registration`), login offline (`/api/sync/admins`).
- Dentro da API: Planilhas (`SpreadsheetsController`: pessoas, tabelas de apoio, justificativas, empresas da exportação de
  usuários) e a Maya (`AiController.findPerson`) já usam o contrato novo.
- `tools/teste`: `casos/02`, `05`, `06`, `12`, `19` no contrato novo.
