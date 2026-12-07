# Contrato: Hora-aula e aulas do professor (ml-7, etapa 2)

Formato e regras gerais: [calendars.md](calendars.md) (sucesso = DTO direto, erro `{ status, message, code }`, 400 validação
de campo, 422 regra, 404 inexistente, 403 sem acesso).

Código: `controllers/ClassHoursController`, `services/classhours/ClassHoursService`, `dao/classhours/ClassHoursDAO`,
`dtos/classhours/*`. Tabelas `hs_tb_02020` (hora-aula) e `hs_tb_01177` (aulas do professor), sem mudança.

Papéis: `ROLE_REGISTRATIONS_READ`/`ROLE_REGISTRATIONS_WRITE` (Cadastros › Hora-aula) e `ROLE_PERSONS_READ`/`ROLE_PERSONS_WRITE`
(aulas no cadastro do colaborador), que todo usuário do painel tem (como hoje). Aparelho: 403 `DEVICE_ROUTE_FORBIDDEN` (como antes).
Escopo de empresa: `/api/persons/{personId}/classes` confere o colaborador nas empresas do usuário (403 `COMPANY_FORBIDDEN`,
"Seu usuário não tem acesso a este colaborador (é de outra empresa)."); professores e vinculáveis vêm só das empresas do usuário.

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/registrations/class-hours` | `/api/registrations/classHours` | `ROLE_REGISTRATIONS_READ` |
| POST | `/api/registrations/class-hours` | `/api/registrations/classHours` (**201**) | `ROLE_REGISTRATIONS_WRITE` |
| PUT | `/api/registrations/class-hours/:id` | `/api/registrations/classHours/{id}` | `ROLE_REGISTRATIONS_WRITE` |
| DELETE | `/api/registrations/class-hours/:id` | `/api/registrations/classHours/{id}` | `ROLE_REGISTRATIONS_WRITE` |
| GET | `/api/registrations/class-hours/:id/teachers` | `/api/registrations/classHours/{id}/teachers` | `ROLE_REGISTRATIONS_READ` |
| GET | `/api/registrations/class-hours/persons` | `/api/registrations/classHours/persons` | `ROLE_REGISTRATIONS_READ` |
| GET | `/api/persons/:pk/classes?de=&ate=` | `/api/persons/{personId}/classes?from=&until=` | `ROLE_PERSONS_READ` |
| POST | `/api/persons/:pk/classes` | `/api/persons/{personId}/classes` | `ROLE_PERSONS_WRITE` |
| DELETE | `/api/persons/:pk/classes?id=` ou `?de=&ate=&horaAula=` | `/api/persons/{personId}/classes?id=` ou `?from=&until=&classHourId=` | `ROLE_PERSONS_WRITE` |

## Campos

### Hora-aula (GET lista → array; POST/PUT corpo)

| Antes | Agora | Validação (422 com a mesma mensagem de antes) |
|---|---|---|
| `{ ok, items }` | `[ ... ]` | |
| `id` | `id` | |
| `codigo` | `code` | 1 a 999999, único ("Já existe outra hora-aula com o código N.") |
| `descricao` | `description` | obrigatória, gravada com até 80 (envio até 200) |
| `inicio`, `fim` | `start`, `end` | `HH:MM`; fim depois do início |
| `tempo` | `minutes` | 1 a 600 |
| `tolAtraso`, `tolSaida` | `lateTolerance`, `earlyLeaveTolerance` | 0 a 600; vazio = 0 |
| `considerar` | `minimumPresence` | 0 a 100; vazio = 0 |
| `descontaAtraso`, `atrasoUnico`, `premio` | `deductsLateness`, `singleLateness`, `bonus` | booleanos |
| `premioFator` (texto `"1,00"`) | `bonusFactor` (número) | com prêmio: maior que 0 e até 999 (vazio = 1) |
| `eventoDada`, `eventoNaoDada`, `eventoFalta`, `eventoPremio` | `givenEventId`, `notGivenEventId`, `absenceEventId`, `bonusEventId` | eventos existentes; prêmio só com `bonus` |
| `professores` | `teacherCount` (só na lista) | |

Resposta de POST/PUT/DELETE: `{ ok, id, mensagem }` → `{ id, message }` (DELETE só `message`). PUT de hora-aula inexistente:
400 → **404** "Hora-aula não encontrada.". Excluir hora-aula em uso: 400 → **422** (mesma mensagem). Código/regra: 400 → **422**.

### Professores de uma hora-aula / vinculáveis

| Antes | Agora |
|---|---|
| `{ ok, items }` | `[ ... ]` |
| `pk`, `nome`, `cracha` | `personId`, `name`, `badge` |
| `dias` (ISO, 1 = segunda) | `weekDays` |
| `de`, `ate` | `from`, `until` (`aaaa-mm-dd`) |
| `aulas` | `classCount` |
| `professor` (vinculáveis) | `teacher` |

### Aulas do professor

| Antes | Agora |
|---|---|
| parâmetros `de`, `ate` | `from`, `until` (sem período válido: 400 → **422** "Informe o período.") |
| `items[].id`, `data`, `seq` | `id`, `date`, `sequence` |
| `items[].hora_aula`, `codigo`, `descricao`, `inicio`, `fim` | `classHourId`, `code`, `description`, `start`, `end` |

POST (lançar) — corpo:

| Antes | Agora |
|---|---|
| `horasAula[]` | `classHourIds[]` (obrigatório: "Escolha as horas-aula.") |
| `datas[]` | `dates[]` (dias soltos; no máximo 13 meses) |
| `de`, `ate`, `dias[]` | `from`, `until`, `weekDays[]` (1 = segunda ... 7 = domingo) |
| `substituir` | `replace` |
| `tornarProfessor` | `makeTeacher` (grava no log do sistema com o usuário real da sessão) |
| resposta `{ ok, lancadas, removidas, mensagem }` | `{ launched, replaced, message }` |

Colaborador inexistente: 400 → **404** "Colaborador não encontrado.". Não professor sem `makeTeacher`: 400 → **422** (mesma mensagem).

DELETE: `horaAula` → `classHourId`; resposta `{ ok, mensagem }` → `{ message }`.

## O que muda para quem consome

- Painel (etapa 3): `registrations/ClassHours.tsx`, `EditClassHour.tsx`, `Teachers.tsx`, `useClassHourEditor.ts`, `useTeachers.ts`,
  `persons/TeacherLessons.tsx`, `useTeacherLessons.ts`.
- Planilhas (aba "horas-aula"): já usa o contrato novo (`SpreadsheetsController`, colunas da planilha iguais).
- Log de alterações: `ApiLog.TABLES` com `/api/registrations/classHours/{id}` (módulo gravado continua `API_CADASTRO`).
- `tools/teste`: `casos/05-cadastros.js` no contrato novo.
