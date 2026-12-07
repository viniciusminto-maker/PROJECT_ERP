# Contrato: Materiais e EPI (ml-7, etapa 2)

Módulo EPI no padrão novo (ADR-004), no formato de [calendars.md](calendars.md) — as **regras gerais do contrato novo**
(sucesso = DTO direto, erro `{ status, message, code, errors|details }`, 400/404/409/422/500, `companyId`, tokens iguais)
valem aqui sem repetição. É a fonte que o painel, o app e a bateria `tools/teste` usam na etapa 3.

Código: `controllers/PpeController` (`/api/ppe`, painel e o login do almoxarifado no app) e
`controllers/PpeAppController` (`/api/app/ppe`, app do colaborador e modo gestor), `services/ppe/*` (`PpeService`,
`PpeAdminService`, `PpeMovementService`, `PpeQueryService`, `PpeReportService`, `PpePdfService`, `CaepiService`,
`PpeCaller`), `dao/ppe/*` (jOOQ), `dtos/ppe/*`, `enums/PpeMovementType|PpeMovementStatus|PpeStockTransactionType|PpeReasonType`,
`model/PpeRules`, `cron/CaepiJob`, migração `db/base/V40__ppe_default_rows.sql`.

## Quem acessa (papéis)

| Papel | Quem tem | Rotas |
|---|---|---|
| `ROLE_PPE_READ` | todo usuário do painel | GET de `/api/ppe/**` (e `POST /api/ppe/movements/terms`, que só lê) |
| `ROLE_PPE_WRITE` | todo usuário do painel | POST/PUT de `/api/ppe/**` |
| `ROLE_PPE_APP` | todo usuário do painel | `/api/app/ppe/**` (app do colaborador e modo gestor) |
| `ROLE_WAREHOUSE` | aparelho com credencial do almoxarifado (`X-Almox`), que só tem este papel | os endpoints das rotas de almoxarifado (no `@Secured` junto de READ/WRITE) |
| `ROLE_DEVICE` | aparelho **sem** `X-Almox` | os endpoints de `/api/app/ppe/**` (no `@Secured` junto de `ROLE_PPE_APP`) |

Igual ao `Auth.authMW` legado: por URL, o aparelho sem `X-Almox` só alcança `SecurityConfiguration.DEVICE_ROUTES`
(`/api/app/ppe` e `/api/app/ppe/**`); fora delas, 403 `DEVICE_ROUTE_FORBIDDEN` ("rota não permitida para dispositivo").
Com `X-Almox` o aparelho só alcança `SecurityConfiguration.WAREHOUSE_ROUTES`, em qualquer método — `/api/ppe/offline`,
`support`, `materials`, `materials/{id}/photo`, `employees`, `employees/{personId}`, `movements`, `movements/{id}`,
`movements/{id}/complete|term|cancel` e `inventory` —; fora delas (inclusive o app do colaborador), 403
`WAREHOUSE_ROUTE_FORBIDDEN` ("rota não permitida", a mesma mensagem). Aparelho sem `X-Almox` numa rota de almoxarifado:
403 `DEVICE_ROUTE_FORBIDDEN`. `PpeWebTest` confere rota por rota.

