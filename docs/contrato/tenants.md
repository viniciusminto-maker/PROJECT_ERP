# Contrato: Bases de clientes (grupo ACESSO, ml-7 etapa 2)

Regras gerais do contrato novo: [calendars.md](calendars.md#regras-gerais-do-contrato-novo-valem-para-todo-módulo-migrado).

Código: `controllers/TenantsController`, `services/tenants/{TenantsService,TenantCreationService,SaturnoImport,TenantJob}`, `dao/imports/SaturnoDAO.exportTables`,
`dao/tenants/{TenantsDAO,TenantProvisioningDAO}`, `dtos/tenants/*`, `enums/{ActivationReason,CancellationStatus}`,
`db/Migrations.base`, `resources/db/base/V1__baseline.sql` (a estrutura do Saturno, gerada por `tools/flyway/estrutura-base.js`; ADR-005).

Só o master (`ROLE_MASTER`) e só na **porta de administração** (`ADMIN_PORT`, `AdminPort` no `RequestEntryFilter`): pela
porta normal a rota responde 404 `NOT_FOUND` (antes: 404 `{ ok:false, error:"rota não encontrada", soAdministracao:true }`).
Sem o papel: 403 `FORBIDDEN` (antes: "Somente o usuário master pode fazer isso.").

## Base nova sem pg_dump/psql

Antes: `pg_dump -s` da base modelo + `psql -f` no schema novo, e `psql \copy` na importação do Saturno.
Agora (`TenantCreationService`, em segundo plano):
1. `CREATE SCHEMA` (jOOQ) no banco da base modelo e a **estrutura por migrações Flyway**: a trilha única `db/base`, cuja V1 é a estrutura do Saturno
   (compatibilidade, tabelas, chaves e rotinas, gerada de `migracao/pg`), seguida de V2..Vn (tabelas da API), tudo no
   histórico `migracoes_base_api`. A subida da API faz o mesmo para as bases fixas e cria o schema que faltar: um banco
   vazio chega ao estado atual só com `migrate` (ADR-005).
2. Sem origem: copia da base modelo, numa transação com os gatilhos desligados, as tabelas de configuração não vazias da
   lista versionada `CONFIGURATION_TABLES` (só as
   colunas que existem nos dois lados; nunca dado pessoal, batidas, cálculo, log ou tabela `_api`), cria a empresa e os
   3 colaboradores de exemplo (jOOQ, classes geradas mapeadas no schema modelo/novo), ajusta as sequências; depois grava as
   batidas dos últimos 7 dias e calcula com as rotinas da base.
3. Com origem (Saturno): o `SaturnoDAO` (mssql-jdbc, login só de leitura, o mesmo de Configurações → Importação) lê cada
   tabela que existe nos dois lados, só as colunas comuns, e as linhas entram em lotes pelo *Loader* do jOOQ
   (`TenantProvisioningDAO.loadRows`) — sem processo Python, sem CSV e sem `psql`.
4. Qualquer falha apaga o schema novo e a linha do `tenants_api`.

O processo continua em memória (um reinício perde o andamento, a base fica inteira ou desfeita).

## Rotas

| Método | Rota antiga | Rota nova | Status novo |
|---|---|---|---|
| GET | `/api/admin/tenants` | igual | 200 |
| GET | `/api/admin/tenants/count` | igual | 200 |
| GET | `/api/admin/tenants/cancellations` | igual | 200 |
| POST | `/api/admin/tenants/:id/cancel` | `/api/admin/tenants/{id}/cancel` | 200 |
| POST | `/api/admin/tenants/:id/activate` | `/api/admin/tenants/{id}/activate` | 200 |
| GET | `/api/admin/tenants/activations` | igual | 200 |
| GET | `/api/admin/tenants/activations/:pk/attachment` | `/api/admin/tenants/activations/{id}/attachment` | 200 (arquivo) |
| GET | `/api/admin/tenants/job/:id` | **`/api/admin/tenants/jobs/{id}`** | 200 |
| GET | `/api/admin/tenants/:id/companies` | `/api/admin/tenants/{id}/companies` | 200 |
| POST | `/api/admin/tenants` | igual | **202** (era 200) |

## Campos

### GET lista

| Antes | Agora |
|---|---|
| `{ ok, modelo, items }` | `{ templateTenant, items }` |
| `items[].{id,label,database,schema,fixo}` | `items[].{id,label,database,schema,fixed}` |

### GET count

| Antes | Agora |
|---|---|
| `{ ok, items, total }` | `{ items, totalActiveEmployees }` |
| `usuarios`, `dispositivos` | `users`, `devices` |
| `ativos`, `desligados`, `com_foto`, `empresas` | `activeEmployees`, `dismissedEmployees`, `employeesWithFace`, `companies` |
| `ultimo_ponto` | `lastPunchAt` |
| `erro` (mensagem técnica) | `error` "Base não respondeu." (o detalhe vai para o log) |

### GET companies

`{ ok, items: [{id, codigo, nome}] }` → `[{ id, code, name }]`; base inexistente: 404 `NOT_FOUND` "Base não encontrada.".

### Cancelamento

| Antes | Agora | Validação |
|---|---|---|
| `data` | `date` (`aaaa-mm-dd`) | obrigatória (422 "Informe a data do cancelamento."; formato inválido: 400 `INVALID_JSON`) |
| `motivo` | `reason` | 10+ caracteres (422), gravado com até 1000 |
| `ciente` | `acknowledged` | `true` (422 "Leia e marque o termo...") |
| `{ ok, mensagem }` | `{ message }` (mesmos textos) | |
| 404 "Base não encontrada." | 404 `NOT_FOUND` | |
| 400 "Esta é a base em uso agora..." / "Esta base já está cancelada (...)." | **422** (mesmas) | |

### GET cancellations

| Antes | Agora |
|---|---|
| `{ ok, items }` | array |
| `id`, `label`, `data`, `motivo`, `por` | `id`, `label`, `date`, `reason`, `by` |
| `registro`, `situacao`, `resultado`, `processado` | `registeredAt`, `status`, `result`, `processedAt` |
| `situacao`: `pendente` / `offline` / `encerrado` | `status`: `pending` / `offline` / `closed` (gravado continua o código antigo: o script de retenção lê) |

### Ativação

| Antes | Agora |
|---|---|
| `motivo`: `reversao` / `pagamento` / `outro` | `reason`: `reversal` / `payment` / `other` (gravado continua `reversao`/`pagamento`/`outro`) |
| `documento` | `document` (5+ caracteres, até 2000) |
| `anexo.{nome,tipo,base64}` | `attachment.{name,type,base64}` (PDF/PNG/JPG até 8 MB) |
| `{ ok, mensagem }` | `{ message }` |
| 400 (motivo, documento, anexo, "Esta base não está cancelada...", banco removido) | **422** (mesmas mensagens) |

### GET activations

`{ ok, items: [{id, base, label, quando, por, motivo, documento, anexo}] }` → `[{ id, tenant, label, at, by, reason,
document, attachmentName }]` (`reason` em inglês como acima). Anexo: mesmo arquivo, `Content-Disposition: attachment`;
sem anexo: 404 `NOT_FOUND` "Sem anexo.".

### POST criar e GET jobs/{id}

| Antes | Agora | Validação |
|---|---|---|
| `id` | `id` | 3-30, começa com letra, `a-z0-9_` (422) |
| `label` | `label` | obrigatório (422), até 100 |
| `schema` | `schema` | padrão `projecterp_<id>`, mesma regra (422); já existe no banco: 409 `SCHEMA_EXISTS` |
| `origem` | `origin` | banco do Saturno (opcional; 422 se inválido) |
| `servidor` | `server` | servidor do SQL Server (opcional; 422 se inválido) |
| `exemplo` | `sample` | padrão `true` (só sem origem) |
| 409 "Já existe uma base com esse identificador." / "Já existe uma base sendo criada..." | 409 `TENANT_EXISTS` / `CREATION_RUNNING` | |
| resposta `{ ok, job }` | o job direto (202) | |
| `job.{id, base, schema, origem, status, etapa, passos[{t, em}], inicio, avisos}` | `{ id, tenant, schema, origin, status, stage, steps[{text, atMs}], startedAt, warnings }` | |
| `status`: `rodando` / `ok` / `erro` | `running` / `done` / `error` | |
| job inexistente: 404 "Processo não encontrado..." | 404 `NOT_FOUND` (mesma) | |

## Banco

`tenants_api`, `bases_cancelamento_api`, `bases_ativacoes_api` (master) por jOOQ; os números do monitor em cada base
(`hs_tb_01170`, `faces`, `hs_tb_01050`, `hs_tb_01311`). A estrutura é a `db/base/V1` (num schema vazio roda inteira; em base em uso é BASELINE e não roda; ADR-005).

## O que muda para quem consome

- Painel (etapa 3): `web/src/components/tenants/{Tenants,useTenantsScreen,useNewTenant,CancelTenant,ActivateTenant,Trash}`.
- `tools/teste`: `ambiente.js` (espera a base `teste3` na lista) e o caso 06 no contrato novo.
