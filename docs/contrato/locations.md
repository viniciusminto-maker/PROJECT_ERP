# Contrato: Locais das batidas e cerca virtual (ml-7, etapa 2)

Formato e regras gerais: [calendars.md](calendars.md).

Código: `controllers/LocationsController`, `services/locations/LocationsService`, `dao/locations/LocationsDAO`,
`dtos/locations/*`, `model/Geofence` (distância haversine e avaliação contra as cercas). Tabelas `loc_batidas_api`,
`cerca_locais_api`, `doc_assinaturas_api` (Flyway `db/base/V5`: a checagem `to_regclass` a cada pedido saiu), sem mudança.

Papéis: cerca no cadastro do colaborador `ROLE_PERSONS_READ`/`ROLE_PERSONS_WRITE`; relatório `ROLE_LOCATIONS_READ`. Todo usuário
do painel tem; aparelho: 403 `DEVICE_ROUTE_FORBIDDEN`.

Escopo: cerca e relatório de uma pessoa conferem o colaborador nas empresas do usuário (403, mesmas mensagens); a lista e a
planilha filtram pelas empresas do usuário; `companyId` fora das empresas do usuário: 403 `COMPANY_FORBIDDEN` (no filtro).

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/persons/:pk/geofence` | `/api/persons/{personId}/geofence` | `ROLE_PERSONS_READ` |
| POST | `/api/persons/:pk/geofence` | `/api/persons/{personId}/geofence` | `ROLE_PERSONS_WRITE` |
| DELETE | `/api/persons/:pk/geofence?id=` | `/api/persons/{personId}/geofence?id=` | `ROLE_PERSONS_WRITE` |
| GET | `/api/locations/filters` | igual | `ROLE_LOCATIONS_READ` |
| GET | `/api/locations/employees?de=&ate=&q=&empresa=&departamento=&fora=1` | `/api/locations/employees?from=&until=&q=&companyId=&departmentId=&outside=true` | `ROLE_LOCATIONS_READ` |
| GET | `/api/locations/person/:pk?de=&ate=` | `/api/locations/person/{personId}?from=&until=` | `ROLE_LOCATIONS_READ` |
| GET | `/api/locations/inconsistencies.csv?(mesmos filtros)` | igual, com os filtros novos (download CSV) | `ROLE_LOCATIONS_READ` |

Período: `from`/`until` em `aaaa-mm-dd`; ausente ou inválido = mês atual até hoje; invertido = trocado (igual).

## Campos

### Cerca virtual

| Antes | Agora |
|---|---|
| GET `{ ok, cercas, cerca, ultimo }` | `{ fences, fence, lastLocation }` |
| `cercas[].id`, `lat`, `lng` | `id`, `lat`, `lng` |
| `cercas[].raio`, `nome`, `ativo` | `radius` (metros), `name`, `active` |
| `ultimo.{lat,lng,precisao,dt}` | `lastLocation.{lat,lng,accuracy,at}` (ou `null`) |

POST corpo: `id` (sem = nova), `lat`, `lng`, `raio` → `radius`, `nome` → `name` (até 80), `ativo` → `active` (padrão `true`).
Centro inválido ("Marque o centro da cerca no mapa.") e raio menor que 1 ("Informe o raio em metros (maior que zero).") passam
de 400 a **422** (mesmas mensagens). Cerca de outro colaborador/inexistente: 404 "Cerca não encontrada." (igual).
Resposta POST `{ ok, cercas, mensagem }` → `{ fences, message }`; DELETE `{ ok, cercas }` → `{ fences }`.
Quem alterou (`ds_alterado_por`) = login da sessão (igual).

### Filtros

`{ ok, empresas: [ {id,nome} ], departamentos }` → `{ companies: [ {id,name} ], departments }`.

### Lista de colaboradores

| Antes | Agora |
|---|---|
| `{ ok, de, ate, items }` | `{ from, until, items }` (até 1000; quem tem ponto fora da cerca primeiro) |
| `pk`, `nome`, `cracha`, `folha` | `personId`, `name`, `badge`, `payrollCode` |
| `empresa`, `departamento` | `company`, `department` |
| `pontos`, `com_local`, `fora` | `punches`, `withLocation`, `outside` |
| `ultimo` | `lastPunch` (data e hora local, sem fuso) |
| `tem_cerca` | `hasFence` |

### Relatório de uma pessoa

| Antes | Agora |
|---|---|
| `{ ok, de, ate, pessoa, cercas, cerca, pontos, assinaturas }` | `{ from, until, person, fences, fence, points, signatures }` |
| `pessoa.{pk,nome,cracha,folha,empresa,departamento}` | `person.{personId,name,badge,payrollCode,company,department}` |
| `pontos[].dt`, `tipo`, `relogio` | `at`, `type`, `clock` |
| `pontos[].lat`, `lng`, `precisao` | `lat`, `lng`, `accuracy` (ausentes quando o ponto não tem local) |
| `pontos[].dist`, `fora`, `local`, `raio` | `distance`, `outside`, `location`, `radius` (ausentes sem cerca ativa) |
| `assinaturas[].dt`, `titulo` (+ os mesmos campos de local) | `at`, `title` (+ `lat`, `lng`, `accuracy`, `distance`, `outside`, `location`, `radius`) |

Colaborador inexistente: 404 (igual); de outra empresa: 403 "Sem acesso a este colaborador." (igual).

### Planilha de inconsistências

Mesmo arquivo (UTF-8 com BOM, `;`, cabeçalho e colunas em PT-BR iguais, nome `inconsistencias_local_aaaammdd_aaaammdd.csv`).
O cabeçalho com a quantidade de linhas passa de `X-Linhas` a `X-Lines` (ninguém lia).

## O que muda para quem consome

- Painel (etapa 3): `locations/Locations.tsx`, `useLocations.ts`, `persons/useVirtualFence.ts`.
- Planilhas (aba de cercas): já usa o contrato novo (colunas da planilha iguais).
- Maya: lê `/api/locations` e `/api/persons` pelo próprio login (regex de leitura sem mudança).
