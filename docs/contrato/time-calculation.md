# Contrato: Apuração do ponto no app (ml-7, etapa 2)

Formato e regras gerais: [calendars.md](calendars.md). Grade do ponto (objeto `grid`): [timesheet.md](timesheet.md)
(`GridDTO`, o mesmo do tratamento).

Código: `controllers/TimeCalculationController`, `services/calculation/TimeCalculationService`,
`services/pointmirror/PointMirrorPdfService` (PDF do espelho, `@Service` sem banco), `dao/calculation/TimeCalculationDAO`,
`dtos/calculation/*`, a grade em `services/timesheet/GridService`.

Quem acessa: aparelho (rota de aparelho, `SecurityConfiguration.DEVICE_ROUTES`) e usuário do painel —
`@Secured({ROLE_TIMESHEET_READ, ROLE_DEVICE})`. Como antes:
- aparelho: o `X-Colaborador` tem de cobrir o colaborador pedido (403 `EMPLOYEE_CREDENTIAL` "Reconheça o rosto de novo para
  ver ou pedir algo deste colaborador."; `EMPLOYEE_CREDENTIAL_MODE=aviso` deixa passar);
- usuário ou aparelho restrito a empresas: colaborador de outra empresa = 403 `COMPANY_FORBIDDEN`.

O banco de horas (função `relatorio_espelho_ponto_retorna_bancohoras`, template jOOQ em `TimeCalculationDAO`) roda numa
transação própria que sempre volta atrás (`REQUIRES_NEW` + rollback); se falhar, `hourBank` vem `null` (como antes).

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/app/time-calculation?pk=&idx=` | `/api/app/timeCalculation?employeeId=&index=` | `ROLE_TIMESHEET_READ` ou `ROLE_DEVICE` |
| GET | `/api/app/time-calculation/pdf?pk=&idx=` | `/api/app/timeCalculation/pdf?employeeId=&index=` | `ROLE_TIMESHEET_READ` ou `ROLE_DEVICE` |

## Campos

### Parâmetros

| Antes | Agora | Validação |
|---|---|---|
| `pk` | `employeeId` | obrigatório, inteiro positivo: 400 `INVALID_FIELDS` (antes 400 "pk obrigatório") |
| `idx` | `index` | inteiro ≥ 0, padrão 0 (= período aberto); acima do último = o último (como antes) |
| `desloc` (apps antigos: -1 = anterior) | — | removido (o app novo usa `index`) |

### GET timeCalculation

Antes a grade vinha no nível de cima (sem `atividades`); agora vem inteira em `grid`.

| Antes | Agora |
|---|---|
| campos da grade (`periodo`, `colaborador`, `dias`...) | `grid` (GridDTO, ver timesheet.md; inclui `activities`) |
| `situacoes[]` `{ tipo, inicio, fim, motivo, obs }` | `situations[]` `{ type, start, end, reason, note }` (`type` é o texto gravado: "Férias", "Afastamento"...) |
| `bh` `{ anterior, credito, debito, saldo }` (minutos) | `hourBank` `{ previous, credit, debit, balance }` ou `null` |
| `origemPeriodo` `aberto\|historico` | `periodSource` `open\|history` |
| `indice` | `index` |
| `periodos[]` `{ ini, fim, origem }` | `periods[]` `{ start, end, source }` |
| `periodosHistorico` | `historyPeriodCount` |

### GET timeCalculation/pdf

`{ ok, nome, pdfBase64 }` → `{ fileName, pdfBase64 }` (mesmo PDF: `Espelho_<primeiro nome>_<início>_a_<fim>.pdf`).

### Erros

Antes as duas rotas respondiam **500** com a mensagem em qualquer erro (inclusive colaborador inexistente). Agora:
colaborador inexistente **404** "Colaborador não encontrado."; período inválido da grade **422** (mesmas mensagens);
erro inesperado 500 "Erro no servidor.".

## O que muda para quem consome

- App: `mobile/hooks/useTimesheet.ts` e `mobile/components/screens/RequestsScreen.tsx` passam à rota e aos campos novos
  (APK 3.2.0, etapa 3).
- `tools/teste`: `casos/14-matriz-rotas.js` (lista das rotas do aparelho) já usa `/api/app/timeCalculation(/pdf)`.
