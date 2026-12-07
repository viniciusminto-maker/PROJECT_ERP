# Contrato: Painel gerencial (grupo ACESSO, ml-7 etapa 2)

Regras gerais do contrato novo: [calendars.md](calendars.md#regras-gerais-do-contrato-novo-valem-para-todo-módulo-migrado).

Código: `controllers/DashboardController`, `services/dashboard/DashboardService`, `dao/dashboard/DashboardDAO`,
`dtos/dashboard/*`. Somente leitura; `ROLE_DASHBOARD_READ` (todo usuário do painel); escopo pelas empresas da sessão.

## Rota

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/dashboard/data?ini=&fim=` | `/api/dashboard/data?startDate=&endDate=` | `ROLE_DASHBOARD_READ` |

## Campos

| Antes | Agora |
|---|---|
| `ini`, `fim` (`aaaa-mm-dd`) | `startDate`, `endDate` (`aaaa-mm-dd`; ausente/inválido: 400 `INVALID_FIELDS`, antes 400 "Informe a data inicial e a final.") |
| 400 "A data inicial não pode ser maior que a final." / "Escolha um período de até 13 meses." | **422** (mesmas) |
| `{ ok, ini, fim, eventos, totais, dias }` | `{ startDate, endDate, events, totals, days }` |
| `eventos[].{id, descricao, natureza, fator, atestado, classe, ausencia}` | `events[].{id, description, nature, factor, medicalCertificate, cssClass, absenceType}` |
| `classe`: `extra` `noturno` `normal` `credito` `negativo` `afastamento` `ferias` `outro` | `cssClass`: `overtime` `night` `normal` `credit` `negative` `leave` `vacation` `other` |
| `ausencia` (texto de tela) | `absenceType` (o mesmo texto: "Faltas", "Atrasos", "Atrasos na refeição", "Saídas antecipadas", "Outros débitos") |
| `totais[].{p, e, m, d, v}` | `totals[].{employeeId, eventId, minutes, days, estimatedValue}` |
| `dias[]` = `[dia, p, e, m]` | `days[]` = `[date, employeeId, eventId, minutes]` (continua compacto em array) |
| 500 "Erro ao montar o painel: ..." | 500 `INTERNAL_ERROR` "Erro no servidor." |

O valor estimado é o mesmo cálculo: salário / horas do mês (`cd_base_horasmes`/60 ou 220) × horas × fator do evento
(0 ou vazio = 1), arredondado no centavo. O salário não sai da API.

## Banco

`hs_tb_01100`, `hs_tb_01340`, `hs_tb_01320`, `hs_tb_01170` por jOOQ (`PersonConditions.companyScope`).

## O que muda para quem consome

- Painel (etapa 3): `web/src/components/dashboards/{Dashboard.tsx,useDashboard.ts}` e o mapa de telas da Maya.
- A Maya lê `/api/dashboard` pela lista de leitura do `AiController` (só o prefixo; sem mudança de código).
