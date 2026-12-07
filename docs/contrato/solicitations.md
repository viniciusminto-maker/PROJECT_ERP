# Contrato: Solicitações do app

Módulo no padrão novo (ADR-004), no formato de [calendars.md](calendars.md) (regras gerais de erro, autenticação e
`companyId` lá).

Código: `controllers/SolicitationsController`, `services/solicitations/SolicitationsService`,
`dao/solicitations/SolicitationsDAO`, `model/Solicitation` (regras puras), `dtos/solicitations/*`. Sai o arranjo de
portas (`UnitOfWork`, `PgUnitOfWork`, `TimesheetApplier(Impl)`, `SolicitationsDAOImpl`): a aprovação é um
`@Transactional` que chama o `TimesheetService` (mesmas operações das rotas do tratamento) na mesma transação.

Papéis: `ROLE_SOLICITATIONS_READ` / `ROLE_SOLICITATIONS_WRITE` (usuário do painel). As rotas `/api/app/solicitations*`
aceitam também `ROLE_DEVICE` e estão em `SecurityConfiguration.DEVICE_ROUTES`; a fila do RH (`/api/solicitations*`)
recusa o aparelho (403 `DEVICE_ROUTE_FORBIDDEN`, como antes).

Escopo (igual ao de hoje):
- aparelho: a credencial `X-Colaborador` tem de cobrir o `employeeId` (senão **403** `EMPLOYEE_CREDENTIAL`, "Reconheça
  o rosto de novo para ver ou pedir algo deste colaborador."; antes `{ credencialColaborador: true }`), e o colaborador
  tem de ser das empresas do aparelho (403 `COMPANY_FORBIDDEN`);
- RH restrito a empresas: só vê, abre a foto, recusa e aprova pedidos de colaboradores dessas empresas; os outros
  respondem **404** "Pedido não encontrado." (antes 400).

## Valores gravados (sem mudança no banco)

O banco continua com os valores de hoje: `ds_status` `PENDENTE`, `APLICANDO`, `APROVADA`, `RECUSADA`, `CANCELADA` e
`ds_tipo` `MARCACAO`, `ABONO`, `ATESTADO`. A API fala os nomes em inglês (`PENDING`, `APPLYING`, `APPROVED`, `REJECTED`,
`CANCELLED`; `MISSING_PUNCH`, `ALLOWANCE`, `MEDICAL_CERTIFICATE`) e o enum faz a tradução (`Solicitation.Status.db()`,
`Type.db()`). Decisão do Vinicius: nada renomeado nem regravado no banco.

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| POST | `/api/app/solicitations` | igual | WRITE ou aparelho |
| GET | `/api/app/solicitations?pk=` | `/api/app/solicitations?employeeId=` | READ ou aparelho |
| POST | `/api/app/solicitations/:id/cancel` | `/api/app/solicitations/{id}/cancel` | WRITE ou aparelho |
| GET | `/api/solicitations?status=PENDENTE\|TODAS&q=` | `/api/solicitations?status=PENDING\|APPLYING\|APPROVED\|REJECTED\|CANCELLED\|ALL&search=` | READ |
| GET | `/api/solicitations/:id/photo` | `/api/solicitations/{id}/photo` | READ |
| POST | `/api/solicitations/:id/reject` | `/api/solicitations/{id}/reject` | WRITE |
| POST | `/api/solicitations/:id/approve` | `/api/solicitations/{id}/approve` | WRITE |

## Campos

### POST /api/app/solicitations (corpo)

| Antes | Agora |
|---|---|
| `pk` | `employeeId` |
| `tipo` (`MARCACAO`, `ABONO`, `ATESTADO`) | `type` (`MISSING_PUNCH`, `ALLOWANCE`, `MEDICAL_CERTIFICATE`; o valor antigo é recusado: "Escolha o que você quer pedir.") |
| `dia`, `ate` | `day`, `until` (`aaaa-mm-dd`; `until` só no atestado) |
| `horas[]` | `hours[]` ("HH:MM", até 4, só na marcação) |
| `motivo` | `reason` (3 a 500 letras) |
| `foto` | `photo` (data URL ou base64, JPG/PNG até 4 MB) |
| `evento` | `eventId` |
| resposta `{ ok, id, mensagem }` | `{ id, message }` (mesmo texto) |
| regra recusada: 400 | **422** `BUSINESS_RULE`, mesma mensagem |
| pedido igual pendente: 409 | **409** `DUPLICATED`, mesma mensagem |

### GET /api/app/solicitations e GET /api/solicitations (itens)

| Antes | Agora |
|---|---|
| `{ ok, items }` (app) / `{ ok, pendentes, items }` (RH) | array (app) / `{ pending, items }` (RH) |
| `id`, `pk`, `tipo`, `dia`, `ate`, `horas`, `motivo`, `tem_foto` | `id`, `employeeId`, `type`, `day`, `until`, `hours`, `reason`, `hasPhoto` |
| `status`, `resposta`, `resultado` | `status` (valores novos), `answer`, `result` |
| `criado`, `decidido`, `decidido_por` | `createdAt`, `decidedAt` (`aaaa-mm-ddTHH:MM:SS`, hora local), `decidedBy` |
| `evento_origem`, `evento_origem_desc` | `sourceEventId`, `sourceEventDescription` |
| só no RH: `nome`, `cracha`, `folha`, `empresa` | só no RH: `name`, `badge`, `payrollCode`, `company` |

### POST cancel / reject / approve

| Rota | Antes | Agora |
|---|---|---|
| cancel | `{ pk }` | `{ employeeId }`; já respondido: 422 "Esse pedido já foi respondido pelo RH." |
| reject | `{ resposta }` | `{ answer }` (3 a 500 letras) |
| approve (marcação) | `{ justificativa, horas?[] }` | `{ justificationId, hours?[] }` (as horas corrigem as do pedido) |
| approve (abono/atestado) | `{ eventoOrigem, eventoDestino, justificativa, integral, horas: "HH:MM" }` | `{ sourceEventId, targetEventId, justificationId, wholeDay, allowanceHours: "HH:MM" }` |
| todas | `resposta`/`mensagem` | `answer` / resposta `{ message }` (mesmos textos, "Aprovado: ...") |
| photo | bytes, `Cache-Control: private, no-store`; sem foto 404 `{ok:false,error}` | bytes, `Cache-Control: no-store, private`; sem foto **404** `NOT_FOUND` "Sem foto." |

Aprovar: reserva o pedido (`APPLYING`), aplica pelo tratamento e marca `APPROVED`, tudo numa transação. Se o tratamento
recusar (ex.: sem justificativa), **422** com a mensagem do tratamento e o pedido continua `PENDING`. Pedido já
respondido: **422** "Esse pedido já foi respondido." (antes 400).

## O que muda para quem consome

- App (etapa 3, APK 3.2.0): Espelho → pedidos (`type`, `employeeId`, `day`...), lista e cancelar.
- Painel: `web/src/components/solicitations/*` (fila, foto, aprovar, recusar).
- Log de alterações (ApiLog): aprovar/recusar continuam achando o colaborador pelo id do pedido.
- `tools/teste`: `casos/10-solicitacoes.js` e `casos/18-credencial-colaborador.js` no contrato novo.
