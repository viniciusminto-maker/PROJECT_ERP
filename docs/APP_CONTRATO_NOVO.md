# App (mobile) no contrato novo da API (ml-7 etapa 3, PE-16)

O app passou às rotas, parâmetros, campos e erros de `docs/contrato/*.md`. Só os módulos `mobile/api/<domínio>/`
(`routesAPI` e mappers) conhecem rotas e campos; telas, textos e comportamento ficaram iguais.

## Regras gerais

- Erro: a mensagem vem de `message`; as decisões são por `code`/status (`RequestError.code`). Rosto de novo:
  403 `EMPLOYEE_CREDENTIAL` (ou `EMPLOYEE_CREDENTIAL_REQUIRED` no gestor de pessoas); liberação vencida: `GRANT_INVALID`;
  MFA no login: 401 `MFA_CODE_REQUIRED` / `MFA_CODE_INVALID`.
- Listas chegam como array (sem `{ ok, items }`); 204 sem corpo é resposta válida (inclusive no almoxarifado).
- Códigos que aparecem na tela continuam com o texto de antes: status dos pedidos ao RH (`PENDING` → "PENDENTE"...),
  status/tipo dos movimentos de EPI (`COMPLETED` → "CONCLUIDO", `IN_TRANSIT` → "EM_TRANSITO", `TRANSFER` → "TRANSPORTE").
- A leitura NR-1 vai na batida (`face`) com as chaves do protocolo do app (o servidor lê as mesmas chaves): sem mudança.
- Fila offline do almoxarifado: guarda o tipo da operação e o corpo nos tipos do app; rota e corpo da API são montados
  na hora do envio (`services/ppe/queueSend.ts`), então itens já enfileirados (inclusive os da 3.1.0) saem pelas rotas
  novas no formato novo.
- Dados da 3.1.0 gravados no formato antigo (caches, faces, pacote do almoxarifado) são lidos por
  `storage/legacyApi.ts` (nada dali vai ao servidor).

## Chamadas por arquivo (antiga → nova)