Escopo por empresa (é segurança): listas e fichas de colaboradores, movimentos, painel, posse e pacote offline só mostram
pessoas das empresas do usuário/aparelho (`PersonConditions.companyScope`); movimento ou colaborador de outra empresa =
404. No app (`personId` na query ou no corpo) o colaborador de outra empresa dá 403 `COMPANY_FORBIDDEN` ("Seu usuário não
tem acesso a este colaborador (é de outra empresa).") e, no aparelho, a credencial `X-Colaborador` tem de cobrir o
`personId` (403 `EMPLOYEE_CREDENTIAL`, regra compartilhada `CompanyScopeService.checkEmployee`, "Reconheça o rosto de novo para ver ou pedir algo deste colaborador.").

**Modo gestor** (`/api/app/ppe/manager/**`): `?managerId=<pk do gestor de materiais>` em **todas** essas rotas (antes
`gestor` na query ou no corpo). Sem gestor válido: 403 `PPE_MANAGER_REQUIRED` ("Só gestor de materiais usa o almoxarifado
pelo app (marque em Cadastros > Pessoas)."). O que o gestor grava (movimento, transação, inventário, cancelamento) leva
o login `gestor <nome>`, como antes.

## Valores (enums) — no contrato em inglês, no banco o valor de hoje (`banco.md`)

| Campo | Antes | Agora |
|---|---|---|
| tipo do movimento | `ENTREGA`, `DEVOLUCAO`, `TRANSPORTE`, `DESCARTE` | `DELIVERY`, `RETURN`, `TRANSFER`, `DISPOSAL` |
| situação do movimento | `PENDENTE`, `EM_TRANSITO`, `CONCLUIDO`, `CANCELADO` | `PENDING`, `IN_TRANSIT`, `COMPLETED`, `CANCELLED` |
| tipo da transação de estoque | `ENTREGA`, `DEVOLUCAO`, `DESCARTE`, `TRANSFERENCIA_ENTRADA`, `TRANSFERENCIA_SAIDA`, `ENTRADA`, `AJUSTE`, `INVENTARIO` | `DELIVERY`, `RETURN`, `DISPOSAL`, `TRANSFER_IN`, `TRANSFER_OUT`, `STOCK_IN`, `ADJUSTMENT`, `INVENTORY` |
| tipo do material | `EPI`, `UNIFORME`, `FERRAMENTA`, `MATERIAL` | igual (códigos gravados) |
| tipo do motivo | `0` entrega, `1` devolução, `2` perda, `3` descarte | igual |
| origem da foto | `consultaca`, `camera`, `arquivo` | igual (código gravado) |
| modo de confirmação | `modo: "senha"` | `mode: "password"` (qualquer outro = rosto) |

Datas: dia = `"aaaa-mm-dd"`; data e hora = ISO-8601 (`OffsetDateTime`). Valores monetários e a similaridade do rosto
(`numeric`) saem como **número** (antes texto, como o node-pg devolvia).

## Rotas (58 → 58)

### Painel e almoxarifado (`PpeController`)

| Método | Rota antiga | Rota nova | Papel | Status novo |
|---|---|---|---|---|
| GET | `/api/ppe/ca/:ca` | `/api/ppe/ca/{caNumber}` | READ | 404 fora da base |
| GET | `/api/ppe/ca-registry/status` | `/api/ppe/caRegistry/status` | READ | |
| GET | `/api/ppe/materials?todos=1` | `/api/ppe/materials?all=true` | READ | |
| GET | `/api/ppe/materials/:id` | `/api/ppe/materials/{id}` | READ | 404 |
| GET | `/api/ppe/materials/:id/photo` | `/api/ppe/materials/{id}/photo` | READ | 404 (agora com corpo de erro) |
| POST | `/api/ppe/materials` | igual | WRITE | **201** |
| PUT | `/api/ppe/materials/:id` | `/api/ppe/materials/{id}` | WRITE | 404 |
| POST | `/api/ppe/materials/:id/photo` | `/api/ppe/materials/{id}/photo` | WRITE | 404/422 |
| GET | `/api/ppe/job-titles` | `/api/ppe/jobTitles` | READ | |
| GET | `/api/ppe/profiles` | igual | READ | |
| POST | `/api/ppe/profiles` | igual | WRITE | 409/422/404 |
| GET | `/api/ppe/support` | igual | READ | |
| POST | `/api/ppe/warehouse` | igual | WRITE | 422 |
| POST | `/api/ppe/params` | igual | WRITE | |
| GET | `/api/ppe/stock?almox=` | `/api/ppe/stock?warehouse=` | READ | |
| POST | `/api/ppe/stock/entry` | igual | WRITE | 422 |
| GET | `/api/ppe/employees?q=` | igual (`q`) | READ | |
| GET | `/api/ppe/employees/:pk` | `/api/ppe/employees/{personId}` | READ | 404 |
| POST | `/api/ppe/movements` | igual | WRITE | **201** (reenvio offline: 200) |
| GET | `/api/ppe/movements?status=&tipo=&de=&ate=&q=` | `/api/ppe/movements?status=&type=&from=&to=&q=` | READ | 400 valor/data inválidos |
| GET | `/api/ppe/movements/:id` | `/api/ppe/movements/{id}` | READ | 404 |
| POST | `/api/ppe/movements/:id/cancel` | `/api/ppe/movements/{id}/cancel` | WRITE | 404 / **422** (era 409) |
| POST | `/api/ppe/movements/:id/complete` | `/api/ppe/movements/{id}/complete` | WRITE | 403/404/**422** (era 400/409) |
| GET | `/api/ppe/movements/:id/term` | `/api/ppe/movements/{id}/term` | READ | 404 / **422** (era 409) |
| POST | `/api/ppe/movements/terms` | igual | READ | **422** (era 400) |
| GET | `/api/ppe/inventory?almox=` | `/api/ppe/inventory?warehouse=` | READ | |
| POST | `/api/ppe/inventory` | igual | WRITE | **201** (reenvio offline: 200), 422 |
| GET | `/api/ppe/inventory/:id/term` | `/api/ppe/inventory/{id}/term` | READ | 404 |
| GET | `/api/ppe/managers/:pk` | `/api/ppe/managers/{personId}` | READ | |
| POST | `/api/ppe/managers/:pk` | `/api/ppe/managers/{personId}` | WRITE | 404 |
| GET | `/api/ppe/managers` | igual | READ | |
| GET | `/api/ppe/offline` | igual | READ | |
| GET | `/api/ppe/report/:tipo(painel\|estoque\|movimentos)` | `/api/ppe/report/{type}` com `panel\|stock\|movements` | READ | outro valor: 404; **422** (era 400) |
| GET | `/api/ppe/panel` | igual | READ | |

### App do colaborador e modo gestor (`PpeAppController`, papel `ROLE_PPE_APP`)

| Método | Rota antiga | Rota nova | Status novo |
|---|---|---|---|
| GET | `/api/app/ppe?pk=` | `/api/app/ppe?personId=` | 403 escopo/credencial, 404 |
| GET | `/api/app/ppe/term/:id?pk=` | `/api/app/ppe/term/{id}?personId=` | 403, 404, **422** (era 409) |
| GET | `/api/app/ppe/photo/:id` | `/api/app/ppe/photo/{id}` | 404 (com corpo de erro) |
| POST | `/api/app/ppe/request` | igual | **201**; 403/404; **422** (era 400/409) |
| GET | `/api/app/ppe/manager/pending?gestor=` | `/api/app/ppe/manager/pending?managerId=` (+ `from`, `to`, `q`) | 403 |
| GET | `/api/app/ppe/manager/employees` | igual (`managerId`, `q`) | 403 |
| GET | `/api/app/ppe/manager/employees/:pk` | `/api/app/ppe/manager/employees/{personId}` | 403, 404 |
| GET | `/api/app/ppe/manager/materials` | igual (`managerId`; só ativos) | 403 |
| POST | `/api/app/ppe/manager/movements` | igual (`managerId`) | **201**/200; 403 |
| GET | `/api/app/ppe/manager/support` | igual | 403 |
| POST | `/api/app/ppe/manager/movements/:id/cancel` | `.../movements/{id}/cancel` | 403, 404, 422 |
| GET | `/api/app/ppe/manager/inventory` | igual (`managerId`, `warehouse`) | 403 |
| GET | `/api/app/ppe/manager/panel` | igual | 403 |
| GET | `/api/app/ppe/manager/offline` | igual | 403 |
| GET | `/api/app/ppe/manager/movements` | igual (filtros da lista) | 403 |
| GET | `/api/app/ppe/manager/movements/:id` | `.../movements/{id}` | 403, 404 |
| GET | `/api/app/ppe/manager/movements/:id/term` | `.../movements/{id}/term` | 403, 404, 422 |
| GET | `/api/app/ppe/manager/inventory/:id/term` | `.../inventory/{id}/term` | 403, 404 |
| GET | `/api/app/ppe/manager/ca/:ca` | `/api/app/ppe/manager/ca/{caNumber}` | 403, 404 |
| POST | `/api/app/ppe/manager/materials` | igual | **201**; 403 |
| PUT | `/api/app/ppe/manager/materials/:id` | `.../materials/{id}` | 403, 404 |
| POST | `/api/app/ppe/manager/materials/:id/photo` | `.../materials/{id}/photo` | 403 |
| POST | `/api/app/ppe/manager/inventory` | igual | **201**/200; 403 |
| POST | `/api/app/ppe/manager/movements/:id/complete` | `.../movements/{id}/complete` | 403, 404, 422 |

Modo gestor, como antes: `pending` = movimentos `PENDING` do tipo `DELIVERY`; em `manager/movements` (POST) um `DISPOSAL`
tem o próprio gestor como responsável (`personId = managerId`) — menos o descarte de item que está com o colaborador
(`fromEmployee: true`), que fica com o colaborador escolhido —, `RETURN` fica e qualquer outro tipo (ou nenhum) vira
`DELIVERY`; em `manager/movements/{id}/complete` o modo senha é ignorado (só rosto).

## Campos

### Base oficial de CA

| Antes | Agora |
|---|---|
| `{ ok, ca: {...}, consultaca }` | `{ ca: {...}, consultaCaUrl }` |
| `ca.ca`, `validade`, `situacao`, `fabricante`, `equipamento`, `descricao`, `marca`, `referencia`, `cor`, `aprovado_para`, `norma`, `natureza` | `ca.number`, `validUntil`, `status`, `manufacturer`, `equipment`, `description`, `brand`, `reference`, `color`, `approvedFor`, `standard`, `nature` |
| status: `{ ok, cas, atualizado_em, atualizando }` | `{ caCount, updatedAt, updating }` (o mesmo objeto em `support.caRegistry` e `panel.caRegistry`; `null` com o master fora) |

### Material (lista, ficha, painel, catálogo)

| Antes | Agora |
|---|---|
| `{ ok, items }` | array |
| `id`, `codigo`, `descricao`, `tipo`, `ca` | `id`, `code`, `description`, `type`, `caNumber` |
| `ca_validade`, `ca_situacao`, `ca_fabricante`, `ca_equipamento` | `caValidUntil`, `caStatus`, `caManufacturer`, `caEquipment` |
| `troca_dias`, `valor_unit` (texto), `estoque_minimo`, `max_requisicao` | `replacementDays`, `unitPrice` (número), `minimumStock`, `maxRequest` |
| `controla_estoque`, `ativo`, `tem_foto`, `foto_origem` | `controlsStock`, `active`, `hasPhoto`, `photoSource` |
| `estoque`, `estoque_almox` (`{ "1": 5 }`), `circulacao` | `stock`, `stockByWarehouse`, `inCirculation` |
| `ca_oficial`, `ca_vencido`, `ca_dias` | `caOfficial`, `caExpired`, `caDaysLeft` |
| ficha: `{ ok, material, estoque, caOficial }` | `{ material, stock, officialCa }` |
| `estoque[].almox`, `descricao`, `quantidade`, `localizacao` | `stock[].warehouse`, `description`, `quantity`, `location` |
| catálogo do app (`catalogo[]`) e pacote offline (`materiais[]`) | os mesmos nomes, só os campos de antes (`AppCatalogItemDTO`, `OfflineMaterialDTO`) |

Corpo (POST/PUT, também no modo gestor):

| Antes | Agora | Regra (igual) |
|---|---|---|
| `codigo` | `code` | obrigatório (422), cortado em 40; repetido: **409 `DUPLICATED`** |
| `descricao` | `description` | obrigatória (422), maiúsculas, 200 |
| `tipo` | `type` | fora da lista = `EPI` |
| `ca`, `caManual` | `caNumber`, `caManual` | CA fora da base oficial só com `caManual: true` (422) |
| `caValidade`, `caFabricante` | `caValidUntil`, `caManufacturer` | a base oficial vence o digitado |
| `trocaDias`, `valorUnit`, `estoqueMinimo`, `maxRequisicao` | `replacementDays`, `unitPrice`, `minimumStock`, `maxRequest` | números (texto não numérico: 400 `INVALID_JSON`) |
| `controlaEstoque`, `ativo` | `controlsStock`, `active` | `false` desliga |
| resposta `{ ok, id, mensagem }` | `{ id, message }` | |

Foto: corpo `{ url | dataUrl, camera }` (iguais), resposta `{ message, source }` (era `mensagem`, `origem`). Falha ao baixar
do ConsultaCA: **422** "Não foi possível baixar a foto do ConsultaCA." (antes 500 "Erro: fetch failed"); demais mensagens iguais.

### Cargos, perfis, apoio, parâmetros

| Antes | Agora |
|---|---|
| cargos `items[].{id,codigo,descricao,pessoas,perfis}` | array `{id, code, description, activeEmployeeCount, profiles}` |
| perfis `items[].{id,codigo,descricao,ativo,materiais,cargos}` | array `{id, code, description, active, materials, jobTitles}` |
| `materiais[].{perfil_id,material_id,quantidade,troca_dias,descricao,ca}` | `materials[].{profileId, materialId, quantity, replacementDays, description, caNumber}` |
| `cargos[].{perfil_id,cargo_id,descricao}` | `jobTitles[].{profileId, jobTitleId, description}` |
| POST perfil `{ id, codigo, descricao, ativo, materiais[{materialId,quantidade,trocaDias}], cargos[] }` | `{ id, code, description, active, materials[{materialId, quantity, replacementDays}], jobTitleIds[] }`; `id` inexistente: **404** "Perfil não encontrado." (antes erro de banco) |
| apoio `{ ok, almox, motivos, param, caepi }` | `{ warehouses, reasons, settings, caRegistry }` |
| `almox[].{codigo,descricao,ativo}` | `warehouses[].{code, description, active}` |
| `motivos[].{id,codigo,descricao,tipo,volta_estoque,ativo}` | `reasons[].{id, code, description, type, returnsToStock, active}` |
| `param.{texto_entrega,texto_devolucao,texto_transporte,texto_descarte,dias_alerta_ca,dias_alerta_troca,bloqueia_sem_estoque}` | `settings.{deliveryText, returnText, transferText, disposalText, caAlertDays, replacementAlertDays, blocksWithoutStock}` |
| POST almoxarifado `{codigo,descricao,ativo}` | `{code, description, active}` → `{ message }` |
| POST parâmetros `{textoEntrega,textoDevolucao,textoTransporte,textoDescarte,diasAlertaCa,diasAlertaTroca,bloqueiaSemEstoque}` | `{deliveryText, returnText, transferText, disposalText, caAlertDays, replacementAlertDays, blocksWithoutStock}` → `{ message }`; texto vazio volta ao padrão (DEFAULT da coluna, V40) |

### Estoque

| Antes | Agora |
|---|---|
| `{ ok, items, transacoes }` | `{ items, transactions }` |
| `items[].{id,codigo,descricao,ca,estoque_minimo,tipo,tem_foto,quantidade,por_almox}` | `{id, code, description, caNumber, minimumStock, type, hasPhoto, quantity, byWarehouse}` |
| `transacoes[].{data,tipo,quantidade,almox,almox_destino,usuario,obs,mov_id,descricao}` | `{happenedAt, type, quantity, warehouse, destinationWarehouse, user, notes, movementId, description}` |
| POST entrada `{almox, ajuste, itens[{materialId,quantidade,valorUnit}], obs}` | `{warehouse, adjustment, items[{materialId, quantity, unitPrice}], notes}` → `{ message }` |

### Colaborador

| Antes | Agora |
|---|---|
| lista `items[].{pk,nome,cracha,cargo,empresa,tem_face}` | array `{personId, name, badge, jobTitle, company, hasFace}` |
| ficha `{ ok, colaborador, perfil, posse, materiais, historico }` | `{ employee, profile, possession, materials, history }` |
| `colaborador.{pk,nome,cracha,cargo,cargo_id,empresa,empresa_id,temFace}` | `employee.{personId, name, badge, jobTitle, jobTitleId, company, companyId, hasFace}` |
| `perfil[].{material_id,quantidade,troca_dias,perfis}` | `profile[].{materialId, quantity, replacementDays, profiles}` |
| `posse[].{material_id,descricao,ca,tipo,tem_foto,saldo,ultima_entrega,proxima_troca}` | `possession[].{materialId, description, caNumber, type, hasPhoto, balance, lastDelivery, nextReplacement}` |
| `historico[].{id,codigo,tipo,status,criado_em,concluido_em,similaridade,itens}` | `history[].{id, code, type, status, createdAt, completedAt, faceSimilarity, items}` |

### Movimentos

Criação (POST, também `manager/movements`):

| Antes | Agora |
|---|---|
| `tipo` | `type` (`DELIVERY`...); ausente: **422** "Tipo de movimento inválido." (era 400) |
| `pessoa` | `personId` |
| `almox`, `almoxDestino` | `warehouse` (padrão `1`), `destinationWarehouse` (só `TRANSFER`) |
| `itens[].{materialId,quantidade,motivoId}` | `items[].{materialId, quantity, reasonId}` |
| `motivoId`, `obs`, `offlineId`, `quando` | `reasonId`, `notes`, `offlineId`, `happenedAt` |
| — (novo) | `fromEmployee` (só `DISPOSAL`, padrão `false`): o item está **com o colaborador** (`personId`), que o descarta por desgaste ou dano |
| `{ ok, id, mensagem }` / `{ ok, id, repetido, mensagem }` | `{ id, duplicate, message }` (**201**; reenvio = 200 com `duplicate: true`) |

**Descarte de item que está com o colaborador** (`DISPOSAL` com `fromEmployee: true`, gravado em
`epi_mov_api.do_colaborador`, migração `db/base/V46`):
- cada quantidade tem de ser no máximo o saldo da pessoa naquele material (entregas concluídas menos devoluções e
  descartes dela); senão **422** ("O colaborador está com só N de <material>: informe até N para descartar." ou "O
  colaborador não está com este material..."). Conferido na criação e de novo na conclusão;
- na conclusão o **estoque não muda**: fica só a transação `DESCARTE` com quantidade 0 e a observação
  "<código>: Nx descartado(s) pelo colaborador (estava com ele): <motivo>" (o mesmo padrão da devolução com motivo de
  descarte); o item sai da posse da pessoa (saldo, posse da ficha, do painel, do pacote offline, "em circulação" e a
  próxima troca contam esse descarte como a devolução);
- o hash do termo só ganha `"doColaborador":true` (depois de `agora`) quando a opção é usada: os termos sem ela
  continuam byte a byte iguais ao legado;
- `DISPOSAL` sem a opção funciona como antes (sai do estoque do almoxarifado). O detalhe do movimento traz
  `movement.fromEmployee`.

Lista (GET): parâmetros `status`, `type` (enums em inglês), `from`, `to` (`aaaa-mm-dd`; antes `de`/`ate`, inválido era
ignorado, agora 400), `q`. Itens `{id, code, type, status, personId, name, badge, warehouse, destinationWarehouse,
createdAt, createdBy, completedAt, completedBy, faceSimilarity, faceChecked, items, quantity}` (eram `pessoa`, `nome`,
`cracha`, `almox`, `almox_destino`, `criado_em`, `criado_por`, `concluido_em`, `concluido_por`, `similaridade`,
`rosto_conferido`, `itens`, `qtd`).

Detalhe (GET `{id}`): `{ ok, mov, itens }` → `{ movement, items }`.

| `mov.*` antes | `movement.*` agora |
|---|---|
| `id`, `codigo`, `tipo`, `status`, `pessoa`, `nome`, `cracha` | `id`, `code`, `type`, `status`, `personId`, `name`, `badge` |
| `empresa_id`, `empresa`, `cnpj`, `cargo` | `companyId`, `company`, `companyDocument`, `jobTitle` |
| `almox`, `almox_nome`, `almox_destino`, `destino_nome` | `warehouse`, `warehouseName`, `destinationWarehouse`, `destinationName` |
| `motivo_id`, `motivo`, `obs` | `reasonId`, `reason`, `notes` |
| `criado_por`, `criado_em`, `concluido_em`, `concluido_por` | `createdBy`, `createdAt`, `completedAt`, `completedBy` |
| `similaridade`, `rosto_conferido`, `confirmacao`, `hash`, `ip`, `geo`, `texto_termo` | `faceSimilarity`, `faceChecked`, `confirmation`, `hash`, `ip`, `geolocation`, `termText` |
| `chegada_em`, `chegada_por`, `cancelado_em`, `cancelado_por`, `motivo_cancel` | `arrivedAt`, `receivedBy`, `cancelledAt`, `cancelledBy`, `cancelReason` |
| `offline_id`, `enviado_em`, `tem_foto` | `offlineId`, `sentAt`, `hasPhoto` |
| `foto_item`, `assinatura` (binário no JSON) | `hasItemPhoto`, `hasSignature` (o binário só vai no termo) |

| `itens[]` antes | `items[]` agora |
|---|---|
| `material_id`, `mat_codigo`, `descricao`, `mat_tipo`, `tem_foto`, `quantidade` | `materialId`, `materialCode`, `description`, `materialType`, `hasPhoto`, `quantity` |
| `ca` (o gravado ou o do material), `ca_validade`, `ca_situacao`, `ca_oficial`, `ca_vencido`, `ca_dias` | `caNumber`, `caValidUntil`, `caStatus`, `caOfficial`, `caExpired`, `caDaysLeft` |
| `valor_unit`, `motivo_id`, `motivo`, `volta_estoque`, `proxima_troca`, `troca_dias` | `unitPrice`, `reasonId`, `reason`, `returnsToStock`, `nextReplacement`, `replacementDays` |

Cancelar: corpo `{ motivo }` → `{ reason }`; resposta `{ message }`. Agora também confere a empresa do movimento (404 para
outra empresa; antes qualquer usuário cancelava — correção de escopo).

Concluir (`complete`):

| Antes | Agora |
|---|---|
| `almox` | `warehouse` (estoque escolhido na entrega) |
| `modo: "senha"`, `senha`, `senhaOffline` | `mode: "password"`, `password`, `passwordCheckedOffline` |
| `foto`, `assinatura`, `fotoItem`, `descritor`, `geo{lat,lng}` | `photo`, `signature`, `itemPhoto`, `faceDescriptor`, `geo{lat, lng}` |
| `offlineId`, `quando` | `offlineId`, `happenedAt` |
| `{ ok, similaridade, conferido, mensagem }` / `{ ok, repetido, mensagem }` / chegada `{ ok, mensagem }` | `{ faceSimilarity, faceChecked, duplicate, message }` (chegada e reenvio: `faceSimilarity`/`faceChecked` nulos) |

Erros da conclusão: senha fora do login do almoxarifado 403 `PASSWORD_CONFIRMATION`, senha errada 403 `WRONG_PASSWORD`
(mesmas mensagens); já concluído/cancelado, sem estoque com a trava ligada, foto ausente/grande demais, almoxarifado
escolhido inválido: **422** (eram 400/409), mensagens iguais.

Termos: `GET {id}/term` (PDF inline `termo-<código>.pdf`) e `POST /movements/terms` `{ ids, formato }` → `{ ids, format }`
(`"pdf"` = um PDF `termos-epi-<dia>.pdf`, senão ZIP `termos-epi-<dia>.zip`); mesmos `Content-Type`/`Content-Disposition`.

### Inventário

| Antes | Agora |
|---|---|
| GET `{ ok, almox, itens, historico }` | `{ warehouse, items, history }` |
| `itens[].{id,codigo,descricao,ca,tipo,tem_foto,quantidade}` | `items[].{id, code, description, caNumber, type, hasPhoto, quantity}` |
| `historico[].{id,codigo,criado_em,criado_por,obs,itens,divergentes,diferenca}` | `history[].{id, code, createdAt, createdBy, notes, itemCount, divergentCount, difference}` |
| POST `{almox, itens[{materialId,contado}], obs, offlineId, quando}` | `{warehouse, items[{materialId, counted}], notes, offlineId, happenedAt}` |
| `{ ok, id, codigo, div, mensagem }` / `{ ok, id, codigo, repetido, mensagem }` | `{ id, code, divergentCount, duplicate, message }` (**201**; reenvio 200) |

### App do colaborador

| Antes | Agora |
|---|---|
| `{ ok, colaborador{pk,nome,cargo}, gestor, posse, perfil, catalogo, requisicoes }` | `{ employee{personId, name, jobTitle}, manager, possession, profile, catalog, requests }` |
| `requisicoes[].{id,codigo,tipo,status,criado_em,concluido_em,itens}` | `requests[].{id, code, type, status, createdAt, completedAt, faceSimilarity: null, items}` |
| termo `{ ok, codigo, tipo, nome, pdfBase64 }` | `{ code, type, fileName, pdfBase64 }` |
| requisição `{ pk, itens[{materialId,quantidade}], obs }` | `{ personId, items[{materialId, quantity}], notes }` → `{ id, duplicate: false, message }` (**201**) |

### Gestores

| Antes | Agora |
|---|---|
| GET `{ ok, gestor }` | `{ manager }` |
| POST `{ gestor: true }` → `{ ok, gestor, mensagem }` | `{ manager: true }` → `{ manager, message }` |
| lista `items[].{pk,nome,cracha,desde,por}` | array `{personId, name, badge, since, grantedBy}` |

### Painel

| Antes | Agora |
|---|---|
| `{ ok, param, totais, caVencido, caVencendo, estoqueBaixo, posse, posseCaVencido, mensal, caepi }` | `{ settings, totals, caExpired, caExpiring, lowStock, possession, possessionCaExpired, monthly, caRegistry }` |
| `param.{diasAlertaCa,diasAlertaTroca}` | `settings.{caAlertDays, replacementAlertDays}` |
| `totais.{materiais,comCa,caVencido,caVencendo,estoque,circulacao,estoqueBaixo,trocaVencida,trocaProxima,posseCaVencido,pendentes,emTransito}` | `totals.{materials, withCa, caExpired, caExpiring, stock, inCirculation, lowStock, replacementOverdue, replacementSoon, possessionCaExpired, pending, inTransit}` |
| `posse[].{pessoa,nome,cracha,cargo,material_id,descricao,ca,saldo,ultima_entrega,proxima_troca}` | `possession[].{personId, name, badge, jobTitle, materialId, description, caNumber, balance, lastDelivery, nextReplacement}` |
| `mensal[].{mes,tipo,qtd}` | `monthly[].{month, type, quantity}` |

### Pacote offline (`/api/ppe/offline`, `/api/app/ppe/manager/offline`)

| Antes | Agora |
|---|---|
| `{ ok, geradoEm, materiais, pessoas, perfis, posse, pendentes, estoque, apoio{almox,motivos} }` | `{ generatedAt, materials, people, profiles, possession, pending, stock, support{warehouses, reasons} }` |
| `pessoas[].{pk,nome,cracha,cargo,cargo_id,tem_face}` | `people[].{personId, name, badge, jobTitle, jobTitleId, hasFace}` |
| `perfis[].{cargo_id,material_id,quantidade,troca_dias}` | `profiles[].{jobTitleId, materialId, quantity, replacementDays}` |
| `posse[].{pessoa,material_id,saldo,ultima_entrega,proxima_troca}` | `possession[].{personId, materialId, balance, lastDelivery, nextReplacement}` |
| `pendentes[].{id,codigo,pessoa,nome,criado_em,criado_por,almox,itens}` | `pending[].{id, code, personId, name, createdAt, createdBy, warehouse, items}` |
| `estoque[].{almox,material_id,quantidade}` | `stock[].{warehouse, materialId, quantity}` |

### Relatórios (`/api/ppe/report/{type}`)

| Antes | Agora |
|---|---|
| `:tipo` = `painel`, `estoque`, `movimentos` | `{type}` = `panel`, `stock`, `movements` |
| `formato=pdf` (senão Excel) | `format=pdf` (senão Excel) |
| `almox=` | `warehouse=` |
| `escopo=completo\|almox\|selecionados`, `almoxes=1,2` | `scope=all\|warehouse\|selected`, `warehouses=1,2`; sem almoxarifado: **422** (era 400) |
| movimentos: `q`, `de`, `ate`, `tipo`, `status` | `q`, `from`, `to`, `movementType`, `status` (enums em inglês) |
| arquivo `epi-<painel\|estoque\|movimentos>-<dia>.(xlsx\|pdf)` | `epi-<panel\|stock\|movements>-<dia>.(xlsx\|pdf)` |

O conteúdo das planilhas e dos PDFs (títulos, colunas, textos, "ENTREGA", "EM TRANSITO"...) é o mesmo de antes.

## Banco

Tabelas `epi_*_api` (base) e `epi_caepi_api` (master) com os nomes de hoje (renome para `ppe_*` em `db/rename`, desligado,
ver `banco.md`). Os valores iniciais que o `PpeService.ensure`/`PpeDAO.ensureSchema` gravavam na primeira requisição viraram
a migração **`db/base/V40__ppe_default_rows.sql`**: almoxarifado `1`, linha de parâmetros, motivos de entrega/devolução/perda
(só com a tabela vazia), motivos de descarte `X01`–`X05` e os **textos padrão do termo como `DEFAULT` das colunas**
(texto nulo ou vazio passa ao padrão; salvar texto vazio volta ao padrão). Sem mudança de estrutura (jOOQ igual).

A base CAEPI é baixada em Java (`CaepiService`: `HttpClient` para http/https; o arquivo público está no FTP do governo,
lido pela conexão de URL do JDK — sem `curl`), regravada inteira numa transação do master, pelo `cron/CaepiJob` (vazia ao
subir, 60 s depois; todo dia às 03:15).

## O que muda para quem consome

- Painel (`web/src/components/ppe/*`, `web/src/components/persons/PersonManagers.tsx`) e app
  (`mobile/components/ppe/*`, `mobile/components/warehouse/*`, `PpeScreen`, `PpeMenuScreen`, `WarehouseScreen`, fila
  offline): passam aos campos e rotas novos na etapa 3; até lá, as telas de EPI desta branch não leem o contrato novo.
- Planilhas (Configurações → Planilhas: materiais, almoxarifados, perfis, motivos) e Maya (`epi_da_pessoa`,
  `movimentos_epi`, `painel_epi`, `cancelar_movimento`): já usam o contrato novo (`SpreadsheetsController`, `AiController`).
- `tools/teste`: `casos/07-epi-fiscal-feriados.js`, `11-epi-estoque.js` e `14-matriz-rotas.js` no contrato novo.