| Arquivo | Antes | Agora |
|---|---|---|
| `api/auth` | `POST /api/auth/login` `{usuario, senha, codigo}` → `{usuario, nomeEmpresa, mfa, error}` | igual, `{username, password, code}` → `{username, companyName}`; MFA por `code` |
| | `POST /api/auth/logout` 200 | 204 |
| | `GET /api/auth/me` `{nomeEmpresa, dispositivo, usuario}` | `{companyName, deviceName, username}` |
| | `GET /api/health` `{ok, t}` | `{status: "ok", timestamp}` |
| `api/employee` | `POST /api/app/credential` `{pk, pessoas, descritor}` → `{credencial, expira, pks}` | `{employeeId, linkedEmployeeIds, faceDescriptor}` → `{credential, expiresAt, employeeIds}` |
| | `POST /api/app/cpf` → `{pessoa:{chave, nome, vinculos[{pk, folha, cracha, empresa, cargo, cnpj, vinculo}]}}` | → `{key, name, links[{id, payrollCode, badge, company, jobTitle, cnpj, linkNumber}]}` |
| `api/faces` | `GET /api/sync/faces` `{items[{pk, nome, grupo, base, vinculos...}]}` | array `[{employeeId, name, group, baseSamples, links[{employeeId, payrollCode, link, jobTitle...}]}]` |
| | `POST /api/sync/faces/registration` `{pk, forcar, feitoEm}`; `erroGrant` | `{personId, force, doneAt}`; `code: GRANT_INVALID` |
| | `POST /api/sync/faces/remove` `{grant, pk}` | `{grant, employeeId}` |
| | `POST /api/sync/faces/sample` `{pk, descriptor}` | `{employeeId, descriptor}` |
| `api/punches` | `POST /api/sync/punches` `{pontos[{idLocal, pk, dtMarc, rosto, geo.precisao}]}` → `{aceitos, duplicados, rejeitados, comprovantes}` | `{punches[{localId, employeeId, punchTime, face, geo.accuracy}]}` → `{accepted, duplicates, rejected, receipts}` |
| `api/receipts` | `GET /api/app/receipt?pk=&nsr=&serie=&hash=` → `{dados, nome}` | `?employeeId=&nsr=&serial=&hash=` → `{data, fileName}`; comprovante `title, serial, punchTime, employer.doc, worker.doc...` |
| `api/timeClock` | `GET /api/app/messages?pk=` `{items[{texto, duracao}]}` | `?personId=` array `[{text, mode, durationSeconds}]` |
| | `POST /api/app/messages/{id}/read` `{pk}` | sem corpo, 204 |
| | `GET /api/app/documents?pk=` `{pendentes}` | `?personId=` `{pendingCount}` |
| `api/documents` | `GET /api/app/documents?pk=` `{items[{aid, titulo, ini, fim, publicado, assinado, status: assinado}]}` | `?personId=` `{items[{signatureId, title, periodStart, periodEnd, publishedAt, signedAt, status: signed}]}` |
| | `GET /api/app/documents/{aid}?pk=` `{tipo, posicao.pagina}` | `/{signatureId}?personId=` `{type, position.page}` |
| | `POST /api/app/documents/{aid}/sign` `{pk, assinatura, foto, descritor, geo.precisao, dispositivo}` → `{mensagem}` | `{personId, signature, photo, descriptor, geo.accuracy, device}` → `{message}` |
| `api/hr` | `POST /api/app/persons/manager` `{pk}` → `{grant, expira, nome}` | `{employeeId}` → `{grant, expiresAt, name}` |
| | `POST /api/app/persons/list` `{items[{PK_ID_HS_TB_01170, NOME...}]}` | array `[{id, name, badge, payrollCode, jobTitle, hasFace, hasDescriptor}]` |
| | `POST /api/app/persons/photo` `{grant, pk}` → `{foto}` | `{grant, employeeId}` → `{photo}` |
| `api/timesheet` | `GET /api/app/time-calculation?pk=&idx=` (grade no topo, `bh`, `origemPeriodo`) | `/api/app/timeCalculation?employeeId=&index=` (`grid`, `hourBank`, `periodSource`, `situations`) |
| | `GET /api/app/time-calculation/pdf?pk=&idx=` `{nome}` | `/api/app/timeCalculation/pdf?employeeId=&index=` `{fileName}` |
| | `GET /api/app/solicitations?pk=` `{items}` (`PENDENTE`, `MARCACAO`...) | `?employeeId=` array (`PENDING`, `MISSING_PUNCH`...) |
| | `POST /api/app/solicitations` `{pk, tipo, dia, motivo, horas, evento, ate, foto}` → `{mensagem}` | `{employeeId, type, day, reason, hours, eventId, until, photo}` → `{message}` |
| | `POST /api/app/solicitations/{id}/cancel` `{pk}` | `{employeeId}` |
| `api/ppe` | `GET /api/app/ppe?pk=` `{colaborador, gestor, posse, requisicoes}` | `?personId=` `{employee, manager, possession, requests}` (códigos `DELIVERY`, `COMPLETED`...) |
| | `GET /api/app/ppe/term/{id}?pk=` `{nome, codigo}` | `?personId=` `{fileName, code}` |
| `api/warehouse` | `POST /api/app/warehouse/credential` `{device}` → `{cred, expira}` | `{deviceToken}` → `{credential, expiresAt}` |
| | modo gestor `/api/app/ppe/manager/*` com `gestor` na query (GET) ou no corpo | `?managerId=` em todas as rotas, corpo sem `gestor` |
| | `GET /api/ppe/offline` `{geradoEm, materiais, pessoas, perfis, posse, pendentes, estoque, apoio}` | `{generatedAt, materials, people, profiles, possession, pending, stock, support}` |
| | `GET /api/ppe/movements?status=PENDENTE` / `?lista=1&de=&ate=&tipo=ENTREGA` | `?status=PENDING` / `?from=&to=&type=DELIVERY` (array) |
| | `POST /api/ppe/movements` `{tipo, pessoa, almox, itens[{quantidade, motivoId}], quando}` | `{type, personId, warehouse, items[{quantity, reasonId}], happenedAt}` → `{id, duplicate, message}` |
| | `POST /api/ppe/movements/{id}/complete` `{assinatura, foto, descritor, fotoItem, almox, modo: senha, senha, senhaOffline, quando}` → `{similaridade, conferido, mensagem}` | `{signature, photo, faceDescriptor, itemPhoto, warehouse, mode: password, password, passwordCheckedOffline, happenedAt}` → `{faceSimilarity, faceChecked, message}` |
| | `POST /api/ppe/movements/{id}/cancel` `{motivo}` | `{reason}` |
| | `GET /api/ppe/employees?q=` / `GET /api/ppe/employees/{pk}` | array `[{personId, name, jobTitle...}]` / `{employee, profile, possession}` |
| | `GET /api/ppe/materials`, `POST`/`PUT` `{codigo, descricao, tipo, ca, trocaDias, estoqueMinimo, controlaEstoque, ativo, caManual}` | array; `{code, description, type, caNumber, replacementDays, minimumStock, controlsStock, active, caManual}` |
| | `GET /api/ppe/inventory?almox=` / `POST` `{almox, itens[{contado}], obs, quando}` → `{mensagem}` | `?warehouse=` / `{warehouse, items[{counted}], notes, happenedAt}` → `{message}` |
| | `GET /api/ppe/support` `{almox, motivos}` / `GET /api/ppe/panel` `{totais}` | `{warehouses, reasons}` / `{totals}` |
| | `GET /api/ppe/movements/{id}/term` (PDF) | igual (gestor com `managerId`) |

Sem mudança: cabeçalhos `Authorization: Device`/`Bearer`, `X-Colaborador`, `X-Almox`; planilhas e Maya não são usadas
pelo app.
