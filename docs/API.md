# PROJECT_ERP — Documentação da API

> Documento gerado a partir da leitura do código-fonte (`server.js` e `routes/*.js`). Todos os valores de exemplo (tokens, CPFs, nomes, ids) são **fictícios**.

## Sumário

0. [Como testar](#como-testar)
1. [Visão geral](#1-visão-geral)
2. [Autenticação e sessão](#2-autenticação-e-sessão)
3. [Núcleo (server.js): autenticação, pessoas, ponto, sincronização do app, usuários e dispositivos](#3-núcleo-serverjs)
4. [Bases / clientes (routes/bases.js)](#4-bases--clientes-routesbasesjs)
5. [Importação do Saturno (routes/importacao.js)](#5-importação-do-saturno-routesimportacaojs)
6. [Cadastros (routes/cadastros.js)](#6-cadastros-routescadastrosjs)
7. [Pessoas – complementos e cadastro de escalas (routes/pessoas-extra.js)](#7-pessoas--complementos-e-cadastro-de-escalas-routespessoas-extrajs)
8. [Tratamento de ponto (routes/tratamento.js)](#8-tratamento-de-ponto-routestratamentojs)
9. [Relatórios (routes/relatorios.js)](#9-relatórios-routesrelatoriosjs)
10. [Documentos (routes/documentos.js)](#10-documentos-routesdocumentosjs)
11. [Fechamento (routes/fechamento.js)](#11-fechamento-routesfechamentojs)
12. [Rotinas (routes/rotinas.js)](#12-rotinas-routesrotinasjs)
13. [EPI e gestor de materiais (routes/epi.js)](#13-epi-e-gestor-de-materiais-routesepijs)
14. [Arquivos fiscais (routes/fiscal.js)](#14-arquivos-fiscais-routesfiscaljs)
15. [Dashboard (routes/dashboard.js)](#15-dashboard-routesdashboardjs)
16. [Tratamento coletivo (routes/coletivo.js)](#16-tratamento-coletivo-routescoletivojs)
17. [Calendários de feriados (routes/calendarios.js)](#17-calendários-de-feriados-routescalendariosjs)
18. [Locais (routes/locais.js)](#18-locais-routeslocaisjs)
19. [Eventos (routes/eventos.js)](#19-eventos-routeseventosjs)
20. [Mensagens (routes/mensagens.js)](#20-mensagens-routesmensagensjs)
- [Apêndice A — Tabelas do banco por módulo](#apêndice-a--tabelas-do-banco-por-módulo)
- [Apêndice B — Jobs automáticos](#apêndice-b--jobs-automáticos)

---

## Como testar

Os exemplos deste documento usam `curl` contra um servidor local em `http://localhost:3000` (troque pelo endereço do seu servidor). Todos os dados mostrados (nomes, CPFs, CNPJs, tokens, senhas) são **fictícios**.

**1. Obter o token** — faça login com `POST /api/auth/login`, enviando `usuario`, `senha` e, opcionalmente, `tenantHint` (a base desejada; só tem efeito para o usuário master — os demais entram sempre na própria base):

```bash
curl -X POST "http://localhost:3000/api/auth/login" \
  -H "Content-Type: application/json" \
  -d '{ "usuario": "fulano", "senha": "SuaSenha123", "tenantHint": "cliente_exemplo" }'
```

```json
{
  "ok": true,
  "token": "eyJ...exemplo",
  "refreshToken": "rft...exemplo",
  "expiraEm": 86400000,
  "tenant": "cliente_exemplo",
  "nomeEmpresa": "EMPRESA EXEMPLO LTDA",
  "usuario": "fulano",
  "master": false
}
```

**2. Guardar o token numa variável** do terminal (bash):

```bash
export TOKEN="eyJ...exemplo"
```

No PowerShell: `$env:TOKEN = "eyJ...exemplo"` (e use `curl.exe`, com `$env:TOKEN` no lugar de `$TOKEN`).

**3. Usar o token** no cabeçalho `Authorization: Bearer $TOKEN` em todas as rotas (exceto as livres: `health`, `version`, `auth/login`, `auth/refresh`, `auth/logout`):

```bash
curl "http://localhost:3000/api/auth/me" -H "Authorization: Bearer $TOKEN"
```

**Rotas do aparelho (app de ponto):** usam o token do dispositivo (o que vai no QR Code gerado por `POST /api/devices`, formato `dvc_...`) no cabeçalho `Authorization: Device $TOKEN_APARELHO`:

```bash
export TOKEN_APARELHO="dvc_...exemplo"
curl "http://localhost:3000/api/auth/me" -H "Authorization: Device $TOKEN_APARELHO"
```

**Observações**
- O token vale 24 horas; para renová-lo use `POST /api/auth/refresh` com o `refreshToken` (seção 3.2).
- Para baixar PDFs/CSVs/imagens use `-o arquivo.ext` no `curl`. O token só vale no cabeçalho `Authorization` (desde 15/10/2026 a query string `?token=` é recusada: ela vaza em log, histórico e Referer).
- Erros vêm sempre como `{ "ok": false, "error": "mensagem" }` com o status HTTP correspondente (seção 1.2).

---

## 1. Visão geral

| Item | Valor |
|---|---|
| Tecnologia | Node.js + Express, banco PostgreSQL |
| Porta padrão | `3000` (variável de ambiente `PORT`), escuta em `0.0.0.0` |
| Base URL | `http://<servidor>:3000/api` (na rede local) ou o endereço HTTPS publicado (túnel). O painel web é servido pelo mesmo endereço, fora do prefixo `/api`. |
| Formato | JSON (`Content-Type: application/json`) nos dois sentidos, salvo as rotas de arquivo indicadas em cada capítulo |
| Codificação | UTF-8 |
| Tamanho máximo do corpo | 50 MB (`bodyParser.json({ limit: '50mb' })`) — fotos vão em base64 dentro do JSON |
| Versão | `GET /api/version` devolve `{ ok:true, api:'1.0.0', ts }` |

### 1.1 Multi-cliente (tenant)

Cada cliente tem sua própria **base** (tenant), que corresponde a um *schema* PostgreSQL próprio. O schema **master** (`project_erp_new`) guarda os dados de controle da API: usuários, sessões, dispositivos, empresas liberadas por usuário e a lista de bases criadas dinamicamente. A sessão de cada requisição indica o tenant (`req.tenant`); todas as consultas de negócio rodam no schema daquele cliente (o `search_path` do pool é o schema do tenant).

### 1.2 Envelope de resposta e erros

- Sucesso: `{ "ok": true, ... }` (os demais campos variam por rota).
- Erro: `{ "ok": false, "error": "mensagem legível em português" }` — algumas rotas acrescentam campos auxiliares (ex.: `campo`, `sugestao`, `duplicado`, `erroGrant`).

| Status | Quando ocorre |
|---|---|
| `200` | Sucesso |
| `400` | Dados obrigatórios ausentes ou inválidos (validação de negócio) |
| `401` | Sem token, token/sessão expirada (`token ausente`, `sessão expirada`, `device token ausente`, `dispositivo inválido`) ou login inválido |
| `403` | Sem permissão: rota não liberada para dispositivo, rota só do master, empresa/colaborador fora do escopo do usuário |
| `404` | Registro não encontrado; rota inexistente sob `/api` → `{ ok:false, error:'rota não encontrada' }` |
| `409` | Conflito (duplicidade: crachá, CPF, login, rosto parecido com outra pessoa etc.) |
| `429` | Excesso de tentativas (login, troca de senha, consulta de CPF no app) |
| `500` | Erro inesperado; `error` traz a mensagem técnica (`e.message`) |

### 1.3 Paginação e limites

Não há paginação genérica: cada rota define a sua. Os casos principais:

- `GET /api/persons`: `page` (padrão 1) e `pageSize` (padrão 30, máximo 200); resposta com `page`, `pageSize`, `total`, `pages`, `items`.
- `GET /api/clocking/days`: `dias` (padrão 8, máximo 30).
- `GET /api/persons/:pk/image`: largura `w` entre 32 e 2048 px.
- Outros limites (quantidade máxima de linhas, períodos etc.) estão descritos nas rotas de cada capítulo.

### 1.4 CORS e cabeçalhos de segurança

- CORS (Spring Security, `security/ApiCors`) aceita: origens da variável `CORS_ORIGINS` (ou todas, se `*`), IPs de rede privada (10/8, 172.16/12, 192.168/16, 127/8), `localhost`, `capacitor://localhost`/`ionic://localhost` (app) e o próprio endereço da API (Host/X-Forwarded-Host). Nome de host sem ponto (`http://servidor`) só passa se for o próprio endereço. Sem `Access-Control-Allow-Credentials`.
- Toda resposta leva `X-Content-Type-Options: nosniff`, `X-Frame-Options: SAMEORIGIN`, `Referrer-Policy: strict-origin-when-cross-origin`, `Permissions-Policy: camera=(self), geolocation=(self), microphone=()`, `Cross-Origin-Opener-Policy: same-origin` e, quando a requisição vem por HTTPS, `Strict-Transport-Security: max-age=31536000`.

---

## 2. Autenticação e sessão

### 2.1 Rotas livres (sem token)

`GET /api/health`, `GET /api/version`, `POST /api/auth/login`, `POST /api/auth/refresh`, `POST /api/auth/logout`. Todas as demais rotas sob `/api` passam pelo middleware `authMW`.

### 2.2 Tipos de credencial

| Cabeçalho | Quem usa | Como se obtém |
|---|---|---|
| `Authorization: Bearer <token>` | Usuário do site (painel web) e telas de RH no app | `POST /api/auth/login` |
| `Authorization: Device <token>` | Aparelho (celular/tablet) do app de ponto | Cadastro do dispositivo em `POST /api/devices` (o token vai no QR Code; formato `dvc_` + 64 hex) |
| Cookie `projecterp_s` (HttpOnly) + cabeçalho `X-CSRF` | Painel web na mesma origem da API (desde 30/10/2026) | `POST /api/auth/login` com `X-Cliente: painel`: o corpo **não** traz o token; vêm os cookies `projecterp_s` (sessão, `Path=/api`), `projecterp_r` (refresh, `Path=/api/auth`), ambos HttpOnly e SameSite=Strict, e `projecterp_csrf` (legível). Toda escrita (POST/PUT/DELETE) manda `X-CSRF` = valor de `projecterp_csrf`, que é ligado à sessão; sem ele, 403. `POST /api/auth/refresh` sem corpo renova pelo cookie; `logout` apaga os cookies |

O token só é aceito no cabeçalho. A query string `?token=` não vale mais (desde 15/10/2026): para abrir PDFs/imagens, baixe com `fetch` e o cabeçalho e mostre como blob.

**Sessão do site (Bearer)**
- Token de acesso válido por **24 horas** (`expiraEm` em milissegundos); refresh token válido por **30 dias**.
- `POST /api/auth/refresh` troca o refresh por um novo par (o antigo é invalidado).
- A sessão é invalidada por logout, troca de senha (as *outras* sessões), redefinição de senha pelo master, alteração do usuário pelo master ou desativação do usuário.
- A sessão resolvida contém: `login`, `tenant`, `usuarioId`, `master` e `empresas`.

**Sessão do dispositivo (Device)**
- O token é procurado em `dispositivos_api`; dispositivo inexistente ou desativado → `401 dispositivo inválido`.
- A sessão vira `{ login: 'device:<nome do aparelho>', tenant: <base do aparelho>, device: true }`. Não há escopo de empresas para o aparelho.
- Só pode chamar as rotas da lista `ROTAS_DISPOSITIVO` (abaixo). Qualquer outra → `403 { ok:false, error:'rota não permitida para dispositivo' }`.

### 2.3 Rotas permitidas ao dispositivo (`ROTAS_DISPOSITIVO`)

A verificação é feita no caminho **sem** o prefixo `/api` e sem a query string. Qualquer método HTTP é aceito pelo filtro; o que existe de fato é o que está implementado em cada rota.

| Grupo | Caminhos liberados (com `/api`) |
|---|---|
| Sessão | `/api/auth/me` |
| Sincronização de rostos | `/api/sync/faces`, `/api/sync/faces/sample`, `/api/sync/faces/registration` |
| Sincronização de batidas | `/api/sync/punches` |
| Administradores offline | `/api/sync/admins` |
| Consulta do ponto | `/api/clocking/day`, `/api/clocking/days`, `/api/clocking/period` |
| Espelho/apuração no app | `/api/app/time-calculation`, `/api/app/time-calculation/pdf` |
| Identificação por CPF | `/api/app/cpf` |
| Documentos a assinar | `/api/app/documents`, `/api/app/documents/:id`, `/api/app/documents/:id/sign` |
| Mensagens ao colaborador | `/api/app/messages`, `/api/app/messages/:id/read` |
| EPI (colaborador) | `/api/app/ppe`, `/api/app/ppe/request`, `/api/app/ppe/photo/:id` |
| EPI — gestor de materiais | `/api/app/ppe/manager/pending`, `/api/app/ppe/manager/support`, `/api/app/ppe/manager/panel`, `/api/app/ppe/manager/movements`, `/api/app/ppe/manager/ca/:numero`, `/api/app/ppe/manager/inventory`, `/api/app/ppe/manager/inventory/:id/term`, `/api/app/ppe/manager/employees`, `/api/app/ppe/manager/employees/:id`, `/api/app/ppe/manager/materials`, `/api/app/ppe/manager/materials/:id`, `/api/app/ppe/manager/materials/:id/photo`, `/api/app/ppe/manager/movements`, `/api/app/ppe/manager/movements/:id/complete`, `/api/app/ppe/manager/movements/:id/term` |

(`:id`/`:numero` = somente dígitos.)

### 2.4 Usuário master e escopo por empresa

- **Master** (`ck_master` em `usuarios_api`): acessa qualquer base, escolhe a base no login (`tenantHint`) ou troca depois com `POST /api/auth/tenant`, e é o único que pode usar as rotas protegidas por `soMaster` (usuários, bases, importação). Quem não é master recebe `403 { error:'Somente o usuário master pode fazer isso.' }`. O usuário `admin` é sempre master e não pode ser rebaixado nem desativado.
- **Escopo por empresa** (`req.empresas`): se o usuário tiver empresas liberadas em `usuarios_empresas_api` (para a base da sessão), só vê e altera essas empresas; `null` = todas (master ou usuário sem restrição). As listagens filtram por `req.empresas` em cada rota.
- **Barreira de escopo** (`routes/escopo.js`), aplicada a toda rota `/api` (exceto as livres) quando o usuário é restrito:
  - `query.empresa` / `body.empresa` (em `POST/PUT /api/persons` o `body.empresa` é o **código** da empresa, convertido para id) e `/api/registrations/companies/:id` fora do escopo → `403 Seu usuário não tem acesso a esta empresa.`
  - `POST /api/registrations/companies` por usuário restrito → `403 Seu usuário é restrito a algumas empresas e não pode criar empresas novas.`
  - `query.pk`, `body.pk`, `body.pessoas[]`, `/api/persons/:id...` ou `/api/timesheet/punches/:id` apontando para colaborador de outra empresa → `403 Seu usuário não tem acesso a este colaborador (é de outra empresa).`

### 2.5 Proteção contra força bruta

- Login: 5 erros seguidos do mesmo IP + usuário **ou** 30 erros do mesmo IP bloqueiam por 15 min → `429 Muitas tentativas erradas. Tente de novo em N minuto(s).` (atrás do túnel, o IP real vem de `CF-Connecting-IP`).
- Troca de senha: 5 erros do mesmo IP + usuário bloqueiam por 15 min.
- Consulta de CPF no app (`POST /api/app/cpf`): máximo 10 por minuto por aparelho.

### 2.6 Exemplo de login

```http
POST /api/auth/login
Content-Type: application/json

{ "usuario": "fulano", "senha": "SuaSenha123", "tenantHint": "" }
```

```json
{
  "ok": true,
  "token": "eyJ...exemplo",
  "refreshToken": "rft...exemplo",
  "expiraEm": 86400000,
  "tenant": "cliente_exemplo",
  "nomeEmpresa": "EMPRESA EXEMPLO LTDA",
  "usuario": "fulano",
  "master": false
}
```

Requisições seguintes:

```http
GET /api/auth/me
Authorization: Bearer eyJ...exemplo
```

```json
{ "ok": true, "tenant": "cliente_exemplo", "nomeEmpresa": "EMPRESA EXEMPLO LTDA", "usuario": "fulano",
  "device": false, "master": false, "dispositivo": null, "empresas": [1, 3] }
```

---

## 3. Núcleo (server.js)

Rotas registradas diretamente em `server.js`: sessão, tabelas auxiliares, cadastro básico de pessoas e rosto, ponto (reconhecimento, registro, consulta e manutenção simples), sincronização com o app de ponto, apuração do app, usuários e dispositivos.

### 3.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| POST | `/api/auth/login` | Login do site; devolve token e refresh |
| POST | `/api/auth/refresh` | Renova o token com o refresh token |
| POST | `/api/auth/logout` | Encerra a sessão do token |
| GET | `/api/auth/me` | Dados da sessão atual (usuário ou dispositivo) |
| POST | `/api/auth/tenant` | Master troca de base sem sair |
| POST | `/api/auth/password` | Usuário troca a própria senha |
| GET | `/api/health` | Saúde da API (público) |
| GET | `/api/version` | Versão da API (público) |
| GET | `/api/lookups` | Listas auxiliares (empresas, departamentos, cargos, horários...) |
| POST | `/api/lookups/:tipo` | Cria item rápido numa lista auxiliar |
| GET | `/api/justifications` | Lista de justificativas/motivos |
| GET | `/api/persons` | Lista paginada de colaboradores com busca |
| GET | `/api/persons/:pk` | Ficha de um colaborador |
| GET | `/api/persons/suggestions` | Valores sugeridos para um colaborador novo |
| GET | `/api/persons/cpf-links` | Outros cadastros ativos com o mesmo CPF (duplo vínculo) |
| POST | `/api/persons` | Cria colaborador |
| PUT | `/api/persons/:pk` | Altera colaborador |
| GET | `/api/persons/:pk/image` | Foto do rosto (imagem) |
| POST | `/api/persons/:pk/face` | Grava foto + vetores do rosto |
| DELETE | `/api/persons/:pk/face` | Apaga foto/vetores do rosto |
| GET | `/api/persons/search` | Busca um colaborador por crachá ou CPF |
| POST | `/api/app/faces/authorization` | Gera autorização (30 dias) para cadastro de rostos offline no app |
| POST | `/api/sync/faces/registration` | App envia rosto cadastrado offline (com a autorização) |
| GET | `/api/sync/admins` | Aparelho baixa dados para conferir senha de RH offline |
| POST | `/api/app/cpf` | App identifica o colaborador pelo CPF |
| POST | `/api/clocking/recognize` | Reconhecimento facial no servidor |
| POST | `/api/clocking/register` | Registra batida pelo navegador (REP-P) |
| GET | `/api/clocking/days` | Últimos N dias de batidas do colaborador |
| GET | `/api/clocking/day` | Batidas e abonos de um dia |
| GET | `/api/clocking/period` | Batidas por dia num período |
| POST | `/api/clocking/punch` | Inclui marcação manual |
| DELETE | `/api/clocking/punch/:id` | Exclui marcação |
| PUT | `/api/clocking/punch/:id/rollover` | Marca/desmarca virada de dia na marcação |
| POST | `/api/clocking/allowance` | Inclui abono de minutos |
| DELETE | `/api/clocking/allowance` | Exclui abono |
| GET | `/api/closure/employees` | Lista simples de colaboradores ativos |
| GET | `/api/sync/faces` | App baixa rostos para reconhecimento offline |
| POST | `/api/sync/faces` | Mesmo que o GET, sem filtro de data |
| POST | `/api/sync/faces/sample` | App envia amostra de rosto para aprendizado |
| POST | `/api/sync/punches` | App envia lote de batidas (offline/online) |
| GET | `/api/users` | Lista usuários (master) |
| POST | `/api/users` | Cria usuário (master) |
| PUT | `/api/users/:id` | Altera base/master/empresas do usuário (master) |
| POST | `/api/users/:id/new-password` | Redefine senha de um usuário (master) |
| DELETE | `/api/users/:id` | Desativa usuário (master) |
| GET | `/api/devices` | Lista aparelhos do app de ponto |
| POST | `/api/devices` | Cadastra aparelho e devolve o QR |
| DELETE | `/api/devices/:id` | Desativa aparelho |
| POST | `/api/devices/:id/qr` | Reemite o QR de um aparelho |
| GET | `/api/app/time-calculation` | Apuração/espelho do período para o app (somente leitura) |
| GET | `/api/app/time-calculation/pdf` | PDF do espelho para o app (base64 no JSON) |

---

### 3.1 `POST /api/auth/login`
- **Descrição:** autentica usuário e senha (senha conferida por hash SHA-256 em `usuarios_api`) e cria uma sessão. O usuário master entra na base indicada em `tenantHint` (se existir); os demais sempre na própria base.
- **Quem pode chamar:** público (rota livre).
- **Corpo (JSON):** `usuario` (string, obrigatório), `senha` (string, obrigatório), `tenantHint` (string, opcional — só tem efeito para master).
- **Resposta (200):** `token`, `refreshToken`, `expiraEm` (ms; 24 h), `tenant`, `nomeEmpresa` (rótulo da base), `usuario`, `master` (boolean).
- **Erros de negócio:** `400 usuário e senha obrigatórios`; `401 usuário ou senha inválidos`; `429 Muitas tentativas erradas. Tente de novo em N minuto(s).`; `500 base do usuário não está configurada: <base>`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/auth/login" \
  -H "Content-Type: application/json" \
  -d '{ "usuario": "ana.exemplo", "senha": "SuaSenha123", "tenantHint": "" }'
```

Resposta (200):

```json
{
  "ok": true,
  "token": "eyJ...exemplo",
  "refreshToken": "rft...exemplo",
  "expiraEm": 86400000,
  "tenant": "cliente_exemplo",
  "nomeEmpresa": "EMPRESA EXEMPLO LTDA",
  "usuario": "ana.exemplo",
  "master": false
}
```

Erro (401):

```json
{ "ok": false, "error": "usuário ou senha inválidos" }
```

### 3.2 `POST /api/auth/refresh`
- **Descrição:** troca um refresh token válido por um novo par token/refresh; a sessão antiga é desativada.
- **Quem pode chamar:** público (rota livre).
- **Corpo (JSON):** `refreshToken` (string).
- **Resposta (200):** `token`, `refreshToken`, `expiraEm`.
- **Erros de negócio:** `400 refreshToken obrigatório`; `401 refresh inválido` (inexistente, inativo ou vencido).

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/auth/refresh" \
  -H "Content-Type: application/json" \
  -d '{ "refreshToken": "rft...exemplo" }'
```

Resposta (200):

```json
{
  "ok": true,
  "token": "eyJ...exemplo",
  "refreshToken": "rft...exemplo",
  "expiraEm": 86400000
}
```

Erro (401):

```json
{ "ok": false, "error": "refresh inválido" }
```

### 3.3 `POST /api/auth/logout`
- **Descrição:** desativa a sessão do token informado (cabeçalho `Authorization: Bearer`). Sem token, apenas responde ok.
- **Quem pode chamar:** público (rota livre).
- **Resposta (200):** `{ ok:true }`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/auth/logout" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true }
```

### 3.4 `GET /api/auth/me`
- **Descrição:** dados da sessão corrente.
- **Quem pode chamar:** site e dispositivo.
- **Resposta (200):** `tenant`, `nomeEmpresa`, `usuario`, `device` (boolean), `master` (boolean), `dispositivo` (nome do aparelho ou `null`), `empresas` (lista de ids ou `null` = todas), `bases` (somente para master: `[{ id, label }]`).
- **Erros de negócio:** na prática o middleware responde antes com `401 token ausente` ou `401 sessão expirada` (aparelho: `401 dispositivo inválido`); `401 não autenticado` só ocorre se a sessão não for resolvida.

**Exemplo** (usuário do site)

```bash
curl "http://localhost:3000/api/auth/me" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "tenant": "cliente_exemplo",
  "nomeEmpresa": "EMPRESA EXEMPLO LTDA",
  "usuario": "ana.exemplo",
  "device": false,
  "master": false,
  "dispositivo": null,
  "empresas": [1, 3]
}
```

Pelo aparelho (`-H "Authorization: Device $TOKEN_APARELHO"`) vêm `"device": true`, `"usuario": "device:TABLET RECEPCAO"`, `"dispositivo": "TABLET RECEPCAO"` e `"empresas": null`. Para master, a resposta inclui também `"bases": [{ "id": "cliente_exemplo", "label": "EMPRESA EXEMPLO LTDA" }]`.

### 3.5 `POST /api/auth/tenant`
- **Descrição:** o master troca de base sem sair: cria nova sessão na base escolhida e revoga a atual.
- **Quem pode chamar:** site, somente master.
- **Corpo (JSON):** `tenant` (string — id da base).
- **Resposta (200):** `token`, `refreshToken`, `expiraEm`, `tenant`, `nomeEmpresa`, `usuario`, `master: true`.
- **Erros de negócio:** `403 Somente o usuário master pode trocar de base.`; `400 Base não encontrada.`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/auth/tenant" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "tenant": "cliente_exemplo" }'
```

Resposta (200):

```json
{
  "ok": true,
  "token": "eyJ...exemplo",
  "refreshToken": "rft...exemplo",
  "expiraEm": 86400000,
  "tenant": "cliente_exemplo",
  "nomeEmpresa": "EMPRESA EXEMPLO LTDA",
  "usuario": "admin",
  "master": true
}
```

Erro (400):

```json
{ "ok": false, "error": "Base não encontrada." }
```

### 3.6 `POST /api/auth/password`
- **Descrição:** o próprio usuário troca a senha (confirma a atual). Encerra as outras sessões do usuário; a atual continua.
- **Quem pode chamar:** site (não dispositivo).
- **Corpo (JSON):** `atual` (string), `nova` (string — mínimo 8 caracteres, com letras e números).
- **Resposta (200):** `mensagem` ("Senha alterada. As outras sessões abertas deste usuário foram encerradas.").
- **Erros de negócio:** `403 não permitido` (dispositivo); `400 A nova senha precisa de pelo menos 8 caracteres, com letras e números.`; `400 A nova senha é igual à atual.`; `400 Essa senha é a padrão e não pode ser usada.`; `400 Senha atual incorreta.`; `429 Muitas tentativas erradas. Tente de novo em N minuto(s).`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/auth/password" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "atual": "SuaSenha123", "nova": "NovaSenha456" }'
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Senha alterada. As outras sessões abertas deste usuário foram encerradas." }
```

Erro (400):

```json
{ "ok": false, "error": "Senha atual incorreta." }
```

### 3.7 `GET /api/health`
- **Descrição:** verifica se a API e o banco master respondem. Não expõe nome de banco/usuário.
- **Quem pode chamar:** público.
- **Resposta (200):** `{ ok:true, t:<timestamp> }`.
- **Erros:** `500 banco indisponível`.

**Exemplo**

```bash
curl "http://localhost:3000/api/health"
```

Resposta (200):

```json
{ "ok": true, "t": 1791374400000 }
```

Erro (500):

```json
{ "ok": false, "error": "banco indisponível" }
```

### 3.8 `GET /api/version`
- **Descrição:** versão da API.
- **Quem pode chamar:** público.
- **Resposta (200):** `{ ok:true, api:'1.0.0', ts:<timestamp> }`.

**Exemplo**

```bash
curl "http://localhost:3000/api/version"
```

Resposta (200):

```json
{ "ok": true, "api": "1.0.0", "ts": 1791374400000 }
```

### 3.9 `GET /api/lookups`
- **Descrição:** listas auxiliares usadas nos formulários. Cada item é `{ id, codigo, label }`. Empresas respeitam o escopo do usuário; itens excluídos não aparecem.
- **Quem pode chamar:** site.
- **Resposta (200):** `empresas`, `departamentos`, `centroscusto`, `cargos`, `horarios`, `parametros`, `calendarios`, `tolatrasos`, `tolhextra`, `localizacoes`.

**Exemplo**

```bash
curl "http://localhost:3000/api/lookups" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "empresas": [{ "id": 1, "codigo": 1, "label": "EMPRESA EXEMPLO LTDA" }],
  "departamentos": [{ "id": 4, "codigo": 10, "label": "ADMINISTRATIVO" }],
  "centroscusto": [{ "id": 2, "codigo": 100, "label": "ESCRITORIO" }],
  "cargos": [{ "id": 7, "codigo": 15, "label": "AUXILIAR ADMINISTRATIVO" }],
  "horarios": [{ "id": 3, "codigo": 1, "label": "08:00-12:00 13:00-17:48" }],
  "parametros": [{ "id": 1, "codigo": 1, "label": "PADRAO CLT" }],
  "calendarios": [{ "id": 1, "codigo": 1, "label": "FERIADOS NACIONAIS" }],
  "tolatrasos": [{ "id": 1, "codigo": 1, "label": "10 MINUTOS" }],
  "tolhextra": [{ "id": 1, "codigo": 1, "label": "10 MINUTOS" }],
  "localizacoes": [{ "id": 1, "codigo": 1, "label": "MATRIZ" }]
}
```

### 3.10 `POST /api/lookups/:tipo`
- **Descrição:** cria rapidamente um item numa lista auxiliar.
- **Quem pode chamar:** site.
- **Parâmetros de caminho:** `tipo` — um de `departamentos`, `centroscusto`, `cargos`, `tolatrasos`, `tolhextra`, `calendarios`, `localizacoes`.
- **Corpo (JSON):** `codigo` (inteiro), `descricao` (string, até 200 caracteres).
- **Resposta (200):** `id`, `codigo`, `label`.
- **Erros de negócio:** `400 código e descrição obrigatórios`; `400 tipo desconhecido`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/lookups/cargos" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "codigo": 16, "descricao": "ANALISTA DE RH" }'
```

Resposta (200):

```json
{ "ok": true, "id": 42, "codigo": 16, "label": "ANALISTA DE RH" }
```

Erro (400):

```json
{ "ok": false, "error": "código e descrição obrigatórios" }
```

### 3.11 `GET /api/justifications`
- **Descrição:** justificativas/motivos (abonos, ocorrências) não excluídas.
- **Quem pode chamar:** site.
- **Resposta (200):** `items: [{ id, codigo, label }]`.

**Exemplo**

```bash
curl "http://localhost:3000/api/justifications" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "id": 1, "codigo": 1, "label": "ATESTADO MEDICO" },
    { "id": 2, "codigo": 2, "label": "DECLARACAO DE COMPARECIMENTO" }
  ]
}
```

### 3.12 `GET /api/persons`
- **Descrição:** lista paginada de colaboradores (não excluídos), com busca tolerante (ignora acentos, maiúsculas e ordem das palavras, aceita erros de digitação; dígitos procuram em crachá, folha, id ou CPF). Com busca e sem ordenação escolhida, ordena por relevância.
- **Quem pode chamar:** site (filtra pelo escopo de empresas).
- **Query:** `page` (int, padrão 1); `pageSize` (int, padrão 30, máx. 200); `q` (string, até 100); `status` (`todos` | `ativos` | `desligados`, padrão `todos`); `face` (`com` | `sem` — tem/não tem rosto válido); `sort` (`nome` | `cracha` | `cpf` | `pk` | `empresa` | `departamento` | `cargo` | `admissao` | `status` | `face`); `dir` (`asc` | `desc`).
- **Resposta (200):** `page`, `pageSize`, `total`, `pages`, `items` — cada item traz todas as colunas do cadastro mais `PK_ID_HS_TB_01170`, `CRACHA`, `NOME`, `CPF`, `EMPRESA`, `DEPARTAMENTO`, `CARGO`, `DESLIGADO`, `FACE_ID`, `HAS_FACE` (0/1), `HAS_DESCRIPTOR` (0/1).

**Exemplo**

```bash
curl "http://localhost:3000/api/persons?page=1&pageSize=30&q=ana%20silva&status=ativos&face=com" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200) — cada item traz também todas as colunas brutas de `hs_tb_01170` (`pk_id_hs_tb_01170`, `ds_nome_hs_tb_01170` etc.), omitidas aqui:

```json
{
  "ok": true,
  "page": 1,
  "pageSize": 30,
  "total": 1,
  "pages": 1,
  "items": [
    {
      "PK_ID_HS_TB_01170": 1234,
      "CRACHA": "1050",
      "NOME": "ANA EXEMPLO DA SILVA",
      "CPF": "00000000000",
      "EMPRESA": "EMPRESA EXEMPLO LTDA",
      "DEPARTAMENTO": "ADMINISTRATIVO",
      "CARGO": "AUXILIAR ADMINISTRATIVO",
      "DESLIGADO": false,
      "FACE_ID": 87,
      "HAS_FACE": 1,
      "HAS_DESCRIPTOR": 1
    }
  ]
}
```

### 3.13 `GET /api/persons/:pk`
- **Descrição:** ficha de um colaborador para edição. Campos de vínculo vêm como **códigos** (não ids).
- **Quem pode chamar:** site (escopo de empresa verificado).
- **Parâmetros de caminho:** `pk` (inteiro).
- **Resposta (200):** `pessoa: { pk, nome, cracha, codfolha (Folha), pis, empresa, departamento, centrocusto, cargo, horario, parametros, calendario, tolatrasos, tolhextra, localizacao, admissao (AAAA-MM-DD), salario, basemensal (horas), dtnascimento, cpf (11 dígitos), vinculo (nº do vínculo ou ''), sexo, dddtelefone, telefone, dddecelular, celular, email, insalubridade, periculosidade, duplovinculo }`.
- **Erros de negócio:** `404 não encontrada`.

**Exemplo**

```bash
curl "http://localhost:3000/api/persons/1234" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "pessoa": {
    "pk": 1234,
    "nome": "ANA EXEMPLO DA SILVA",
    "cracha": "1050",
    "codfolha": "1050",
    "pis": "00000000000",
    "empresa": 1,
    "departamento": 10,
    "centrocusto": 100,
    "cargo": 15,
    "horario": 1,
    "parametros": 1,
    "calendario": 1,
    "tolatrasos": 1,
    "tolhextra": 1,
    "localizacao": 1,
    "admissao": "2024-03-01",
    "salario": "2500.00",
    "basemensal": 220,
    "dtnascimento": "1990-05-20",
    "cpf": "00000000000",
    "vinculo": "",
    "sexo": "F",
    "dddtelefone": "11",
    "telefone": "30000000",
    "dddecelular": "11",
    "celular": "900000000",
    "email": "ana@exemplo.com.br",
    "insalubridade": false,
    "periculosidade": false,
    "duplovinculo": false
  }
}
```

Erro (404):

```json
{ "ok": false, "error": "não encontrada" }
```

### 3.14 `GET /api/persons/suggestions`
- **Descrição:** sugestões para cadastrar um colaborador novo: próximo crachá livre e os valores mais usados entre os ativos (no escopo do usuário).
- **Quem pode chamar:** site.
- **Resposta (200):** `sugestoes: { empresa, departamento, centrocusto, cargo, horario, parametros, calendario, tolatrasos, tolhextra (códigos), cracha, codfolha, basemensal (horas, padrão 220), dddtelefone, dddecelular }`.

**Exemplo**

```bash
curl "http://localhost:3000/api/persons/suggestions" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "sugestoes": {
    "empresa": 1,
    "departamento": 10,
    "centrocusto": 100,
    "cargo": 15,
    "horario": 1,
    "parametros": 1,
    "calendario": 1,
    "tolatrasos": 1,
    "tolhextra": 1,
    "cracha": "1051",
    "codfolha": "1051",
    "basemensal": 220,
    "dddtelefone": "11",
    "dddecelular": "11"
  }
}
```

### 3.15 `GET /api/persons/cpf-links`
- **Descrição:** consultada ao sair do campo CPF: outros cadastros ativos com o mesmo CPF e o nº de vínculo sugerido (duplo vínculo).
- **Quem pode chamar:** site.
- **Query:** `cpf` (string), `pk` (int, opcional — o próprio cadastro, para ignorá-lo).
- **Resposta (200):** `outros: [{ pk, nome, cracha, empresa, duplo, vinculo }]`, `sugestao` (nº 1..9), `semNumero: [{ cracha, empresa, sugerido }]`. CPF inválido → `outros: []`.

**Exemplo**

```bash
curl "http://localhost:3000/api/persons/cpf-links?cpf=000.000.000-00&pk=1234" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200) — CPF fictício; com CPF real já cadastrado em outro vínculo ativo:

```json
{
  "ok": true,
  "outros": [
    { "pk": 987, "nome": "ANA EXEMPLO DA SILVA", "cracha": "2050", "empresa": "EMPRESA EXEMPLO LTDA", "duplo": false, "vinculo": null }
  ],
  "sugestao": 2,
  "semNumero": [{ "cracha": "2050", "empresa": "EMPRESA EXEMPLO LTDA", "sugerido": 1 }]
}
```

CPF inválido (ou de dígitos repetidos) → `{ "ok": true, "outros": [] }`.

### 3.16 `POST /api/persons`
- **Descrição:** cria colaborador (`hs_tb_01170` + documentos/contato `hs_tb_01175`) numa transação. A tela envia **códigos** de empresa, departamento etc. Duplo vínculo: o CPF é gravado com 12 dígitos (nº do vínculo na frente).
- **Quem pode chamar:** site (escopo: o código da empresa precisa estar liberado).
- **Corpo (JSON):** `nome` (string, obrig.), `cracha` (dígitos, obrig., máx. 18), `admissao` (AAAA-MM-DD ou DD/MM/AAAA, obrig.), `codfolha` (Folha; padrão = crachá), `pis`, `cpf`, `duplovinculo` (boolean), `vinculo` (int 1..9), `empresa`, `departamento`, `centrocusto`, `cargo`, `horario`, `parametros` (códigos; obrigatórios), `calendario`, `tolatrasos`, `tolhextra`, `localizacao` (códigos, opcionais), `salario` (número), `basemensal` (horas; ≥ 1000 é tratado como minutos; padrão 220), `dtnascimento`, `sexo` (`M`/`F`), `dddtelefone`, `telefone`, `dddecelular`, `celular`, `email`, `insalubridade`, `periculosidade` (boolean).
- **Resposta (200):** `id` (pk criado), `aviso` (texto ou `null` — ex.: colaborador sem CPF não sai no AFD; orientação de duplo vínculo).
- **Erros de negócio:** `400 Preencha: nome, crachá, admissão.`; `400 Crachá muito longo (máximo 18 dígitos).`; `409 O crachá N já é de <nome>.`; `400 A data de nascimento não pode ser depois da admissão.`; `409 Este CPF já está cadastrado em: ... marque "Duplo vínculo" com o nº N ...` (com `campo:'duplovinculo'` e `sugestao`); `400 Duplo vínculo exige o CPF da pessoa (é ele que liga os vínculos).`; `400 Escolha o número do vínculo (1 a 9).`; `409 O vínculo N deste CPF já é usado no crachá ... Escolha outro número.`; `400 Escolha: empresa, departamento, centro de custo, cargo, horário, parâmetro.`; `500 Erro ao salvar o colaborador: ...`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/persons" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "nome": "ANA EXEMPLO DA SILVA",
    "cracha": "1051",
    "codfolha": "1051",
    "admissao": "2026-10-01",
    "pis": "",
    "cpf": "000.000.000-00",
    "duplovinculo": false,
    "empresa": 1,
    "departamento": 10,
    "centrocusto": 100,
    "cargo": 15,
    "horario": 1,
    "parametros": 1,
    "calendario": 1,
    "tolatrasos": 1,
    "tolhextra": 1,
    "localizacao": 1,
    "salario": 2500,
    "basemensal": 220,
    "dtnascimento": "1990-05-20",
    "sexo": "F",
    "dddecelular": "11",
    "celular": "900000000",
    "email": "ana@exemplo.com.br",
    "insalubridade": false,
    "periculosidade": false
  }'
```

Resposta (200):

```json
{ "ok": true, "id": 1235, "aviso": null }
```

Erro (409) — CPF já usado em outro cadastro ativo sem marcar duplo vínculo:

```json
{
  "ok": false,
  "error": "Este CPF já está cadastrado em: EMPRESA EXEMPLO LTDA (crachá 1050 – ANA EXEMPLO DA SILVA). Se é a mesma pessoa em outro vínculo, marque \"Duplo vínculo\" com o nº 2 neste cadastro. Marque também \"Duplo vínculo\" em crachá 1050 com o nº 1.",
  "campo": "duplovinculo",
  "sugestao": 2
}
```

Erro (400):

```json
{ "ok": false, "error": "Preencha: nome, crachá, admissão." }
```

### 3.17 `PUT /api/persons/:pk`
- **Descrição:** altera o colaborador. O **horário não é alterado aqui** (é trocado pela Jornada, com vigência — capítulo 7).
- **Quem pode chamar:** site (escopo verificado).
- **Parâmetros de caminho:** `pk` (inteiro).
- **Corpo (JSON):** mesmos campos do POST (horário ignorado).
- **Resposta (200):** `id`, `aviso`.
- **Erros de negócio:** `404 Colaborador não encontrado.`; as mesmas validações do POST (sem exigir horário).

**Exemplo**

```bash
curl -X PUT "http://localhost:3000/api/persons/1235" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "nome": "ANA EXEMPLO DA SILVA",
    "cracha": "1051",
    "codfolha": "1051",
    "admissao": "2026-10-01",
    "cpf": "",
    "empresa": 1,
    "departamento": 10,
    "centrocusto": 100,
    "cargo": 16,
    "parametros": 1,
    "salario": 2800,
    "basemensal": 220,
    "sexo": "F",
    "email": "ana@exemplo.com.br"
  }'
```

Resposta (200) — sem CPF, vem o aviso do AFD:

```json
{ "ok": true, "id": 1235, "aviso": "Colaborador sem CPF: as batidas dele não saem no AFD até o CPF ser informado." }
```

Erro (409):

```json
{ "ok": false, "error": "O crachá 1051 já é de JOÃO EXEMPLO SOUZA." }
```

### 3.18 `GET /api/persons/:pk/image`
- **Descrição:** devolve a foto do rosto cadastrada, convertida/redimensionada.
- **Quem pode chamar:** site (token no cabeçalho; para ``, baixe como blob).
- **Parâmetros de caminho:** `pk`.
- **Query:** `format` (`jpeg` padrão | `png` | `webp`), `w` (largura em px, 32..2048; sem ampliar). **Atenção:** pelo código atual (`Math.max(32, ...)`), quando `w` não é informado a imagem sai com 32 px de largura — informe `w` explicitamente (ex.: `w=480`).
- **Content-Type:** `image/jpeg`, `image/png` ou `image/webp`; `Cache-Control: public, max-age=300`.
- **Erros:** `404` sem corpo quando não há foto.

**Exemplo**

```bash
curl "http://localhost:3000/api/persons/1234/image?format=jpeg&w=320" \
  -H "Authorization: Bearer $TOKEN" \
  -o rosto.jpg
```

Resposta: arquivo `Content-Type: image/jpeg` (ou `image/png` / `image/webp` conforme `format`). Sem foto → `404` sem corpo.

### 3.19 `POST /api/persons/:pk/face`
- **Descrição:** grava a foto e até 16 vetores faciais (128 números cada). Bloqueia rosto muito parecido com o de outra pessoa (distância < 0,30), a não ser que `forcar=true` (gêmeos, confirmado pelo RH).
- **Quem pode chamar:** site.
- **Parâmetros de caminho:** `pk`.
- **Corpo (JSON):** `imageBase64` (string, obrig.; aceita `data:...;base64,`), `descriptors` (array de arrays de 128 números) ou `descriptor` (array de 128), `forcar` (boolean).
- **Resposta (200):** `hasDescriptor` (boolean).
- **Erros de negócio:** `400 imageBase64 obrigatório`; `409` com `duplicado:true`, `parecido:{ pk, nome, similaridade }` e `error: "Este rosto é muito parecido com o de <nome> (NN%) ..."`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/persons/1234/face" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "imageBase64": "data:image/jpeg;base64,/9j/4AAQ...exemplo",
    "descriptors": [[0.0123, -0.0456, 0.0789]],
    "forcar": false
  }'
```

(Cada vetor de `descriptors` precisa ter exatamente 128 números; vetores de outro tamanho são ignorados. Até 16 são gravados.)

Resposta (200):

```json
{ "ok": true, "hasDescriptor": true }
```

Erro (409):

```json
{
  "ok": false,
  "duplicado": true,
  "parecido": { "pk": 987, "nome": "JOÃO EXEMPLO SOUZA", "similaridade": 78 },
  "error": "Este rosto é muito parecido com o de JOÃO EXEMPLO SOUZA (78%): parece a mesma pessoa. Confira se a foto é do colaborador certo. Se forem gêmeos, confirme para salvar mesmo assim."
}
```

### 3.20 `DELETE /api/persons/:pk/face`
- **Descrição:** limpa a foto e os vetores do rosto do colaborador (o registro em `faces` continua, com `img_bs_64` e `face_descriptor` nulos).
- **Quem pode chamar:** site.
- **Resposta (200):** `updated` (linhas afetadas).

**Exemplo**

```bash
curl -X DELETE "http://localhost:3000/api/persons/1234/face" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true, "updated": 1 }
```

### 3.21 `GET /api/persons/search`
- **Descrição:** localiza um colaborador por crachá ou CPF (o CPF casa também o de duplo vínculo).
- **Quem pode chamar:** site (escopo de empresas).
- **Query:** `cracha` (string) e/ou `cpf` (string).
- **Resposta (200):** `pessoa: { pk, nome, cracha, cpf, hasFace }`.
- **Erros de negócio:** `400 informe crachá ou CPF`; `404 não encontrada`.

**Exemplo**

```bash
curl "http://localhost:3000/api/persons/search?cracha=1050" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "pessoa": { "pk": 1234, "nome": "ANA EXEMPLO DA SILVA", "cracha": "1050", "cpf": "00000000000", "hasFace": true }
}
```

Erro (400):

```json
{ "ok": false, "error": "informe crachá ou CPF" }
```

### 3.22 `POST /api/app/faces/authorization`
- **Descrição:** o RH, logado com o usuário do site dentro do app, recebe uma autorização (`grant`, válida por 30 dias) para cadastrar rostos sem internet. Fica registrada (com hash) em `faces_grants_api`, com a base e as empresas liberadas do usuário.
- **Quem pode chamar:** site (Bearer) — não dispositivo.
- **Resposta (200):** `grant` (string `fcg_...`), `expira` (data/hora).
- **Erros de negócio:** `403 Entre com o login do site.`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/app/faces/authorization" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true, "grant": "fcg_...exemplo", "expira": "2026-11-06T13:00:00.000Z" }
```

Erro (403) — chamada com token de aparelho:

```json
{ "ok": false, "error": "Entre com o login do site." }
```

### 3.23 `POST /api/sync/faces/registration`
- **Descrição:** o aparelho envia um rosto cadastrado offline, junto com a autorização do RH. Confere a autorização (mesma base, dentro do prazo, usuário ativo, empresa liberada) e aplica a mesma regra de rosto parecido da rota 3.19.
- **Quem pode chamar:** dispositivo (e site).
- **Corpo (JSON):** `grant` (string), `pk` (int), `imageBase64` (string), `descriptors` (array de vetores; aqui o campo único `descriptor` não é aceito), `forcar` (boolean), `feitoEm` (data/hora do cadastro no aparelho; só registrada em log).
- **Resposta (200):** `hasDescriptor`.
- **Erros de negócio:** `401 Autorização do cadastro offline inválida: entre de novo com internet.` (`erroGrant:true`); `403 Autorização de outra base.`; `401 Autorização vencida: entre de novo com internet.`; `403 Usuário do RH desativado.`; `404 Colaborador não encontrado.`; `403 Colaborador de empresa não liberada para este usuário.`; `409` rosto parecido (como em 3.19); `400 imageBase64 obrigatório`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/sync/faces/registration" \
  -H "Authorization: Device $TOKEN_APARELHO" \
  -H "Content-Type: application/json" \
  -d '{
    "grant": "fcg_...exemplo",
    "pk": 1234,
    "imageBase64": "data:image/jpeg;base64,/9j/4AAQ...exemplo",
    "descriptors": [[0.0123, -0.0456, 0.0789]],
    "forcar": false,
    "feitoEm": "2026-10-07T09:15:00-03:00"
  }'
```

(Vetores de 128 números cada; abreviados aqui.)

Resposta (200):

```json
{ "ok": true, "hasDescriptor": true }
```

Erro (401):

```json
{ "ok": false, "erroGrant": true, "error": "Autorização vencida: entre de novo com internet." }
```

### 3.24 `GET /api/sync/admins`
- **Descrição:** fornece ao aparelho os dados para conferir **offline** a senha dos usuários de RH da base (e dos masters). Não envia a senha nem o hash original: envia um derivado PBKDF2-SHA256 com sal específico do aparelho e do login.
- **Quem pode chamar:** somente dispositivo.
- **Resposta (200):** `items: [{ login, sal, hash, iter }]` (`iter` = 150000).
- **Erros de negócio:** `403 somente aparelho`.

**Exemplo**

```bash
curl "http://localhost:3000/api/sync/admins" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "login": "ana.exemplo", "sal": "c2FsLWV4ZW1wbG8tMTIzNDU2", "hash": "aGFzaC1leGVtcGxvLi4u", "iter": 150000 }
  ]
}
```

Erro (403) — chamada com token de usuário (Bearer):

```json
{ "ok": false, "error": "somente aparelho" }
```

### 3.25 `POST /api/app/cpf`
- **Descrição:** o colaborador digita o CPF no app (espelho/documentos) e recebe seus vínculos ativos, sem foto. O CPF aberto não é devolvido: vai um hash.
- **Quem pode chamar:** dispositivo (e site). Limite: 10 tentativas por minuto.
- **Corpo (JSON):** `cpf` (string).
- **Resposta (200):** `pessoa: { chave ('cpf:<hash>'), nome, cpfHash, vinculos: [{ pk, folha, cracha, empresa, cargo, cnpj, vinculo }] }`.
- **Erros de negócio:** `429 Muitas tentativas. Aguarde um minuto.`; `400 CPF inválido.`; `404 Nenhum colaborador ativo com este CPF.`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/app/cpf" \
  -H "Authorization: Device $TOKEN_APARELHO" \
  -H "Content-Type: application/json" \
  -d '{ "cpf": "000.000.000-00" }'
```

Resposta (200) — com um CPF válido (o fictício acima, de dígitos repetidos, é recusado com 400):

```json
{
  "ok": true,
  "pessoa": {
    "chave": "cpf:3f2a...exemplo",
    "nome": "ANA EXEMPLO DA SILVA",
    "cpfHash": "3f2a...exemplo",
    "vinculos": [
      { "pk": "1234", "folha": "1050", "cracha": "1050", "empresa": "EMPRESA EXEMPLO LTDA", "cargo": "AUXILIAR ADMINISTRATIVO", "cnpj": "00000000000000", "vinculo": null }
    ]
  }
}
```

Erro (404):

```json
{ "ok": false, "error": "Nenhum colaborador ativo com este CPF." }
```

### 3.26 `POST /api/clocking/recognize`
- **Descrição:** reconhecimento facial no servidor. Compara o(s) vetor(es) enviado(s) com todos os rostos cadastrados. Regras: reconhece com distância ≤ 0,32; exige margem para o 2º colocado; `autoConfirm` quando distância ≤ 0,28, sem ambiguidade e com no máximo um vínculo ativo. Duplo vínculo é agrupado por CPF.
- **Quem pode chamar:** site.
- **Corpo (JSON):** `descriptor` (array de 128 números) ou `descriptors` (array de vetores).
- **Resposta (200):** `matched` (boolean), `autoConfirm` (boolean), `best: { pk, nome, cracha, cpf, distance, vinculos:[{ pk, nome, folha, cracha, empresaId, empresa, cargo, cnpj, vinculo }] }`, `second`, `candidates` (até 5). Sem rostos cadastrados: `{ matched:false, candidates:[] }`.
- **Erros de negócio:** `400 descriptor inválido`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/clocking/recognize" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "descriptors": [[-0.0912, 0.1345, "... (128 números)"], [-0.0887, 0.1301, "... (128 números)"]] }'
```

Resposta (200):

```json
{
  "ok": true,
  "matched": true,
  "autoConfirm": true,
  "best": {
    "pk": "123", "nome": "ANA EXEMPLO DA SILVA", "cracha": "1001", "cpf": "00000000000", "distance": 0.2140,
    "vinculos": [
      { "pk": 123, "nome": "ANA EXEMPLO DA SILVA", "folha": "1001", "cracha": "1001", "empresaId": 1,
        "empresa": "EMPRESA EXEMPLO LTDA", "cargo": "AUXILIAR ADMINISTRATIVO", "cnpj": "00000000000000", "vinculo": null }
    ]
  },
  "second": { "pk": "456", "nome": "JOÃO EXEMPLO SOUZA", "cracha": "1002", "cpf": "00000000000", "distance": 0.5873 },
  "candidates": [
    { "pk": "123", "nome": "ANA EXEMPLO DA SILVA", "cracha": "1001", "cpf": "00000000000", "distance": 0.2140 },
    { "pk": "456", "nome": "JOÃO EXEMPLO SOUZA", "cracha": "1002", "cpf": "00000000000", "distance": 0.5873 }
  ]
}
```

Erro (400):

```json
{ "ok": false, "error": "descriptor inválido" }
```

### 3.27 `POST /api/clocking/register`
- **Descrição:** registra uma batida feita pelo navegador (REP-P, coletor `02`). Grava a marcação bruta (`hs_tb_01311`) com NSR do estabelecimento (AFD Portaria 671), importa para as marcações do colaborador e alinha o dia. Batida repetida da mesma pessoa em menos de 60 s não é duplicada.
- **Quem pode chamar:** site.
- **Corpo (JSON):** `pk` (int, obrig.), `source` (string, opcional — fabricante; padrão `WEB-FACE`).
- **Resposta (200):** `ponto` (linha gravada da marcação bruta), `pessoa: { pk, nome }`, `aviso` (ex.: "Batida já registrada há N segundo(s); não foi duplicada.", "Colaborador sem CPF no cadastro: a batida foi gravada, mas não entra no AFD do REP-P.", "Empresa sem CNPJ/CPF no cadastro: ...").
- **Erros de negócio:** `400 pk obrigatório`; `404 não encontrada`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/clocking/register" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "pk": 123, "source": "WEB-FACE" }'
```

Resposta (200):

```json
{
  "ok": true,
  "ponto": {
    "pk_id_tb_01311": 50231, "nm_nsr_tb_01311": "000000102", "nm_ser_tb_01311": "RP00000000000000",
    "nm_pis_tb_01311": null, "cpf": "00000000000", "nm_cpf": "00000000000",
    "dt_marc_tb_01311": "2026-10-01T11:02:00.000Z", "ds_fabr_tb_01311": "WEB-FACE",
    "ds_mode_tb_01311": "Reconhecimento Facial", "dt_grav_tb_01311": "2026-10-01T11:02:00.000Z", "dt_status_import": false
  },
  "pessoa": { "pk": 123, "nome": "ANA EXEMPLO DA SILVA" },
  "aviso": null
}
```

Erro (404):

```json
{ "ok": false, "error": "não encontrada" }
```

### 3.28 `GET /api/clocking/days`
- **Descrição:** últimos dias com batidas/abonos do colaborador, com totais e distribuição nas 4 posições (entrada, saída refeição, volta refeição, saída) pelo horário previsto.
- **Quem pode chamar:** site e dispositivo.
- **Query:** `pk` (int, obrig.), `dias` (int, padrão 8, máx. 30).
- **Resposta (200):** `items: [{ data, dsm (0=dom), qtdMarc, temAbono, virada, previsto:{e1,s1,e2,s2}, slots:[{ key, previsto, hora, dtMarc, id, atraso }], trabalhadoMin, abonoMin, totalMin, baseMin, saldoMin }]` (minutos).
- **Erros de negócio:** `400 pk obrigatório`.

**Exemplo**

```bash
curl "http://localhost:3000/api/clocking/days?pk=123&dias=8" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    {
      "data": "2026-10-01", "dsm": 4, "qtdMarc": 2, "temAbono": false, "virada": false,
      "previsto": { "e1": 480, "s1": 720, "e2": 780, "s2": 1080 },
      "slots": [
        { "key": "e1", "previsto": 480, "hora": 482, "dtMarc": "2026-10-01T11:02:00.000Z", "id": 9001, "atraso": 2 },
        { "key": "s1", "previsto": 720, "hora": 721, "dtMarc": "2026-10-01T15:01:00.000Z", "id": 9002, "atraso": 1 },
        { "key": "e2", "previsto": 780, "hora": null, "dtMarc": null, "id": null, "atraso": null },
        { "key": "s2", "previsto": 1080, "hora": null, "dtMarc": null, "id": null, "atraso": null }
      ],
      "trabalhadoMin": 239, "abonoMin": 0, "totalMin": 239, "baseMin": 480, "saldoMin": -241
    }
  ]
}
```

Erro (400):

```json
{ "ok": false, "error": "pk obrigatório" }
```

### 3.29 `GET /api/clocking/day`
- **Descrição:** batidas e abonos de um dia. Para o **dispositivo**, devolve só batidas reais (tipos `O`, `I`, `Y`, `P`, `>`, `<`, não excluídas) — sem abertura do dia, F.M. ou desconsideradas.
- **Quem pode chamar:** site e dispositivo.
- **Query:** `pk` (int), `data` (AAAA-MM-DD) — ambos obrigatórios.
- **Resposta (200):** `data`, `marks:[{ id, dtMarc, atividade, tipo, justificativa, excluida, virada }]`, `abonos:[{ id, justificativa, dtMarc, totalMin, justificativaNome }]`, `totais`, `virada`, `previsto`, `slots`.
- **Erros de negócio:** `400 pk e data`.

#### Exemplo (app de ponto)

```http
GET /api/clocking/day?pk=123&data=2026-10-01
Authorization: Device dvc_...exemplo
```

```json
{ "ok": true, "data": "2026-10-01",
  "marks": [ { "id": 9001, "dtMarc": "2026-10-01T08:02:00", "atividade": 1, "tipo": "O", "justificativa": null, "excluida": false, "virada": 0 } ],
  "abonos": [], "totais": { "trabalhadoMin": 0, "abonoMin": 0, "totalMin": 0, "baseMin": 480, "saldoMin": -480 },
  "virada": false, "previsto": { "e1": 480, "s1": 720, "e2": 780, "s2": 1080 }, "slots": [ "..." ] }
```

**Exemplo**

```bash
curl "http://localhost:3000/api/clocking/day?pk=123&data=2026-10-01" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "data": "2026-10-01",
  "marks": [
    { "id": 9001, "dtMarc": "2026-10-01T11:02:00.000Z", "atividade": 1, "tipo": "O", "justificativa": null, "excluida": false, "virada": 0 }
  ],
  "abonos": [],
  "totais": { "trabalhadoMin": 0, "abonoMin": 0, "totalMin": 0, "baseMin": 480, "saldoMin": -480 },
  "virada": false,
  "previsto": { "e1": 480, "s1": 720, "e2": 780, "s2": 1080 },
  "slots": [
    { "key": "e1", "previsto": 480, "hora": 482, "dtMarc": "2026-10-01T11:02:00.000Z", "id": 9001, "atraso": 2 },
    { "key": "s1", "previsto": 720, "hora": null, "dtMarc": null, "id": null, "atraso": null }
  ]
}
```

Erro (400):

```json
{ "ok": false, "error": "pk e data" }
```

### 3.30 `GET /api/clocking/period`
- **Descrição:** um registro por dia do período (inclusive dias sem batida), com totais do período.
- **Quem pode chamar:** site e dispositivo.
- **Query:** `pk` (int), `ini` e `fim` (AAAA-MM-DD) — obrigatórios.
- **Resposta (200):** `periodo:{ ini, fim }`, `dias:[...]` (mesmo formato de 3.28), `totais:{ trabalhadoMin, abonoMin, totalMin, saldoMin }`.
- **Erros de negócio:** `400 pk, ini e fim`.

**Exemplo**

```bash
curl "http://localhost:3000/api/clocking/period?pk=123&ini=2026-10-01&fim=2026-10-07" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "periodo": { "ini": "2026-10-01", "fim": "2026-10-07" },
  "dias": [
    {
      "data": "2026-10-01", "dsm": 4, "qtdMarc": 4, "temAbono": false, "virada": false,
      "previsto": { "e1": 480, "s1": 720, "e2": 780, "s2": 1080 },
      "slots": [{ "key": "e1", "previsto": 480, "hora": 482, "dtMarc": "2026-10-01T11:02:00.000Z", "id": 9001, "atraso": 2 }],
      "trabalhadoMin": 478, "abonoMin": 0, "totalMin": 478, "baseMin": 480, "saldoMin": -2
    }
  ],
  "totais": { "trabalhadoMin": 478, "abonoMin": 0, "totalMin": 478, "saldoMin": -2882 }
}
```

Erro (400):

```json
{ "ok": false, "error": "pk, ini e fim" }
```

### 3.31 `POST /api/clocking/punch`
- **Descrição:** inclui uma marcação manual (tipo `I`, série `WEB`) diretamente nas marcações do colaborador. Para tratamento completo use o capítulo 8.
- **Quem pode chamar:** site.
- **Corpo (JSON):** `pk` (int), `data` (AAAA-MM-DD), `hora` (HH:MM) — obrigatórios; `atividade` (int, padrão 1); `virada` (boolean).
- **Resposta (200):** `{ ok:true }`.
- **Erros de negócio:** `400 pk, data e hora`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/clocking/punch" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "pk": 123, "data": "2026-10-01", "hora": "13:00", "atividade": 1, "virada": false }'
```

Resposta (200):

```json
{ "ok": true }
```

Erro (400):

```json
{ "ok": false, "error": "pk, data e hora" }
```

### 3.32 `DELETE /api/clocking/punch/:id`
- **Descrição:** apaga a marcação.
- **Quem pode chamar:** site.
- **Parâmetros de caminho:** `id` (inteiro).
- **Resposta (200):** `{ ok:true }`.

**Exemplo**

```bash
curl -X DELETE "http://localhost:3000/api/clocking/punch/9003" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true }
```

### 3.33 `PUT /api/clocking/punch/:id/rollover`
- **Descrição:** liga/desliga a indicação de virada de dia na marcação.
- **Quem pode chamar:** site.
- **Parâmetros de caminho:** `id`.
- **Corpo (JSON):** `virada` (boolean).
- **Resposta (200):** `{ ok:true }`.

**Exemplo**

```bash
curl -X PUT "http://localhost:3000/api/clocking/punch/9003/rollover" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "virada": true }'
```

Resposta (200):

```json
{ "ok": true }
```

### 3.34 `POST /api/clocking/allowance`
- **Descrição:** inclui abono em minutos num dia.
- **Quem pode chamar:** site.
- **Corpo (JSON):** `pk` (int), `data` (AAAA-MM-DD), `totalMin` (int) — obrigatórios; `justificativa` (id, opcional).
- **Resposta (200):** `{ ok:true }`.
- **Erros de negócio:** `400 pk, data e totalMin`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/clocking/allowance" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "pk": 123, "data": "2026-10-01", "totalMin": 60, "justificativa": 4 }'
```

Resposta (200):

```json
{ "ok": true }
```

Erro (400):

```json
{ "ok": false, "error": "pk, data e totalMin" }
```

### 3.35 `DELETE /api/clocking/allowance`
- **Descrição:** apaga o abono do colaborador naquele dia com aquele total.
- **Quem pode chamar:** site.
- **Query:** `pk` (int), `data` (AAAA-MM-DD), `total` (int, minutos).
- **Resposta (200):** `{ ok:true }`.

**Exemplo**

```bash
curl -X DELETE "http://localhost:3000/api/clocking/allowance?pk=123&data=2026-10-01&total=60" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true }
```

### 3.36 `GET /api/closure/employees`
- **Descrição:** lista simples de colaboradores ativos (para telas de fechamento).
- **Quem pode chamar:** site.
- **Resposta (200):** `items:[{ pk, nome, cracha, folha }]`.

**Exemplo**

```bash
curl "http://localhost:3000/api/closure/employees" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "pk": 123, "nome": "ANA EXEMPLO DA SILVA", "cracha": "1001", "folha": "1001" },
    { "pk": 456, "nome": "JOÃO EXEMPLO SOUZA", "cracha": "1002", "folha": "1002" }
  ]
}
```

### 3.37 `GET /api/sync/faces`
- **Descrição:** rostos para o reconhecimento **offline** no app. Cada item corresponde a um rosto com vetor e foto; desligados sem outro vínculo ativo ficam de fora. O CPF não vai aberto: `grupo` (junta vínculos da mesma pessoa) e `cpfHash` são hashes SHA-256.
- **Quem pode chamar:** dispositivo (e site).
- **Query:** `desde` (data/hora, opcional — só rostos cadastrados/alterados a partir dela).
- **Resposta (200):** `items:[{ pk, nome, cracha, folha, imagem (base64), descriptor (JSON dos vetores), base (nº de amostras do cadastro), grupo, cpfHash, empresa, duplo, vinculos:[{ pk, folha, cracha, empresa, cargo, cnpj, vinculo }] }]`.

**Exemplo**

```bash
curl "http://localhost:3000/api/sync/faces?desde=2026-09-30T00:00:00" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    {
      "pk": "123", "nome": "ANA EXEMPLO DA SILVA", "cracha": "1001", "folha": "1001",
      "imagem": "data:image/jpeg;base64,/9j/4AAQ...exemplo",
      "descriptor": "[[-0.0912,0.1345,\"... (128 números)\"]]",
      "base": 1,
      "grupo": null,
      "cpfHash": "3f9a...exemplo",
      "empresa": "EMPRESA EXEMPLO LTDA",
      "duplo": false,
      "vinculos": [
        { "pk": "123", "folha": "1001", "cracha": "1001", "empresa": "EMPRESA EXEMPLO LTDA",
          "cargo": "AUXILIAR ADMINISTRATIVO", "cnpj": "00000000000000", "vinculo": null }
      ]
    }
  ]
}
```

### 3.38 `POST /api/sync/faces`
- **Descrição:** igual ao GET, sem filtro `desde` (todos os rostos).
- **Quem pode chamar:** dispositivo (e site).
- **Resposta (200):** `items` (mesmo formato de 3.37).

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/sync/faces" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    {
      "pk": "123", "nome": "ANA EXEMPLO DA SILVA", "cracha": "1001", "folha": "1001",
      "imagem": "data:image/jpeg;base64,/9j/4AAQ...exemplo",
      "descriptor": "[[-0.0912,0.1345,\"... (128 números)\"]]",
      "base": 1, "grupo": null, "cpfHash": "3f9a...exemplo",
      "empresa": "EMPRESA EXEMPLO LTDA", "duplo": false,
      "vinculos": [{ "pk": "123", "folha": "1001", "cracha": "1001", "empresa": "EMPRESA EXEMPLO LTDA",
                     "cargo": "AUXILIAR ADMINISTRATIVO", "cnpj": "00000000000000", "vinculo": null }]
    }
  ]
}
```

### 3.39 `POST /api/sync/faces/sample`
- **Descrição:** aprendizado do cadastro facial: o app envia o vetor de uma batida confiável. Só é gravado se estiver perto das amostras do cadastro (≤ 0,30), longe de todas as outras pessoas (≥ 0,40) e não repetir outra amostra (≥ 0,05). As amostras do cadastro são fixas; ficam as 20 aprendidas mais recentes.
- **Quem pode chamar:** dispositivo (e site).
- **Corpo (JSON):** `pk` (int), `descriptor` (array de 128 números).
- **Resposta (200):** `gravado` (boolean) e, se gravado, `amostras`, `cadastro`, `aprendidas`; se não, `motivo` (`amostra inválida`, `sem face cadastrada`, `longe das amostras do cadastro`, `amostra repetida`, `parece com outra pessoa`).
- **Erros de negócio:** `400 amostra inválida` (sem `pk`).

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/sync/faces/sample" \
  -H "Authorization: Device $TOKEN_APARELHO" \
  -H "Content-Type: application/json" \
  -d '{ "pk": 123, "descriptor": [0.0123, -0.0456, "... (128 números)"] }'
```

Resposta (200) — amostra gravada:

```json
{ "ok": true, "gravado": true, "amostras": 4, "cadastro": 3, "aprendidas": 1 }
```

Resposta (200) — amostra recusada:

```json
{ "ok": true, "gravado": false, "motivo": "parece com outra pessoa" }
```

Erro (400):

```json
{ "ok": false, "error": "amostra inválida" }
```

### 3.40 `POST /api/sync/punches`
- **Descrição:** o app envia um lote de batidas (feitas online ou offline). Cada batida é registrada como REP-P coletor `01` (aplicativo), com identificador único `APK:<idLocal>` para não duplicar em reenvio. Batida que chega 3+ minutos depois do horário é marcada como off-line (se o app não informar). Localização GPS opcional é gravada em `loc_batidas_api`. Cada ponto é processado em transação própria: um erro não impede os demais.
- **Quem pode chamar:** dispositivo (e site).
- **Corpo (JSON):** `pontos: [{ idLocal (string, obrig.), pk (int), dtMarc (data/hora ISO; com fuso é convertida para horário de Brasília), offline (boolean, opcional), geo: { lat, lng, precisao } (opcional) }]`.
- **Resposta (200):** `aceitos: { <idLocal>: <NSR> }`, `duplicados: [idLocal...]` (já recebidos antes; também aparecem em `aceitos`), `rejeitados: { <idLocal>: <motivo> }` (ex.: `colaborador não encontrado`).

#### Exemplo

```http
POST /api/sync/punches
Authorization: Device dvc_...exemplo
Content-Type: application/json

{ "pontos": [
  { "idLocal": "a1b2c3", "pk": 123, "dtMarc": "2026-10-01T11:02:15.000Z", "offline": true,
    "geo": { "lat": -23.0, "lng": -46.0, "precisao": 12 } },
  { "idLocal": "d4e5f6", "pk": 999999, "dtMarc": "2026-10-01T11:05:00.000Z" }
] }
```

```json
{ "ok": true, "aceitos": { "a1b2c3": "000000101" }, "duplicados": [],
  "rejeitados": { "d4e5f6": "colaborador não encontrado" } }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/sync/punches" \
  -H "Authorization: Device $TOKEN_APARELHO" \
  -H "Content-Type: application/json" \
  -d '{ "pontos": [
        { "idLocal": "a1b2c3", "pk": 123, "dtMarc": "2026-10-01T11:02:15.000Z", "offline": true,
          "geo": { "lat": -23.0, "lng": -46.0, "precisao": 12 } },
        { "idLocal": "d4e5f6", "pk": 999999, "dtMarc": "2026-10-01T11:05:00.000Z" }
      ] }'
```

Resposta (200):

```json
{
  "ok": true,
  "aceitos": { "a1b2c3": "000000101" },
  "duplicados": [],
  "rejeitados": { "d4e5f6": "colaborador não encontrado" }
}
```

### 3.41 `GET /api/users`
- **Descrição:** lista todos os usuários da API com as empresas liberadas na base de cada um.
- **Quem pode chamar:** site, somente master.
- **Resposta (200):** `items:[{ PK_ID_USUARIO, DS_LOGIN, DS_TENANT, CK_ATIVO, MASTER, DT_CRIACAO, DT_ULTIMO_LOGIN, EMPRESAS:[ids] }]`, `bases:[{ id, label }]`.
- **Erros de negócio:** `403 Somente o usuário master pode fazer isso.`

**Exemplo**

```bash
curl "http://localhost:3000/api/users" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "PK_ID_USUARIO": 7, "DS_LOGIN": "ana.exemplo", "DS_TENANT": "cliente_exemplo", "CK_ATIVO": true, "MASTER": false,
      "DT_CRIACAO": "2026-09-01T12:00:00.000Z", "DT_ULTIMO_LOGIN": "2026-10-01T11:30:00.000Z", "EMPRESAS": [1, 3] }
  ],
  "bases": [{ "id": "cliente_exemplo", "label": "EMPRESA EXEMPLO LTDA" }]
}
```

Erro (403):

```json
{ "ok": false, "error": "Somente o usuário master pode fazer isso." }
```

### 3.42 `POST /api/users`
- **Descrição:** cria usuário. Sem senha no corpo, gera uma aleatória (12 caracteres) e a devolve uma única vez.
- **Quem pode chamar:** site, somente master.
- **Corpo (JSON):** `login` (string; 3–100 de `a-z 0-9 . _ -`; gravado em minúsculas), `tenant` (string, base), `senha` (string opcional; 8+ com letras e números), `master` (boolean), `empresas` (array de ids — ignorado se master).
- **Resposta (200):** `id`, `login`, `senha` (gerada, ou `null` se digitada), `digitada` (boolean), `empresas` (quantidade liberada).
- **Erros de negócio:** `400 A senha precisa de pelo menos 8 caracteres, com letras e números.`; `400 Essa senha é a padrão e não pode ser usada.`; `400 Login inválido: use de 3 a 100 letras minúsculas, números, ponto, hífen ou sublinhado.`; `400 Escolha a base do usuário.`; `409 Esse login já existe.`; `403` não master.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/users" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "login": "ana.exemplo", "tenant": "cliente_exemplo", "master": false, "empresas": [1, 3] }'
```

Resposta (200) — senha gerada pela API (mostrada uma única vez):

```json
{ "ok": true, "id": 7, "login": "ana.exemplo", "senha": "SuaSenha123", "digitada": false, "empresas": 2 }
```

Erro (409):

```json
{ "ok": false, "error": "Esse login já existe." }
```

### 3.43 `PUT /api/users/:id`
- **Descrição:** altera base, condição de master e empresas liberadas; revoga todas as sessões do usuário para valer na hora.
- **Quem pode chamar:** site, somente master.
- **Parâmetros de caminho:** `id` (inteiro).
- **Corpo (JSON):** `tenant` (string, opcional), `master` (boolean, opcional), `empresas` (array de ids; vazio = todas).
- **Resposta (200):** `mensagem` (ex.: "Acesso liberado a N empresa(s) da base.", "Acesso a todas as empresas da base.", "Usuário é master: acessa todas as bases e empresas.").
- **Erros de negócio:** `404 Usuário não encontrado.`; `400 Base inválida.`; `400 O usuário admin é o master de todas as bases e não pode perder esse acesso.`

**Exemplo**

```bash
curl -X PUT "http://localhost:3000/api/users/7" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "tenant": "cliente_exemplo", "master": false, "empresas": [1, 3] }'
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Acesso liberado a 2 empresa(s) da base." }
```

Erro (404):

```json
{ "ok": false, "error": "Usuário não encontrado." }
```

### 3.44 `POST /api/users/:id/new-password`
- **Descrição:** o master redefine a senha de um usuário (digitada ou gerada) e encerra as sessões dele.
- **Quem pode chamar:** site, somente master.
- **Parâmetros de caminho:** `id`.
- **Corpo (JSON):** `senha` (string, opcional).
- **Resposta (200):** `senha` (gerada, ou `null`), `digitada` (boolean).
- **Erros de negócio:** `400 A senha precisa de pelo menos 8 caracteres, com letras e números.`; `400 Essa senha é a padrão e não pode ser usada.`; `404 não encontrado`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/users/7/new-password" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "senha": "SuaSenha123" }'
```

Resposta (200):

```json
{ "ok": true, "senha": null, "digitada": true }
```

Erro (400):

```json
{ "ok": false, "error": "A senha precisa de pelo menos 8 caracteres, com letras e números." }
```

### 3.45 `DELETE /api/users/:id`
- **Descrição:** desativa (não apaga) o usuário e encerra as sessões dele.
- **Quem pode chamar:** site, somente master.
- **Resposta (200):** `{ ok:true }`.
- **Erros de negócio:** `400 O usuário admin (master) não pode ser desativado.`

**Exemplo**

```bash
curl -X DELETE "http://localhost:3000/api/users/7" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true }
```

Erro (400):

```json
{ "ok": false, "error": "O usuário admin (master) não pode ser desativado." }
```

### 3.46 `GET /api/devices`
- **Descrição:** lista os aparelhos do app de ponto. Master vê todos; os demais só os da própria base.
- **Quem pode chamar:** site.
- **Resposta (200):** `items:[{ PK_ID_DISPOSITIVO, DS_NOME, DS_TENANT, DS_LOCAL, CK_ATIVO, DT_CRIACAO, DT_ULTIMO_USO }]`.

**Exemplo**

```bash
curl "http://localhost:3000/api/devices" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "PK_ID_DISPOSITIVO": 3, "DS_NOME": "TABLET RECEPÇÃO", "DS_TENANT": "cliente_exemplo", "DS_LOCAL": "Portaria",
      "CK_ATIVO": true, "DT_CRIACAO": "2026-09-01T12:00:00.000Z", "DT_ULTIMO_USO": "2026-10-01T11:02:15.000Z" }
  ]
}
```

### 3.47 `POST /api/devices`
- **Descrição:** cadastra um aparelho e gera o token de dispositivo. O QR leva o endereço da API (nunca `localhost`) e o token.
- **Quem pode chamar:** site (não master cria só na própria base).
- **Corpo (JSON):** `nome` (string, obrig., até 100), `local` (string, opcional), `tenant` (string — só considerado para master).
- **Resposta (200):** `id`, `nome`, `tenant`, `local`, `qr: { v:1, base:<URL da API>, deviceToken:'dvc_...' }`.
- **Erros de negócio:** `400 nome obrigatório`; `400 base inválida`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/devices" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "nome": "TABLET RECEPÇÃO", "local": "Portaria", "tenant": "cliente_exemplo" }'
```

Resposta (200):

```json
{
  "ok": true,
  "id": 3,
  "nome": "TABLET RECEPÇÃO",
  "tenant": "cliente_exemplo",
  "local": "Portaria",
  "qr": { "v": 1, "base": "https://ponto.exemplo.com.br", "deviceToken": "dvc_...exemplo" }
}
```

Erro (400):

```json
{ "ok": false, "error": "nome obrigatório" }
```

### 3.48 `DELETE /api/devices/:id`
- **Descrição:** desativa o aparelho (o token deixa de funcionar).
- **Quem pode chamar:** site (master: qualquer; demais: só da própria base).
- **Resposta (200):** `{ ok:true }`.
- **Erros de negócio:** `404 não encontrado`.

**Exemplo**

```bash
curl -X DELETE "http://localhost:3000/api/devices/3" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true }
```

Erro (404):

```json
{ "ok": false, "error": "não encontrado" }
```

### 3.49 `POST /api/devices/:id/qr`
- **Descrição:** reemite o conteúdo do QR de um aparelho já cadastrado.
- **Quem pode chamar:** site (mesma regra de base).
- **Resposta (200):** `qr: { v:1, base, deviceToken }`.
- **Erros de negócio:** `404 não encontrado`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/devices/3/qr" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true, "qr": { "v": 1, "base": "https://ponto.exemplo.com.br", "deviceToken": "dvc_...exemplo" } }
```

Erro (404):

```json
{ "ok": false, "error": "não encontrado" }
```

### 3.50 `GET /api/app/time-calculation`
- **Descrição:** apuração do ponto para o app (somente leitura) — o mesmo resultado da manutenção do ponto na web: batidas, eventos por dia, abonos, status do dia, férias/afastamentos/atestados do período e banco de horas. Períodos navegáveis: índice 0 = período aberto (atual) e depois os períodos do histórico de fechamento (`hs_tb_01900`), do mais recente ao mais antigo.
- **Quem pode chamar:** dispositivo e site.
- **Query:** `pk` (int, obrig.), `idx` (int; 0 = atual), `desloc` (int negativo; compatibilidade com versões antigas: -1 = anterior).
- **Resposta (200):** o objeto da grade de apuração (`colaborador`, `periodo:{ ini, fim }`, dias e totais — mesma estrutura usada pelo tratamento, sem a lista `atividades`), mais `situacoes:[{ tipo, inicio, fim, motivo, obs }]`, `bh:{ anterior, credito, debito, saldo }` (minutos; `null` sem banco de horas), `origemPeriodo` (`aberto` | `historico`), `indice`, `periodos:[{ ini, fim, origem }]`, `periodosHistorico` (quantidade).
- **Erros de negócio:** `400 pk obrigatório`; `400` para erros de validação da apuração.

**Exemplo**

```bash
curl "http://localhost:3000/api/app/time-calculation?pk=123&idx=0" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "periodo": { "ini": "2026-10-01", "fim": "2026-10-31" },
  "motorDisponivel": true,
  "jaFechado": false,
  "colaborador": {
    "pk": 123, "nome": "ANA EXEMPLO DA SILVA", "cracha": "1001", "folha": "1001",
    "empresa": "EMPRESA EXEMPLO LTDA", "empresaId": 1, "desligado": false,
    "periodoEmpresa": { "ini": "2026-10-01", "fim": "2026-10-31" }, "admissao": "2024-03-01"
  },
  "colunas": ["Normais", "Extras 50%"],
  "totais": ["08:00", null],
  "outrosTotais": [],
  "dias": [
    {
      "data": "2026-10-01", "diaSemana": "Quinta-Feira", "dsm": 4, "status": "ok", "jornada": "08:00 - 18:00",
      "horario": 1, "atividade": 1, "atividadeNome": "Dia normal", "parametro": 1, "parametroId": 1,
      "marcas": [
        { "id": 9001, "hora": "08:02", "tipo": "O", "deslocamento": 0, "relogio": "RP00000000000000",
          "local": { "lat": -23.0, "lng": -46.0, "precisao": 12 } }
      ],
      "eventos": ["08:00", null],
      "outros": [],
      "eventosDia": [{ "id": 1, "codigo": 1, "descricao": "Normais", "minutos": 480, "total": "08:00", "origem": "calculo" }],
      "abono": null
    }
  ],
  "situacoes": [{ "tipo": "F", "inicio": "2026-10-20", "fim": "2026-10-29", "motivo": "FÉRIAS", "obs": null }],
  "bh": { "anterior": 120, "credito": 30, "debito": 0, "saldo": 150 },
  "origemPeriodo": "aberto",
  "indice": 0,
  "periodos": [
    { "ini": "2026-10-01", "fim": "2026-10-31", "origem": "aberto" },
    { "ini": "2026-09-01", "fim": "2026-09-30", "origem": "historico" }
  ],
  "periodosHistorico": 1
}
```

Erro (400):

```json
{ "ok": false, "error": "pk obrigatório" }
```

### 3.51 `GET /api/app/time-calculation/pdf`
- **Descrição:** PDF do espelho de ponto do mesmo período da tela, para o app abrir/salvar/compartilhar. O arquivo vem **em base64 dentro do JSON**.
- **Quem pode chamar:** dispositivo e site.
- **Query:** `pk` (int, obrig.), `idx` / `desloc` (como em 3.50).
- **Resposta (200):** `nome` (ex.: `Espelho_FULANO_2026-09-01_a_2026-09-30.pdf`), `pdfBase64` (conteúdo `application/pdf` em base64). O `Content-Type` da resposta HTTP é JSON.
- **Erros de negócio:** `400 pk obrigatório`.

**Exemplo**

```bash
curl "http://localhost:3000/api/app/time-calculation/pdf?pk=123&idx=1" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "nome": "Espelho_ANA_2026-09-01_a_2026-09-30.pdf",
  "pdfBase64": "JVBERi0xLjQKJ...exemplo"
}
```

Erro (400):

```json
{ "ok": false, "error": "pk obrigatório" }
```

### 3.52 Tabelas do banco usadas

- Schema master: `usuarios_api`, `sessoes_api`, `dispositivos_api`, `usuarios_empresas_api`, `tenants_api`, `faces_grants_api`.
- Schema do cliente: `hs_tb_01170` (colaboradores), `hs_tb_01175` (documentos/contato), `hs_tb_01050` (empresas), `hs_tb_01060` (departamentos), `hs_tb_01150` (centros de custo), `hs_tb_01160` (cargos), `hs_tb_01140` (horários), `hs_tb_01120` (parâmetros), `hs_tb_01130` (calendários), `hs_tb_01090` (tolerância de atrasos), `hs_tb_01080` (tolerância de hora extra), `hs_tb_01400` (localizações), `hs_tb_01180` (justificativas), `hs_tb_01010`, `hs_tb_01011`, `hs_tb_01020` (tabelas de apoio de UF/nacionalidade/cidade), `faces`, `hs_tb_01310` (marcações), `hs_tb_01311` (marcações brutas), `hs_tb_01321` (abonos), `hs_tb_01171` (situações: férias/afastamentos), `hs_tb_01900` (histórico de fechamento), `loc_batidas_api` (GPS das batidas do app).
- Usadas pela gravação da batida (`routes/batida.js` / `routes/afd-repp.js`): `afd_repp_api`, `afd_config_api`.
- Rotinas do banco chamadas: `calculo_010` (importa batidas brutas), `calculo_001` (alinha o dia), `relatorio_espelho_ponto_retorna_bancohoras` (banco de horas do espelho, executada em transação desfeita).

### 3.53 Jobs automáticos

- **Limpeza de sessões** (`limparSessoes`): executa 5 s após a subida do servidor e depois **a cada 60 minutos** (`CLEANUP_MS`). Apaga de `sessoes_api` as sessões com refresh vencido e as inativas sem uso há mais de 7 dias.
- Na subida (`garantirTabelas`): cria as tabelas do schema master se faltarem e garante o usuário `admin` como master (a senha inicial nunca é fixa no código).

---

## 4. Bases / clientes (routes/bases.js)

Administração das bases de clientes (tenants). Cada base é um schema PostgreSQL próprio, registrado na tabela `tenants_api` do schema master. **Todas as rotas deste módulo exigem o usuário master** (middleware `soMaster`; caso contrário a resposta é `403` com `{ ok:false, error:'Somente o usuário master pode fazer isso.' }`). Só aceitam token de usuário do site (`Authorization: Bearer <token>`); aparelhos (`Device`) não têm acesso.

A criação de uma base nova roda em segundo plano: o `POST` devolve um "job" e o progresso é consultado em `GET /api/admin/tenants/job/:id`. Há dois modos de criação:

1. **Base nova a partir do modelo** (padrão): copia a estrutura completa do schema modelo (tabelas, constraints, funções e procedures, via `pg_dump -s` + `psql`), copia os cadastros de configuração (eventos, parâmetros, tabelas de HE, horários, calendários, justificativas, cidades/UF, permissões...) e, opcionalmente, cria dados de exemplo (1 empresa, 2 departamentos, 1 centro de custo, 3 colaboradores fictícios e batidas dos últimos 7 dias com uma falta de marcação, um atraso e uma hora extra, já calculadas pelas procedures originais). Não copia pessoas, marcações, cálculos, logs, credenciais, equipamentos nem as tabelas próprias do app/web (ARP do REP-P, documentos, locais, cercas, mensagens).
2. **Importação completa do Saturno** (quando `origem` é informado): cria a mesma estrutura e carrega **todos** os dados do banco do Saturno escolhido (SQL Server, lido somente por meio do script `importacao/saturno.py`), tabela por tabela, com `\copy`; depois ajusta as sequências.

Se qualquer etapa falhar, o schema criado é removido e o registro em `tenants_api` é apagado.

### 4.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| GET | `/api/admin/tenants` | Lista as bases cadastradas e informa qual é a base modelo |
| GET | `/api/admin/tenants/count` | Monitor: colaboradores, empresas, usuários, aparelhos e última batida por base |
| GET | `/api/admin/tenants/job/:id` | Progresso de uma criação de base em andamento |
| GET | `/api/admin/tenants/:id/companies` | Empresas de uma base (para liberar empresas por usuário) |
| POST | `/api/admin/tenants` | Cria uma base nova (a partir do modelo ou importando o Saturno) |

### 4.1 `GET /api/admin/tenants`
- **Descrição:** lista as bases conhecidas pelo servidor (as fixas da configuração do servidor e as criadas por esta tela, registradas em `tenants_api`).
- **Quem pode chamar:** site (Bearer) — somente master.
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, modelo, items }` — `modelo` (string) é o identificador da base modelo (definido pela variável de ambiente `PG_TENANT_MODELO`); `items` é a lista de bases retornada pelo carregador de tenants (identificador, nome e dados de schema de cada base).
- **Erros de negócio:** `403` 'Somente o usuário master pode fazer isso.'

**Exemplo**

```bash
curl "http://localhost:3000/api/admin/tenants" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "modelo": "modelo_exemplo",
  "items": [
    { "id": "modelo_exemplo", "label": "BASE MODELO", "database": "projecterp_exemplo", "schema": "projecterp_modelo", "fixo": true },
    { "id": "cliente_exemplo", "label": "CLIENTE EXEMPLO LTDA", "database": "projecterp_exemplo", "schema": "projecterp_cliente_exemplo", "fixo": false }
  ]
}
```

Erro (403):

```json
{ "ok": false, "error": "Somente o usuário master pode fazer isso." }
```

### 4.2 `GET /api/admin/tenants/count`
- **Descrição:** monitor geral. Para cada base: usuários ativos do site e aparelhos ativos (contados no schema master) e, no schema da base, colaboradores ativos, desligados, ativos com foto cadastrada (reconhecimento facial), empresas não excluídas e data/hora da última batida importada.
- **Quem pode chamar:** site (Bearer) — somente master.
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items, total }`
  - `items[]`: `id` (string, base), `usuarios` (int), `dispositivos` (int), `ativos` (int), `desligados` (int), `com_foto` (int), `empresas` (int), `ultimo_ponto` (timestamp ou null) e, se a consulta naquela base falhar, `erro` (string com a mensagem; os demais campos da base ficam ausentes).
  - `total` (int): soma dos colaboradores ativos de todas as bases.
- **Erros de negócio:** `403` 'Somente o usuário master pode fazer isso.' Erro em uma base não derruba a resposta (vai no campo `erro` do item). Não há tratamento explícito para falha nas consultas ao schema master.

**Exemplo**

```bash
curl "http://localhost:3000/api/admin/tenants/count" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "id": "cliente_exemplo", "usuarios": 3, "dispositivos": 2, "ativos": 120, "desligados": 15, "com_foto": 98, "empresas": 2, "ultimo_ponto": "2026-10-07T08:02:00.000Z" },
    { "id": "outra_base_exemplo", "usuarios": 1, "dispositivos": 0, "erro": "relation \"hs_tb_01170\" does not exist" }
  ],
  "total": 120
}
```

### 4.3 `GET /api/admin/tenants/job/:id`
- **Descrição:** situação de um processo de criação de base iniciado por `POST /api/admin/tenants`. Os processos ficam apenas em memória: somem se o servidor reiniciar.
- **Quem pode chamar:** site (Bearer) — somente master.
- **Parâmetros de caminho:** `id` (string) — identificador do job devolvido pelo `POST`.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, job }`, com `job`:
  - `id` (string), `base` (string, identificador da base), `schema` (string), `origem` (string ou null — banco do Saturno, na importação completa);
  - `status` (string): `'rodando'`, `'ok'` ou `'erro'`;
  - `etapa` (string): texto da etapa atual (ou a mensagem de erro, se `status = 'erro'`; `'Base criada.'` ao terminar);
  - `passos[]`: `{ t, em }` — texto do passo e milissegundos desde o início;
  - `inicio` (number, epoch em ms);
  - `avisos[]` (opcional): falhas no cálculo das batidas de exemplo por colaborador (não impedem a criação).
- **Erros de negócio:** `404` 'Processo não encontrado (o servidor pode ter reiniciado).'; `403` 'Somente o usuário master pode fazer isso.'

**Exemplo**

```bash
curl "http://localhost:3000/api/admin/tenants/job/mg1a2b3c" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "job": {
    "id": "mg1a2b3c",
    "base": "cliente_exemplo",
    "schema": "projecterp_cliente_exemplo",
    "origem": null,
    "status": "ok",
    "etapa": "Base criada.",
    "passos": [
      { "t": "Copiando a estrutura da base modelo (tabelas, funções e procedures)…", "em": 12 },
      { "t": "Base \"CLIENTE EXEMPLO LTDA\" pronta no schema projecterp_cliente_exemplo.", "em": 48210 }
    ],
    "inicio": 1791370000000
  }
}
```

Erro (404):

```json
{ "ok": false, "error": "Processo não encontrado (o servidor pode ter reiniciado)." }
```

### 4.4 `GET /api/admin/tenants/:id/companies`
- **Descrição:** empresas não excluídas de uma base, ordenadas pelo código. Usada para liberar empresas a um usuário.
- **Quem pode chamar:** site (Bearer) — somente master.
- **Parâmetros de caminho:** `id` (string) — identificador da base.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items }` — `items[]`: `id` (pk da empresa), `codigo` (código da empresa), `nome` (razão social).
- **Erros de negócio:** `404` 'Base não encontrada.'; `403` 'Somente o usuário master pode fazer isso.'; `500` com `e.message`.

**Exemplo**

```bash
curl "http://localhost:3000/api/admin/tenants/cliente_exemplo/companies" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "id": 1, "codigo": 1, "nome": "EMPRESA EXEMPLO LTDA" },
    { "id": 2, "codigo": 2, "nome": "EMPRESA EXEMPLO FILIAL LTDA" }
  ]
}
```

Erro (404):

```json
{ "ok": false, "error": "Base não encontrada." }
```

### 4.5 `POST /api/admin/tenants`
- **Descrição:** cria uma base nova para um cliente. Valida os dados, responde imediatamente com o job e continua em segundo plano. Só um processo de criação pode rodar por vez.
- **Quem pode chamar:** site (Bearer) — somente master.
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `id` (string, obrigatório) — identificador da base: 3 a 30 caracteres, começando com letra, só `a-z`, `0-9` e `_` (convertido para minúsculas).
  - `label` (string, obrigatório) — nome do cliente (até 100 caracteres).
  - `schema` (string, opcional) — nome do schema; padrão `projecterp_<id>`. Mesmas regras do `id`.
  - `origem` (string, opcional) — nome do banco do Saturno para a **importação completa** (letras, números, `_` e `-`, até 100). Quando informado, a base recebe todos os dados desse banco em vez da configuração do modelo e dos dados de exemplo.
  - `servidor` (string, opcional) — servidor SQL Server de onde ler o Saturno (nome, IP, `SERVIDOR\INSTANCIA`, porta com vírgula; até 120 caracteres). Sem ele, usa o padrão do servidor da API.
  - `exemplo` (boolean, opcional, padrão `true`) — cria os dados de exemplo; ignorado quando há `origem`.
- **Resposta (200):** `{ ok:true, job }` — mesmo formato de `GET /api/admin/tenants/job/:id`, com `status:'rodando'` e `etapa:'Iniciando…'`.
- **Erros de negócio:**
  - `400` 'Banco de origem inválido.'
  - `400` 'Nome de servidor inválido.'
  - `400` 'Identificador inválido: 3 a 30 caracteres, começando com letra (a-z, 0-9, _).'
  - `400` 'Nome de schema inválido: 3 a 30 caracteres, começando com letra (a-z, 0-9, _).'
  - `400` 'Informe o nome do cliente.'
  - `409` 'Já existe uma base com esse identificador.'
  - `409` 'O schema "<schema>" já existe no banco. Escolha outro nome.'
  - `409` 'Já existe uma base sendo criada. Aguarde terminar.'
  - `500` 'Base modelo não configurada: <modelo>'
  - `500` com `e.message`; `403` 'Somente o usuário master pode fazer isso.'
  - Falhas durante o processamento em segundo plano não voltam nesta resposta: aparecem no job (`status:'erro'`, `etapa` com a mensagem), por exemplo 'A base modelo não tem nenhum colaborador ativo com horário para servir de modelo.' ou 'Leitura do Saturno falhou: ...'.

Exemplo:

```http
POST /api/admin/tenants
Authorization: Bearer eyJ...exemplo
Content-Type: application/json

{ "id": "cliente_exemplo", "label": "CLIENTE EXEMPLO LTDA", "exemplo": true }
```

```json
{ "ok": true, "job": { "id": "lx1abc", "base": "cliente_exemplo", "schema": "projecterp_cliente_exemplo", "origem": null,
  "status": "rodando", "etapa": "Iniciando…", "passos": [], "inicio": 1790000000000 } }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/admin/tenants" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "id": "cliente_exemplo", "label": "CLIENTE EXEMPLO LTDA", "exemplo": true }'
```

Importação completa do Saturno (em vez do modelo):

```bash
curl -X POST "http://localhost:3000/api/admin/tenants" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "id": "cliente_exemplo", "label": "CLIENTE EXEMPLO LTDA", "origem": "saturno_exemplo", "servidor": "db.exemplo.local" }'
```

Resposta (200):

```json
{
  "ok": true,
  "job": {
    "id": "mg1a2b3c",
    "base": "cliente_exemplo",
    "schema": "projecterp_cliente_exemplo",
    "origem": null,
    "status": "rodando",
    "etapa": "Iniciando…",
    "passos": [],
    "inicio": 1791370000000
  }
}
```

Erro (409):

```json
{ "ok": false, "error": "Já existe uma base com esse identificador." }
```

### 4.6 Tabelas do banco usadas
- **Schema master:** `usuarios_api`, `dispositivos_api`, `tenants_api` (além de `sessoes_api` e `usuarios_empresas_api`, que são excluídas da cópia de estrutura).
- **Schema da base (cliente / modelo):** `hs_tb_01050`, `hs_tb_01060`, `hs_tb_01130`, `hs_tb_01140`, `hs_tb_01150`, `hs_tb_01170`, `hs_tb_01175`, `hs_tb_01311`, `empresa_calendario`, `faces`; na criação, todas as tabelas do schema modelo com dados são copiadas, exceto a lista de exclusão (pessoas, marcações, cálculos, logs, credenciais, equipamentos e tabelas próprias do app/web).
- **Catálogo do PostgreSQL:** `pg_namespace`, `pg_tables`, `pg_proc`, `information_schema.columns`.
- **Procedures chamadas (se existirem na base):** `calculo_010`, `calculo_001`, `apontamento_calculo`.

### 4.7 Jobs automáticos
Nenhum agendamento (`setInterval`). A criação de base é um processo em segundo plano disparado pelo `POST`, com estado guardado só em memória.

---

## 5. Importação do Saturno (routes/importacao.js)

Importação de **cadastros** do sistema legado Saturno (SQL Server) para uma base existente. **Todas as rotas exigem o usuário master** (`soMaster`; senão `403` 'Somente o usuário master pode fazer isso.') e só aceitam token de usuário do site (`Authorization: Bearer <token>`).

> **ml-7:** estas rotas estão no contrato novo (campos em inglês, `/{tenant}/defaults`, `?server=`) e leem o SQL Server em Java (mssql-jdbc): veja [contrato/import.md](contrato/import.md). O texto abaixo descreve o contrato antigo.

O SQL Server é apenas lido, por meio do script `importacao/saturno.py` (executado com o Python do servidor; o servidor SQL Server pode ser escolhido na tela). A gravação na base de destino roda numa única transação: se der erro, nada fica gravado. A importação **completa** (banco inteiro numa base nova) não está aqui, e sim em `POST /api/admin/tenants` com `origem` (capítulo 4).

Regras de casamento da importação de cadastro: empresa pelo CNPJ (sem CNPJ, pela razão social); departamento e centro de custo pela descrição dentro da empresa; cargo pela descrição; horário pelo código; funcionário pelo crachá ou CPF (quem já existe é pulado). O funcionário importado recebe o **parâmetro padrão** escolhido e o horário importado (ou o **horário padrão**, se o dele não existir). Referências (FKs) que não existirem no destino são anuladas.

### 5.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| GET | `/api/admin/import/sources` | Bancos do SQL Server que têm as tabelas do Saturno |
| GET | `/api/admin/import/:base/defaults` | Parâmetros e horários da base de destino (para escolher os padrões) |
| POST | `/api/admin/import/registration` | Importa (ou simula) empresas, departamentos, centros de custo, cargos, horários e funcionários |

### 5.1 `GET /api/admin/import/sources`
- **Descrição:** lista os bancos do SQL Server que contêm as tabelas do Saturno (executa `saturno.py bancos`, com limite de 60 segundos).
- **Quem pode chamar:** site (Bearer) — somente master.
- **Parâmetros de caminho:** nenhum.
- **Query:** `servidor` (string, opcional) — servidor SQL Server (nome, IP, `SERVIDOR\INSTANCIA`, porta com vírgula; até 120 caracteres). Sem ele, usa o padrão do servidor da API.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** o JSON devolvido pelo script, repassado sem alteração (lista dos bancos encontrados).
- **Erros de negócio:** `400` 'Nome de servidor inválido.'; `500` com a mensagem do script ou 'Leitura do Saturno falhou: ...'; `403` 'Somente o usuário master pode fazer isso.'

**Exemplo**

```bash
curl "http://localhost:3000/api/admin/import/sources?servidor=db.exemplo.local" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "bancos": [
    { "nome": "saturno_exemplo", "tabelas": 412, "funcionarios": 350 }
  ]
}
```

Erro (400):

```json
{ "ok": false, "error": "Nome de servidor inválido." }
```

### 5.2 `GET /api/admin/import/:base/defaults`
- **Descrição:** parâmetros e horários não excluídos da base de destino, para o usuário escolher o parâmetro padrão e o horário padrão da importação.
- **Quem pode chamar:** site (Bearer) — somente master.
- **Parâmetros de caminho:** `base` (string) — identificador da base de destino.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, parametros, horarios }` — `parametros[]`: `codigo`, `descricao`; `horarios[]`: `codigo`, `descricao` (ambos ordenados pelo código).
- **Erros de negócio:** `404` 'Base não encontrada.'; `500` com `e.message`; `403` 'Somente o usuário master pode fazer isso.'

**Exemplo**

```bash
curl "http://localhost:3000/api/admin/import/cliente_exemplo/defaults" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "parametros": [{ "codigo": 1, "descricao": "PADRAO MENSALISTA" }],
  "horarios": [{ "codigo": 1, "descricao": "COMERCIAL 08:00-17:00" }]
}
```

Erro (404):

```json
{ "ok": false, "error": "Base não encontrada." }
```

### 5.3 `POST /api/admin/import/registration`
- **Descrição:** lê os cadastros do banco do Saturno escolhido (`saturno.py cadastro`, limite de 10 minutos) e grava na base de destino empresas, departamentos, centros de custo, cargos, horários e funcionários (com documentos). Em modo simulação faz tudo e desfaz no fim (`ROLLBACK`), mostrando o que aconteceria. Só uma importação pode rodar por vez no servidor.
- **Quem pode chamar:** site (Bearer) — somente master.
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `origem` (string, obrigatório) — nome do banco do Saturno (letras, números, `_` e `-`, até 100).
  - `base` (string, obrigatório) — identificador da base de destino.
  - `parametro` (int, obrigatório) — **código** do parâmetro padrão (não o id).
  - `horario` (int, obrigatório) — **código** do horário padrão (não o id).
  - `simular` (boolean, opcional, padrão `true`) — só grava de verdade quando `false`.
  - `servidor` (string, opcional) — servidor SQL Server de origem (mesmas regras de 5.1).
- **Resposta (200):** `{ ok:true, simulado, empresas, departamentos, centros, cargos, horarios, funcionarios }`
  - `simulado` (boolean);
  - `empresas`: `{ novas, existentes }`;
  - `departamentos`, `centros`, `cargos`, `horarios`: `{ novos, existentes }`;
  - `funcionarios`: `{ importados, pulados, motivos[] }` — `motivos` traz até 50 textos no formato "NOME (crachá N): crachá já existe" ou "...: CPF já cadastrado".
- **Erros de negócio:**
  - `400` 'Nome de servidor inválido.'
  - `400` 'Escolha o banco do Saturno (origem).'
  - `400` 'Escolha a base de destino.'
  - `400` 'Escolha o parâmetro padrão.'
  - `400` 'Escolha o horário padrão.'
  - `409` 'Já existe uma importação rodando. Aguarde terminar.'
  - `500` com a mensagem do script, 'Leitura do Saturno falhou: ...' ou `e.message` (a transação é desfeita).
  - `403` 'Somente o usuário master pode fazer isso.'

Exemplo:

```json
POST /api/admin/import/registration
{ "origem": "BANCO_EXEMPLO", "base": "cliente_exemplo", "parametro": 1, "horario": 1, "simular": true }

200 { "ok": true, "simulado": true, "empresas": { "novas": 1, "existentes": 0 },
      "departamentos": { "novos": 2, "existentes": 0 }, "centros": { "novos": 1, "existentes": 0 },
      "cargos": { "novos": 3, "existentes": 0 }, "horarios": { "novos": 1, "existentes": 1 },
      "funcionarios": { "importados": 10, "pulados": 1, "motivos": ["FULANO DE TAL (crachá 123): CPF já cadastrado"] } }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/admin/import/registration" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "origem": "saturno_exemplo", "base": "cliente_exemplo", "parametro": 1, "horario": 1, "simular": true, "servidor": "db.exemplo.local" }'
```

Resposta (200):

```json
{
  "ok": true,
  "simulado": true,
  "empresas": { "novas": 1, "existentes": 0 },
  "departamentos": { "novos": 2, "existentes": 0 },
  "centros": { "novos": 1, "existentes": 0 },
  "cargos": { "novos": 3, "existentes": 0 },
  "horarios": { "novos": 1, "existentes": 1 },
  "funcionarios": {
    "importados": 10,
    "pulados": 1,
    "motivos": ["ANA EXEMPLO DA SILVA (crachá 1001): CPF já cadastrado"]
  }
}
```

Erro (409):

```json
{ "ok": false, "error": "Já existe uma importação rodando. Aguarde terminar." }
```

### 5.4 Tabelas do banco usadas
- **Base de destino:** `hs_tb_01050`, `hs_tb_01060`, `hs_tb_01120`, `hs_tb_01140`, `hs_tb_01150`, `hs_tb_01160`, `hs_tb_01170`, `hs_tb_01175`; além das tabelas referenciadas pelas FKs dessas colunas (consultadas dinamicamente para validar referências, ex.: `usuario`).
- **Catálogo do PostgreSQL:** `information_schema.columns`, `pg_constraint`, `pg_attribute`.
- **Origem (somente leitura, via script):** banco do Saturno no SQL Server.

### 5.5 Jobs automáticos
Nenhum. A trava de "uma importação por vez" é apenas uma variável em memória.

---

## 6. Cadastros (routes/cadastros.js)

Módulo de cadastros básicos do cálculo de ponto: **Empresas**, **Horários**, **Parâmetros** (com regras de Banco de Horas), **Tabelas de Hora Extra**, além de buscas auxiliares de **Eventos** e **Cidades**. Os parâmetros também têm um "assistente" de edição simplificada (modalidades hora extra, banco de horas e compensação mensal) que grava nos mesmos campos do editor avançado.

Convenções do módulo:

- Horas trafegam como texto `"HH:MM"` (ex.: `"08:00"`) e são gravadas em minutos. Também é aceito número inteiro de minutos. Campo vazio ou `"__:__"` vale como "não informado".
- Exclusões são **lógicas** (marcam flag de excluído); nada é apagado fisicamente das tabelas principais.
- Todas as rotas exigem usuário do site (`Authorization: Bearer <token>`). Nenhuma rota deste arquivo está liberada para aparelho (`Device`) e nenhuma exige usuário master.
- Tratamento de erros comum (função `responderErro`):
  - **400** `{ ok:false, error:'mensagem', campos:['campo', ...] }` — erro de validação (`campos` lista os campos com problema; pode vir vazio).
  - **409** `{ ok:false, error:'Já existe um registro com esse código.' }` — violação de chave única no banco.
  - **409** `{ ok:false, error:'Este registro está em uso e não pode ser alterado dessa forma.' }` — violação de chave estrangeira.
  - **500** `{ ok:false, error:'Erro ao gravar: <mensagem técnica>' }` — demais exceções (vale também para as rotas GET).
- Gravações de criação/edição (POST/PUT de empresa, horário, parâmetro e assistente) rodam em **transação** (BEGIN/COMMIT/ROLLBACK).
- Middleware de escopo (routes/escopo.js): usuário restrito recebe 403 se `query.empresa`/`body.empresa` ou `/api/registrations/companies/:id` apontarem para empresa fora das suas; `POST /api/registrations/companies` é negado a usuário restrito com "Seu usuário é restrito a algumas empresas e não pode criar empresas novas.".

### 6.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| GET | `/api/registrations/events` | Lista eventos ativos (para campos de seleção de evento) |
| GET | `/api/registrations/cities` | Busca cidades por UF e início do nome |
| GET | `/api/registrations/companies` | Lista empresas ativas (filtradas pelas empresas do usuário) |
| GET | `/api/registrations/companies/:id` | Detalhe de uma empresa |
| GET | `/api/registrations/companies/:id/logo` | Imagem do logo da empresa |
| POST | `/api/registrations/companies` | Cadastra empresa |
| PUT | `/api/registrations/companies/:id` | Altera empresa |
| DELETE | `/api/registrations/companies/:id` | Exclui (logicamente) empresa sem pessoas ativas |
| GET | `/api/registrations/schedules` | Lista horários ativos com resumo |
| GET | `/api/registrations/schedules/:id` | Detalhe completo de um horário (7 dias) |
| POST | `/api/registrations/schedules` | Cadastra horário |
| PUT | `/api/registrations/schedules/:id` | Altera horário |
| DELETE | `/api/registrations/schedules/:id` | Exclui (logicamente) horário sem pessoas ativas |
| GET | `/api/registrations/overtime-tables` | Lista tabelas de hora extra ativas |
| GET | `/api/registrations/overtime-tables/:id` | Detalhe de uma tabela de hora extra |
| GET | `/api/registrations/parameters` | Lista parâmetros ativos |
| GET | `/api/registrations/parameters/:id` | Detalhe completo de um parâmetro (editor avançado) |
| POST | `/api/registrations/parameters` | Cadastra parâmetro (editor avançado) |
| PUT | `/api/registrations/parameters/:id` | Altera parâmetro (editor avançado) |
| GET | `/api/registrations/parameters/:id/simple` | Lê o parâmetro no formato do assistente simplificado |
| PUT | `/api/registrations/parameters/:id/simple` | Salva parâmetro pelo assistente simplificado |
| POST | `/api/registrations/parameters/simple` | Cria parâmetro novo pelo assistente (a partir de um modelo) |
| DELETE | `/api/registrations/parameters/:id` | Exclui (logicamente) parâmetro sem pessoas ativas |

Em todas as rotas com `:id`, o id deve ser numérico (`\d+`); caso contrário a rota não casa.

---

### 6.1 `GET /api/registrations/events`
- **Descrição:** lista os eventos não excluídos, ordenados pelo código. Usado para preencher campos de evento nas telas.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum
- **Query:** nenhuma
- **Corpo (JSON):** nenhum
- **Resposta (200):** `{ ok:true, items:[{ id, codigo, descricao, fator }] }`
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/events" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "id": 1, "codigo": 1, "descricao": "HORAS NORMAIS", "fator": "1.00" },
    { "id": 12, "codigo": 12, "descricao": "HORA EXTRA 50%", "fator": "1.50" }
  ]
}
```

### 6.2 `GET /api/registrations/cities`
- **Descrição:** busca cidades (máx. 50), ordenadas por nome.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum
- **Query:**
  - `uf` (string, opcional) — sigla do estado (2 letras; convertida para maiúsculas).
  - `q` (string, opcional) — início do nome da cidade (comparação sem diferenciar maiúsculas).
- **Corpo (JSON):** nenhum
- **Resposta (200):** `{ ok:true, items:[{ id, cidade, uf }] }`
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/cities?uf=SP&q=cid" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [{ "id": 5001, "cidade": "CIDADE EXEMPLO", "uf": "SP" }]
}
```

### 6.3 `GET /api/registrations/companies`
- **Descrição:** lista as empresas não excluídas, ordenadas pelo código. Usuário restrito só vê as empresas liberadas (`req.empresas`).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum
- **Query:** nenhuma
- **Corpo (JSON):** nenhum
- **Resposta (200):** `{ ok:true, items:[ empresa + pessoas ] }`, onde cada item tem os campos da empresa (ver 6.4) mais `pessoas` (número de colaboradores ativos, não desligados, da empresa).
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/companies" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    {
      "id": 1, "codigo": 1, "razaoSocial": "EMPRESA EXEMPLO LTDA", "nomeFantasia": "EMPRESA EXEMPLO",
      "tipoDocumento": "CNPJ", "documento": "00.000.000/0000-00", "cei": "", "inscricaoEstadual": "",
      "cep": "01001000", "endereco": "RUA EXEMPLO", "numero": "100", "complemento": "", "bairro": "CENTRO",
      "cidadeId": 5001, "cidade": "CIDADE EXEMPLO", "uf": "SP", "telefone": "",
      "mensagemReciboBH": "", "periodoInicio": "2026-10-01", "periodoFim": "2026-10-31", "temLogo": false,
      "pessoas": 42
    }
  ]
}
```

### 6.4 `GET /api/registrations/companies/:id`
- **Descrição:** retorna os dados de uma empresa.
- **Quem pode chamar:** site (Bearer); sujeito ao middleware de escopo de empresa.
- **Parâmetros de caminho:** `id` (inteiro) — id da empresa.
- **Query:** nenhuma
- **Corpo (JSON):** nenhum
- **Resposta (200):** `{ ok:true, empresa:{ ... } }` com:
  `id, codigo, razaoSocial, nomeFantasia, tipoDocumento ('CNPJ'|'CPF'), documento (formatado), cei, inscricaoEstadual, cep (só números), endereco, numero, complemento, bairro, cidadeId, cidade, uf, telefone, mensagemReciboBH, periodoInicio (AAAA-MM-DD), periodoFim (AAAA-MM-DD), temLogo (bool)`.
  O endereço é gravado como "logradouro, número" e devolvido separado em `endereco` e `numero`.
- **Erros de negócio:** 404 `Empresa não encontrada.`

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/companies/1" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "empresa": {
    "id": 1, "codigo": 1, "razaoSocial": "EMPRESA EXEMPLO LTDA", "nomeFantasia": "EMPRESA EXEMPLO",
    "tipoDocumento": "CNPJ", "documento": "00.000.000/0000-00", "cei": "", "inscricaoEstadual": "",
    "cep": "01001000", "endereco": "RUA EXEMPLO", "numero": "100", "complemento": "SALA 1", "bairro": "CENTRO",
    "cidadeId": 5001, "cidade": "CIDADE EXEMPLO", "uf": "SP", "telefone": "33334444",
    "mensagemReciboBH": "Declaro estar ciente do saldo de banco de horas.",
    "periodoInicio": "2026-10-01", "periodoFim": "2026-10-31", "temLogo": true
  }
}
```

Erro (404):

```json
{ "ok": false, "error": "Empresa não encontrada." }
```

### 6.5 `GET /api/registrations/companies/:id/logo`
- **Descrição:** devolve a imagem do logo gravada na empresa.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro) — id da empresa.
- **Query:** nenhuma
- **Corpo (JSON):** nenhum
- **Resposta (200):** bytes da imagem; cabeçalho `Cache-Control: no-cache`.
- **Content-Type:** `image/png` (se o arquivo começar com assinatura PNG) ou `image/jpeg` (demais casos).
- **Erros de negócio:** 404 sem corpo quando a empresa não tem logo (ou não existe).

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/companies/1/logo" \
  -H "Authorization: Bearer $TOKEN" \
  -o logo.png
```

Resposta: arquivo `Content-Type: image/png` (ou `image/jpeg`, conforme a assinatura do arquivo gravado); `404` sem corpo se não houver logo.

### 6.6 `POST /api/registrations/companies`
- **Descrição:** cadastra uma empresa. Se o período não for informado, usa o mês corrente (dia 1 ao último dia). Documentos e CEP são gravados só com números.
- **Quem pode chamar:** site (Bearer), **somente usuário sem restrição de empresas** (usuário restrito recebe 403 "Seu usuário é restrito a algumas empresas e não pode criar empresas novas.").
- **Parâmetros de caminho:** nenhum
- **Query:** nenhuma
- **Corpo (JSON):**
  - `codigo` (inteiro, obrigatório) — código da empresa (> 0, único entre as ativas).
  - `razaoSocial` (string, obrigatório, até 200).
  - `nomeFantasia` (string, até 200).
  - `tipoDocumento` (`'CNPJ'` | `'CPF'`; padrão CNPJ).
  - `documento` (string, obrigatório) — CNPJ ou CPF (com ou sem máscara; dígitos verificadores validados).
  - `cei` (string, até 30), `inscricaoEstadual` (string, até 30).
  - `cep` (string) — 8 números, se informado.
  - `endereco` (string, até 180), `numero` (string, até 15), `complemento` (até 100), `bairro` (até 200).
  - `cidadeId` (inteiro) — id da cidade; se ausente, tenta localizar por `cidade` + `uf` (comparação sem acentos).
  - `cidade` (string), `uf` (string).
  - `telefone` (string) — só números, até 9 dígitos gravados.
  - `mensagemReciboBH` (string, até 300) — texto do recibo de banco de horas.
  - `periodoInicio`, `periodoFim` (data AAAA-MM-DD).
  - `logoBase64` (string base64, aceita prefixo `data:...;base64,`; máx. 5 MB).
- **Resposta (200):** `{ ok:true, id, mensagem:'Empresa cadastrada com sucesso.' }`
- **Erros de negócio (400):**
  - `Informe o código da empresa (número maior que zero).`
  - `Informe a razão social.`
  - `Informe o CNPJ.` / `Informe o CPF.`
  - `CNPJ inválido. Confira os números digitados.` / `CPF inválido. Confira os números digitados.`
  - `CEP deve ter 8 números.`
  - `Já existe outra empresa com o código <codigo>.`
  - `A data inicial do período não pode ser maior que a final.`
  - `O logo deve ter no máximo 5 MB.`
  - Também os 409/500 comuns do módulo.

Exemplo de corpo:
```json
{ "codigo": 1, "razaoSocial": "EMPRESA EXEMPLO LTDA", "tipoDocumento": "CPF", "documento": "000.000.000-00", "cidade": "CIDADE EXEMPLO", "uf": "SP" }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/registrations/companies" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "codigo": 2,
    "razaoSocial": "EMPRESA EXEMPLO LTDA",
    "nomeFantasia": "EMPRESA EXEMPLO",
    "tipoDocumento": "CNPJ",
    "documento": "00.000.000/0000-00",
    "cep": "01001-000",
    "endereco": "RUA EXEMPLO",
    "numero": "100",
    "bairro": "CENTRO",
    "cidade": "CIDADE EXEMPLO",
    "uf": "SP",
    "telefone": "3333-4444",
    "periodoInicio": "2026-10-01",
    "periodoFim": "2026-10-31",
    "logoBase64": "data:image/png;base64,iVBORw0...exemplo"
  }'
```

Os dígitos verificadores são validados: troque o CNPJ fictício por um válido (sequências repetidas como zeros são recusadas).

Resposta (200):

```json
{ "ok": true, "id": 2, "mensagem": "Empresa cadastrada com sucesso." }
```

Erro (400):

```json
{ "ok": false, "error": "CNPJ inválido. Confira os números digitados.", "campos": ["documento"] }
```

### 6.7 `PUT /api/registrations/companies/:id`
- **Descrição:** altera a empresa. Mesmas regras de validação do POST. Datas do período vazias mantêm o valor atual. O logo só é alterado se `logoBase64` vier no corpo: string = substitui; `null` = remove; ausente = mantém.
- **Quem pode chamar:** site (Bearer); sujeito ao middleware de escopo de empresa.
- **Parâmetros de caminho:** `id` (inteiro) — id da empresa.
- **Query:** nenhuma
- **Corpo (JSON):** os mesmos campos do POST (6.6).
- **Resposta (200):** `{ ok:true, id, mensagem:'Empresa atualizada com sucesso.' }`
- **Erros de negócio:** 400 `Empresa não encontrada.` e as mesmas mensagens 400 do POST; 409/500 comuns.

**Exemplo**

```bash
curl -X PUT "http://localhost:3000/api/registrations/companies/2" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "codigo": 2,
    "razaoSocial": "EMPRESA EXEMPLO LTDA",
    "tipoDocumento": "CNPJ",
    "documento": "00.000.000/0000-00",
    "endereco": "RUA EXEMPLO",
    "numero": "200",
    "cidade": "CIDADE EXEMPLO",
    "uf": "SP",
    "logoBase64": null
  }'
```

Resposta (200):

```json
{ "ok": true, "id": 2, "mensagem": "Empresa atualizada com sucesso." }
```

Erro (400):

```json
{ "ok": false, "error": "Já existe outra empresa com o código 2.", "campos": ["codigo"] }
```

### 6.8 `DELETE /api/registrations/companies/:id`
- **Descrição:** exclusão lógica da empresa (marca como excluída). Bloqueada se houver colaboradores ativos (não excluídos e não desligados) nela.
- **Quem pode chamar:** site (Bearer); sujeito ao middleware de escopo de empresa.
- **Parâmetros de caminho:** `id` (inteiro) — id da empresa.
- **Query:** nenhuma
- **Corpo (JSON):** nenhum
- **Resposta (200):** `{ ok:true, mensagem:'Empresa excluída.' }`
- **Erros de negócio:** 409 `Não é possível excluir: <n> pessoa(s) ativa(s) estão nesta empresa. Transfira-as antes.`

**Exemplo**

```bash
curl -X DELETE "http://localhost:3000/api/registrations/companies/2" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Empresa excluída." }
```

Erro (409):

```json
{ "ok": false, "error": "Não é possível excluir: 3 pessoa(s) ativa(s) estão nesta empresa. Transfira-as antes." }
```

### 6.9 `GET /api/registrations/schedules`
- **Descrição:** lista os horários não excluídos, ordenados pelo código, com contagem de pessoas e um resumo dos dois primeiros dias de jornada (ex.: `"Seg 08:00-17:00 · Ter 08:00-17:00"`).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum
- **Query:** nenhuma
- **Corpo (JSON):** nenhum
- **Resposta (200):** `{ ok:true, items:[{ id, codigo, descricao, tipo, jornadaSemanal, pessoas, resumo }] }`
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/schedules" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "id": 1, "codigo": 1, "descricao": "COMERCIAL 08:00-17:00", "tipo": "jornada", "jornadaSemanal": "44:00", "pessoas": 30, "resumo": "Seg 08:00-17:00 · Ter 08:00-17:00" }
  ]
}
```

### 6.10 `GET /api/registrations/schedules/:id`
- **Descrição:** retorna o horário completo, com a configuração dos 7 dias.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro) — id do horário.
- **Query:** nenhuma
- **Corpo (JSON):** nenhum
- **Resposta (200):** `{ ok:true, horario:{ ... } }` com:
  - `id, codigo, descricao`
  - `tipo` — `'jornada'` (aponta pela jornada), `'compensa'` (compensa atraso) ou `'britanico'`.
  - `jornadaSemanal, tempoCafeA, tempoCafeB, art71Tempo` (HH:MM), `flexivelUnico` (bool).
  - `dias` — 7 itens (índice 0 = Domingo … 6 = Sábado), cada um com: `indice, nome, tipo ('jornada'|'dsr'|'compensado'|'livre'), jornada, descontada, flexivel, cafeA, cafeB, art71`, e para cada marcação (`entrada, saidarefeicao, entradarefeicao, saida, virada, flexivel_entrada, flexivel_saida, cafe_a_entrada, cafe_a_saida, cafe_b_entrada, cafe_b_saida`) o valor `HH:MM` e o campo `<marcação>_dia` (1, 2 ou 3 = dia da jornada em que a marcação cai).
- **Erros de negócio:** 404 `Horário não encontrado.`

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/schedules/1" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200) — `dias` abreviado a 2 dos 7 itens:

```json
{
  "ok": true,
  "horario": {
    "id": 1, "codigo": 1, "descricao": "COMERCIAL 08:00-17:00", "tipo": "jornada",
    "jornadaSemanal": "44:00", "tempoCafeA": "00:00", "tempoCafeB": "00:00", "flexivelUnico": false, "art71Tempo": "00:00",
    "dias": [
      {
        "indice": 0, "nome": "Domingo", "tipo": "dsr", "jornada": "00:00", "descontada": "00:00",
        "flexivel": false, "cafeA": false, "cafeB": false, "art71": false,
        "entrada": "", "entrada_dia": 1, "saidarefeicao": "", "saidarefeicao_dia": 1,
        "entradarefeicao": "", "entradarefeicao_dia": 1, "saida": "", "saida_dia": 1,
        "virada": "23:59", "virada_dia": 1
      },
      {
        "indice": 1, "nome": "Segunda", "tipo": "jornada", "jornada": "08:00", "descontada": "08:00",
        "flexivel": false, "cafeA": false, "cafeB": false, "art71": false,
        "entrada": "08:00", "entrada_dia": 1, "saidarefeicao": "12:00", "saidarefeicao_dia": 1,
        "entradarefeicao": "13:00", "entradarefeicao_dia": 1, "saida": "17:00", "saida_dia": 1,
        "virada": "23:59", "virada_dia": 1,
        "flexivel_entrada": "", "flexivel_entrada_dia": 1, "flexivel_saida": "", "flexivel_saida_dia": 1,
        "cafe_a_entrada": "", "cafe_a_entrada_dia": 1, "cafe_a_saida": "", "cafe_a_saida_dia": 1,
        "cafe_b_entrada": "", "cafe_b_entrada_dia": 1, "cafe_b_saida": "", "cafe_b_saida_dia": 1
      }
    ]
  }
}
```

Erro (404):

```json
{ "ok": false, "error": "Horário não encontrado." }
```

### 6.11 `POST /api/registrations/schedules`
- **Descrição:** cadastra um horário. A jornada de cada dia é calculada a partir das marcações; a jornada semanal, se não informada, é a soma dos dias.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum
- **Query:** nenhuma
- **Corpo (JSON):**
  - `codigo` (inteiro, obrigatório, > 0, único entre os ativos).
  - `descricao` (string, obrigatório, até 80) — nome do horário.
  - `tipo` (obrigatório) — `'jornada'`, `'compensa'` ou `'britanico'`.
  - `tempoCafeA`, `tempoCafeB`, `art71Tempo` (HH:MM, opcionais; padrão 0).
  - `flexivelUnico` (bool).
  - `jornadaSemanal` (HH:MM, opcional, até 168:00).
  - `dias` (array com exatamente 7 objetos, Domingo a Sábado), cada um com:
    - `tipo` — `'jornada'` | `'dsr'` | `'compensado'` | `'livre'` (padrão `'jornada'`).
    - Marcações em HH:MM: `entrada`, `saidarefeicao`, `entradarefeicao`, `saida`, `virada`, `flexivel_entrada`, `flexivel_saida`, `cafe_a_entrada`, `cafe_a_saida`, `cafe_b_entrada`, `cafe_b_saida`; e para cada uma `<marcação>_dia` (1, 2 ou 3; padrão 1).
    - `descontada` (HH:MM) — horas descontadas; padrão = horas trabalhadas.
    - `flexivel`, `cafeA`, `cafeB`, `art71` (bool).
  - Em dias que não são de jornada só a `virada` é considerada; se a virada não for informada, usa 23:59 do dia 1.
- **Resposta (200):** `{ ok:true, id, mensagem:'Horário cadastrado com sucesso.' }`
- **Erros de negócio (400):**
  - `Informe o código do horário (número maior que zero).`
  - `Informe o nome do horário.`
  - `Escolha o tipo de jornada.`
  - `Configuração dos dias incompleta.`
  - `<Dia>: o dia da marcação deve ser 1, 2 ou 3.`
  - `<Dia>: informe a Entrada 01 ou mude o tipo do dia para DSR, Compensado ou Dia livre.`
  - `<Dia>: informe a Saída 01.`
  - `<Dia>: preencha a Entrada 02 e a Saída 02 juntas (ou deixe as duas em branco).`
  - `<Dia>: os horários precisam estar em ordem. Se a jornada termina no dia seguinte, marque o dia 2 na marcação que passa da meia-noite.`
  - `<Dia>: jornada maior que 24 horas. Confira os horários.`
  - `<Dia>: a hora de virada (<HH:MM> dia <n>) precisa ser depois do fim da jornada.`
  - `<Dia>: informe entrada e saída do flexível ou desmarque o flexível.`
  - `O horário precisa ter pelo menos um dia de jornada.`
  - `Já existe outro horário com o código <codigo>.`
  - Erros de formato de hora: `<campo>: use o formato HH:MM (ex.: 08:00).`, `<campo>: valor acima do permitido.`, `<campo>: valor fora do permitido.`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/registrations/schedules" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "codigo": 2,
    "descricao": "COMERCIAL 08:00-17:00",
    "tipo": "jornada",
    "dias": [
      { "tipo": "dsr" },
      { "tipo": "jornada", "entrada": "08:00", "saidarefeicao": "12:00", "entradarefeicao": "13:00", "saida": "17:00" },
      { "tipo": "jornada", "entrada": "08:00", "saidarefeicao": "12:00", "entradarefeicao": "13:00", "saida": "17:00" },
      { "tipo": "jornada", "entrada": "08:00", "saidarefeicao": "12:00", "entradarefeicao": "13:00", "saida": "17:00" },
      { "tipo": "jornada", "entrada": "08:00", "saidarefeicao": "12:00", "entradarefeicao": "13:00", "saida": "17:00" },
      { "tipo": "jornada", "entrada": "08:00", "saidarefeicao": "12:00", "entradarefeicao": "13:00", "saida": "17:00" },
      { "tipo": "jornada", "entrada": "08:00", "saidarefeicao": "12:00" }
    ]
  }'
```

Resposta (200):

```json
{ "ok": true, "id": 2, "mensagem": "Horário cadastrado com sucesso." }
```

Erro (400):

```json
{ "ok": false, "error": "Segunda: informe a Saída 01.", "campos": ["seg.saidarefeicao"] }
```

### 6.12 `PUT /api/registrations/schedules/:id`
- **Descrição:** altera o horário com as mesmas regras do POST. Os campos internos de "referência alternativa" de cada dia são preservados.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro) — id do horário.
- **Query:** nenhuma
- **Corpo (JSON):** os mesmos campos do POST (6.11).
- **Resposta (200):** `{ ok:true, id, mensagem:'Horário atualizado com sucesso.' }`
- **Erros de negócio:** as mesmas mensagens 400 do POST e 400 `Horário não encontrado.`

**Exemplo**

```bash
curl -X PUT "http://localhost:3000/api/registrations/schedules/2" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "codigo": 2,
    "descricao": "NOTURNO 22:00-06:00",
    "tipo": "jornada",
    "dias": [
      { "tipo": "dsr" },
      { "tipo": "jornada", "entrada": "22:00", "saidarefeicao": "02:00", "saidarefeicao_dia": 2, "entradarefeicao": "03:00", "entradarefeicao_dia": 2, "saida": "06:00", "saida_dia": 2, "virada": "12:00", "virada_dia": 2 },
      { "tipo": "jornada", "entrada": "22:00", "saidarefeicao": "02:00", "saidarefeicao_dia": 2, "entradarefeicao": "03:00", "entradarefeicao_dia": 2, "saida": "06:00", "saida_dia": 2, "virada": "12:00", "virada_dia": 2 },
      { "tipo": "jornada", "entrada": "22:00", "saidarefeicao": "02:00", "saidarefeicao_dia": 2, "entradarefeicao": "03:00", "entradarefeicao_dia": 2, "saida": "06:00", "saida_dia": 2, "virada": "12:00", "virada_dia": 2 },
      { "tipo": "jornada", "entrada": "22:00", "saidarefeicao": "02:00", "saidarefeicao_dia": 2, "entradarefeicao": "03:00", "entradarefeicao_dia": 2, "saida": "06:00", "saida_dia": 2, "virada": "12:00", "virada_dia": 2 },
      { "tipo": "jornada", "entrada": "22:00", "saidarefeicao": "02:00", "saidarefeicao_dia": 2, "entradarefeicao": "03:00", "entradarefeicao_dia": 2, "saida": "06:00", "saida_dia": 2, "virada": "12:00", "virada_dia": 2 },
      { "tipo": "livre" }
    ]
  }'
```

Resposta (200):

```json
{ "ok": true, "id": 2, "mensagem": "Horário atualizado com sucesso." }
```

Erro (400):

```json
{ "ok": false, "error": "Segunda: os horários precisam estar em ordem. Se a jornada termina no dia seguinte, marque o dia 2 na marcação que passa da meia-noite.", "campos": ["seg.entrada"] }
```

### 6.13 `DELETE /api/registrations/schedules/:id`
- **Descrição:** exclusão lógica do horário. Bloqueada se houver colaboradores ativos usando o horário.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro) — id do horário.
- **Query:** nenhuma
- **Corpo (JSON):** nenhum
- **Resposta (200):** `{ ok:true, mensagem:'Horário excluído.' }`
- **Erros de negócio:** 409 `Não é possível excluir: <n> pessoa(s) ativa(s) usam este horário. Troque o horário delas antes.`

**Exemplo**

```bash
curl -X DELETE "http://localhost:3000/api/registrations/schedules/2" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Horário excluído." }
```

Erro (409):

```json
{ "ok": false, "error": "Não é possível excluir: 5 pessoa(s) ativa(s) usam este horário. Troque o horário delas antes." }
```

### 6.14 `GET /api/registrations/overtime-tables`
- **Descrição:** lista as tabelas de hora extra não excluídas, ordenadas pelo código.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum
- **Query:** nenhuma
- **Corpo (JSON):** nenhum
- **Resposta (200):** `{ ok:true, items:[{ id, codigo, descricao, tipo }] }` (`tipo`: `'D'` diurna / `'N'` noturna).
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/overtime-tables" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "id": 1, "codigo": 1, "descricao": "HE PADRAO DIURNA", "tipo": "D" },
    { "id": 2, "codigo": 2, "descricao": "HE PADRAO NOTURNA", "tipo": "N" }
  ]
}
```

### 6.15 `GET /api/registrations/overtime-tables/:id`
- **Descrição:** retorna uma tabela de hora extra com as faixas por tipo de dia.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro) — id da tabela.
- **Query:** nenhuma
- **Corpo (JSON):** nenhum
- **Resposta (200):** `{ ok:true, tabela:{ ... } }` com:
  - `id, codigo, descricao, tipo ('D'|'N'), difereDescanso, difereCompensado, concatenaNoturno, difereRefeicaoSobreaviso`
  - `semana` — 11 itens (`semana` 0–10: Domingo, Segunda, Terça, Quarta, Quinta, Sexta, Sábado, Feriado, Folga, Descanso, Compensado), cada um com `nome`, `horaExtra` (4 faixas; cada faixa `null` ou `{ eventoId, codigo, descricao, fator, ate:'HH:MM' }`), `sobreaviso`, `refeicao`, `art71` (cada um `null` ou `{ eventoId, codigo, descricao, fator }`).
- **Erros de negócio:** 404 `Tabela de hora extra não encontrada.`

> Não há rota própria para gravar tabelas de HE: elas são gravadas junto com o parâmetro (campos `tabelaDiurna` / `tabelaNoturna` de 6.18/6.19).

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/overtime-tables/1" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200) — `semana` abreviado a 2 dos 11 itens:

```json
{
  "ok": true,
  "tabela": {
    "id": 1, "codigo": 1, "descricao": "HE PADRAO DIURNA", "tipo": "D",
    "difereDescanso": false, "difereCompensado": false, "concatenaNoturno": false, "difereRefeicaoSobreaviso": false,
    "semana": [
      {
        "semana": 0, "nome": "Domingo",
        "horaExtra": [{ "eventoId": 14, "codigo": 14, "descricao": "HORA EXTRA 100%", "fator": 2, "ate": "99:59" }, null, null, null],
        "sobreaviso": null, "refeicao": null, "art71": null
      },
      {
        "semana": 1, "nome": "Segunda",
        "horaExtra": [
          { "eventoId": 12, "codigo": 12, "descricao": "HORA EXTRA 50%", "fator": 1.5, "ate": "02:00" },
          { "eventoId": 14, "codigo": 14, "descricao": "HORA EXTRA 100%", "fator": 2, "ate": "99:59" },
          null, null
        ],
        "sobreaviso": null, "refeicao": null, "art71": null
      }
    ]
  }
}
```

Erro (404):

```json
{ "ok": false, "error": "Tabela de hora extra não encontrada." }
```

### 6.16 `GET /api/registrations/parameters`
- **Descrição:** lista os parâmetros não excluídos, ordenados pelo código.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum
- **Query:** nenhuma
- **Corpo (JSON):** nenhum
- **Resposta (200):** `{ ok:true, items:[{ id, codigo, descricao, pessoas }] }` (`pessoas` = colaboradores ativos que usam o parâmetro).
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/parameters" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "id": 1, "codigo": 1, "descricao": "PADRAO MENSALISTA", "pessoas": 30 },
    { "id": 2, "codigo": 2, "descricao": "BANCO DE HORAS", "pessoas": 12 }
  ]
}
```

### 6.17 `GET /api/registrations/parameters/:id`
- **Descrição:** retorna o parâmetro completo no formato do editor avançado.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro) — id do parâmetro.
- **Query:** nenhuma
- **Corpo (JSON):** nenhum
- **Resposta (200):** `{ ok:true, parametro:{ ... } }` com:
  - `id, codigo, descricao`
  - `eventos` — objeto com uma chave por evento configurável, cada uma `null` ou `{ eventoId, codigo, descricao }` (evento excluído aparece como `codigo:'?'`, `descricao:'(evento excluído)'`). Chaves: `horasNormais, horasNormaisNoturnas, faltas, atrasoRefeicao, atrasos, saidaAntecipada, adicionalNoturno, dsr, dsrDescontado, complementoCompensacao, creditoCompensacao, debitoCompensacao, complementoFalta, horasCredoras, horasCredorasNoturnas, horasDevedoras, ferias, afastamento, avisoPrevio, maternidade, intervalo11h, inItinere, sobreaviso, reflexoDsr, intervalo35h, complementoRefeicao`.
  - `calculos` — flags (bool ou `null` = nunca configurado): `apontaIntervaloDiaLivre, preCalculoFM, pagamentoIntegralIntervalo, intervaloAutomatico, anSobreHoraExtra, anDescontaIntervalo, anAteFimJornada, anToleranciaExtremidades, dsrTrabalhado, intervalo11h, intervalo35h`; horas HH:MM: `cltDescontaIntervaloAcima, minimoDiaLivre, intervaloDiaLivreAcimaA, intervaloDiaLivreDescontaA, intervaloDiaLivreAcimaB, intervaloDiaLivreDescontaB, anInicio, anFim, anTolerancia`; e `tipoHoraExtra ('diaEntrada'|'diaMarcacao'|'diaLivreInteiro')`, `anDescontoIntervaloTipo (1|2)`, `anHoraLimiteFimJornada`, `intervalo35hCondicao`, `tabelaDiurnaId`, `tabelaNoturnaId`.
  - `mensal` — `feriasTipo ('M'|'P')`, `afastamentoTipo ('M'|'P')`, `cascataTipo ('M'|'S')`, `calculoHorista ('H'|'A')`, `dsrToleranciaFolga`, `dsrToleranciaFeriado` (HH:MM).
  - `bancoHoras` — `transfereCredito, transfereDebito, percentualCredito, percentualDebito, limiteCredito, limiteDebito (HH:MM), tolerancia (minutos), personalizacao ('A'|'H'), inicioCiclo, validadeCredito, tipoValidadeCredito, validadeDebito, tipoValidadeDebito, contabilizacao`, `creditos[]` e `debitos[]` (cada regra: `tipo, origem, percentual, destino, excedente, mostrarPercentual`).
  - `tabelaDiurna`, `tabelaNoturna` — tabela de HE completa (formato de 6.15) ou `null`.
- **Erros de negócio:** 404 `Parâmetro não encontrado.`

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/parameters/1" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200) — chaves de `eventos`/`calculos` e a tabela de HE abreviadas:

```json
{
  "ok": true,
  "parametro": {
    "id": 1, "codigo": 1, "descricao": "PADRAO MENSALISTA",
    "eventos": {
      "horasNormais": { "eventoId": 1, "codigo": 1, "descricao": "HORAS NORMAIS" },
      "faltas": { "eventoId": 3, "codigo": 3, "descricao": "FALTAS" },
      "maternidade": null
    },
    "calculos": {
      "intervaloAutomatico": true, "dsrTrabalhado": null,
      "cltDescontaIntervaloAcima": "06:00", "anInicio": "22:00", "anFim": "05:00", "anTolerancia": "00:00",
      "tipoHoraExtra": "diaEntrada", "anDescontoIntervaloTipo": 1, "anHoraLimiteFimJornada": 1,
      "intervalo35hCondicao": null, "tabelaDiurnaId": 1, "tabelaNoturnaId": 2
    },
    "mensal": {
      "feriasTipo": "M", "afastamentoTipo": "M", "cascataTipo": "M", "calculoHorista": "H",
      "dsrToleranciaFolga": "", "dsrToleranciaFeriado": ""
    },
    "bancoHoras": {
      "transfereCredito": false, "transfereDebito": false, "percentualCredito": "", "percentualDebito": "",
      "limiteCredito": "99999:59", "limiteDebito": "99999:59", "tolerancia": 0, "personalizacao": "A",
      "inicioCiclo": "", "validadeCredito": 0, "tipoValidadeCredito": "", "validadeDebito": 0, "tipoValidadeDebito": "",
      "contabilizacao": "", "creditos": [], "debitos": []
    },
    "tabelaDiurna": { "id": 1, "codigo": 1, "descricao": "HE PADRAO DIURNA", "tipo": "D", "semana": [] },
    "tabelaNoturna": null
  }
}
```

Erro (404):

```json
{ "ok": false, "error": "Parâmetro não encontrado." }
```

### 6.18 `POST /api/registrations/parameters`
- **Descrição:** cadastra um parâmetro (editor avançado). As tabelas de HE enviadas em `tabelaDiurna`/`tabelaNoturna` (com `codigo` ou `id`) são criadas/atualizadas na mesma transação; as regras de banco de horas são regravadas por completo.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum
- **Query:** nenhuma
- **Corpo (JSON):** mesmo formato da resposta de 6.17, com:
  - `codigo` (inteiro, obrigatório, > 0, único), `descricao` (string, obrigatório, até 100).
  - `eventos.<chave>` — `{ eventoId }` ou id direto. Obrigatórios: `horasNormais, faltas, atrasos, adicionalNoturno, dsr, dsrDescontado`.
  - `calculos` — flags, horas (HH:MM), `tipoHoraExtra`, `anDescontoIntervaloTipo`, `anHoraLimiteFimJornada` (0–23, padrão 1), `intervalo35hCondicao` (0/1/vazio), `tabelaDiurnaId`, `tabelaNoturnaId`. `anInicio` e `anFim` obrigatórios; `cltDescontaIntervaloAcima` padrão 06:00; `anTolerancia` padrão 0.
  - `mensal` — campos de 6.17.
  - `bancoHoras` — campos de 6.17; percentuais 0–1000; limites até 99999:59 (padrão = máximo); `tolerancia` 0–1440; `personalizacao` `'H'` (progressivo) exige `inicioCiclo`; validades com tipo `'A'`, `'M'` ou `'D'`; `contabilizacao` `'P'`, `'D'` ou vazio; `creditos`/`debitos` com `origem`, `destino`, `excedente` (eventos), `percentual`, `mostrarPercentual`.
  - `tabelaDiurna` / `tabelaNoturna` (opcionais) — `{ id?, codigo, descricao, difereDescanso, difereCompensado, concatenaNoturno, difereRefeicaoSobreaviso, semana:[{ semana, horaExtra:[{eventoId, ate}...4], sobreaviso:{eventoId}, refeicao:{eventoId}, art71:{eventoId} }] }`. Itens de Descanso (9) e Compensado (10) só valem com a respectiva flag "diferenciar" marcada; a última faixa sem hora vale até 99:59.
- **Resposta (200):** `{ ok:true, id, mensagem:'Parâmetro cadastrado com sucesso.' }`
- **Erros de negócio (400):**
  - `Informe o código do parâmetro (número maior que zero).`
  - `Informe a descrição do parâmetro.`
  - `Já existe outro parâmetro com o código <codigo>.`
  - `Aba Eventos: informe o evento de "<nome>".`
  - `<rótulo>: evento não encontrado ou excluído.`
  - `Aba Cálculos: informe início e fim do adicional noturno (padrão 22:00 às 05:00).`
  - `Aba Cálculos: hora limite do adicional noturno inválida.`
  - `Banco de horas: <percentual de crédito|percentual de débito|percentual da regra> inválido.`
  - `Banco de horas: tolerância deve ficar entre 0 e 1440 minutos.`
  - `Banco de horas progressivo: informe a data inicial do ciclo.`
  - `Banco de horas: escolha dias, meses ou anos na validade do crédito.` / `... na validade do débito.`
  - `Banco de horas (<Crédito|Débito>, linha <n>): informe origem, destino e excedente.`
  - `Informe a Tabela de Hora Extra diurna (aba Tabela de HE).`
  - Da tabela de HE: `Tabela de HE <diurna|noturna>: informe o código.`, `... informe a descrição.`, `Já existe outra tabela de hora extra com o código <codigo>.`, `<rótulo> – <dia>: existe faixa depois da faixa "até 99:59". Remova as faixas seguintes.`, `<rótulo> – <dia>: a hora de cada intervalo deve ser maior que a do intervalo anterior.`
  - Erros de formato de hora (ver 6.11).

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/registrations/parameters" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "codigo": 3,
    "descricao": "PARAMETRO EXEMPLO",
    "eventos": {
      "horasNormais": { "eventoId": 1 },
      "faltas": { "eventoId": 3 },
      "atrasos": { "eventoId": 4 },
      "adicionalNoturno": { "eventoId": 6 },
      "dsr": { "eventoId": 7 },
      "dsrDescontado": { "eventoId": 8 }
    },
    "calculos": { "anInicio": "22:00", "anFim": "05:00", "tipoHoraExtra": "diaEntrada", "tabelaDiurnaId": 1, "tabelaNoturnaId": 2 },
    "mensal": { "feriasTipo": "M", "afastamentoTipo": "M", "cascataTipo": "M", "calculoHorista": "H" },
    "bancoHoras": {
      "transfereCredito": true, "transfereDebito": true, "tolerancia": 10, "personalizacao": "A",
      "creditos": [{ "origem": { "eventoId": 20 }, "percentual": 0, "destino": { "eventoId": 20 }, "excedente": { "eventoId": 12 }, "mostrarPercentual": false }],
      "debitos": []
    }
  }'
```

Resposta (200):

```json
{ "ok": true, "id": 3, "mensagem": "Parâmetro cadastrado com sucesso." }
```

Erro (400):

```json
{ "ok": false, "error": "Aba Eventos: informe o evento de \"Horas normais\".", "campos": ["eventos.horasNormais"] }
```

### 6.19 `PUT /api/registrations/parameters/:id`
- **Descrição:** altera o parâmetro (editor avançado), com as mesmas regras do POST.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro) — id do parâmetro.
- **Query:** nenhuma
- **Corpo (JSON):** mesmo do POST (6.18).
- **Resposta (200):** `{ ok:true, id, mensagem:'Parâmetro atualizado com sucesso.' }`
- **Erros de negócio:** 400 `Parâmetro não encontrado.` e as mesmas mensagens do POST.

**Exemplo**

```bash
curl -X PUT "http://localhost:3000/api/registrations/parameters/3" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "codigo": 3,
    "descricao": "PARAMETRO EXEMPLO",
    "eventos": {
      "horasNormais": { "eventoId": 1 }, "faltas": { "eventoId": 3 }, "atrasos": { "eventoId": 4 },
      "adicionalNoturno": { "eventoId": 6 }, "dsr": { "eventoId": 7 }, "dsrDescontado": { "eventoId": 8 }
    },
    "calculos": { "anInicio": "22:00", "anFim": "05:00", "tabelaDiurnaId": 1 },
    "bancoHoras": { "personalizacao": "H", "inicioCiclo": "2026-01-01" }
  }'
```

Resposta (200):

```json
{ "ok": true, "id": 3, "mensagem": "Parâmetro atualizado com sucesso." }
```

Erro (400):

```json
{ "ok": false, "error": "Banco de horas progressivo: informe a data inicial do ciclo.", "campos": ["bancoHoras.inicioCiclo"] }
```

### 6.20 `GET /api/registrations/parameters/:id/simple`
- **Descrição:** lê o parâmetro no formato do assistente simplificado, deduzindo a modalidade a partir do evento gerado em cada dia na tabela de HE diurna.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro) — id do parâmetro.
- **Query:** nenhuma
- **Corpo (JSON):** nenhum
- **Resposta (200):** `{ ok:true, id, codigo, descricao, pessoas, modalidade, descricaoAtual, pct, dsrBanco, dsrComp }`
  - `modalidade` — `'banco'`, `'comp'`, `'extra'` ou `'outro'`.
  - `descricaoAtual` — descrição do evento dos dias úteis (ou `null`).
  - `pct` — `{ semana, sabado, domingo }` (percentuais como texto; padrões '50', '60', '100').
  - `dsrBanco` — `'he100'`, `'bh100'` ou `'bh11'`; `dsrComp` — `'pagar100'` ou `'comp11'`.
- **Erros de negócio:** 404 `Parâmetro não encontrado.`

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/parameters/2/simple" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "id": 2,
  "codigo": 2,
  "descricao": "BANCO DE HORAS",
  "pessoas": 12,
  "modalidade": "banco",
  "descricaoAtual": "CREDITO HORAS",
  "pct": { "semana": "50", "sabado": "60", "domingo": "100" },
  "dsrBanco": "bh100",
  "dsrComp": "pagar100"
}
```

Erro (404):

```json
{ "ok": false, "error": "Parâmetro não encontrado." }
```

### 6.21 `PUT /api/registrations/parameters/:id/simple`
- **Descrição:** salva o parâmetro pelo assistente: aplica a modalidade sobre o parâmetro completo (1ª faixa de cada dia na tabela de HE diurna e regras de crédito/débito do banco) e grava pelo mesmo processo do editor avançado. Pode criar eventos "HORA EXTRA X%" que não existam (copiando um evento de hora extra existente, com mesma natureza e resumos). Se a tabela de HE diurna for usada por outros parâmetros, cria uma tabela própria. A tabela noturna não é alterada.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro) — id do parâmetro.
- **Query:** nenhuma
- **Corpo (JSON):**
  - `modalidade` (obrigatório) — `'banco'`, `'extra'` ou `'comp'`.
  - `descricao` (string, opcional) — novo nome.
  - `pct` (objeto, modalidade `extra`) — `{ semana, sabado, domingo }`, cada um entre 50 e 300.
  - `dsrBanco` (modalidade `banco`) — `'bh100'`, `'bh11'` ou outro valor (= HE 100% paga).
  - `dsrComp` (modalidade `comp`) — `'comp11'` ou outro valor (= pagar 100%).
- **Resposta (200):** `{ ok:true, id, codigo, mensagem:'Parâmetro atualizado. Recalcule os períodos abertos para aplicar as novas regras.' }`
- **Erros de negócio (400):**
  - `Parâmetro não encontrado.`
  - `Escolha a modalidade: banco de horas, hora extra ou compensação mensal.`
  - `Informe percentuais de hora extra entre 50% e 300% (a CLT exige no mínimo 50%).`
  - `Não encontrei o evento "<nome>" no cadastro de eventos. Cadastre-o (ou use as configurações avançadas).`
  - `Não há nenhum evento de hora extra para servir de modelo. Cadastre um em Cadastros › Eventos.`
  - Todas as validações do editor avançado (6.18).

**Exemplo**

```bash
curl -X PUT "http://localhost:3000/api/registrations/parameters/1/simple" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "modalidade": "extra", "pct": { "semana": 50, "sabado": 60, "domingo": 100 } }'
```

Resposta (200):

```json
{ "ok": true, "id": 1, "codigo": 1, "mensagem": "Parâmetro atualizado. Recalcule os períodos abertos para aplicar as novas regras." }
```

Erro (400):

```json
{ "ok": false, "error": "Informe percentuais de hora extra entre 50% e 300% (a CLT exige no mínimo 50%).", "campos": [] }
```

### 6.22 `POST /api/registrations/parameters/simple`
- **Descrição:** cria um parâmetro novo pelo assistente, copiando as regras de um parâmetro existente da mesma modalidade (ou do primeiro parâmetro ativo, se nenhum for da mesma modalidade) e aplicando as escolhas do corpo.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum
- **Query:** nenhuma
- **Corpo (JSON):** os mesmos de 6.21, mais:
  - `codigo` (inteiro, opcional) — se ausente, usa o maior código + 1.
  - `descricao` (string, obrigatório, até 100).
- **Resposta (200):** `{ ok:true, id, codigo, mensagem:'Parâmetro criado.' }`
- **Erros de negócio (400):** `Não há parâmetro para servir de modelo.`, `Informe o nome do parâmetro.` e as mesmas mensagens de 6.21.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/registrations/parameters/simple" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "descricao": "BANCO DE HORAS EXEMPLO", "modalidade": "banco", "dsrBanco": "bh100" }'
```

Resposta (200):

```json
{ "ok": true, "id": 4, "codigo": 4, "mensagem": "Parâmetro criado." }
```

Erro (400):

```json
{ "ok": false, "error": "Informe o nome do parâmetro.", "campos": [] }
```

### 6.23 `DELETE /api/registrations/parameters/:id`
- **Descrição:** exclusão lógica do parâmetro. Bloqueada se houver colaboradores ativos usando-o.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro) — id do parâmetro.
- **Query:** nenhuma
- **Corpo (JSON):** nenhum
- **Resposta (200):** `{ ok:true, mensagem:'Parâmetro excluído.' }`
- **Erros de negócio:** 409 `Não é possível excluir: <n> pessoa(s) ativa(s) usam este parâmetro.`

**Exemplo**

```bash
curl -X DELETE "http://localhost:3000/api/registrations/parameters/4" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Parâmetro excluído." }
```

Erro (409):

```json
{ "ok": false, "error": "Não é possível excluir: 12 pessoa(s) ativa(s) usam este parâmetro." }
```

### 6.24 Tabelas do banco usadas
- `hs_tb_01020`
- `hs_tb_01050`
- `hs_tb_01100`
- `hs_tb_01102`
- `hs_tb_01120`
- `hs_tb_01121`
- `hs_tb_01140`
- `hs_tb_01170`
- `hs_tb_01190`
- `hs_tb_01191`
- `hs_tb_01340`
- `information_schema.columns` (catálogo do PostgreSQL, consultado para copiar evento de hora extra)

### 6.25 Jobs automáticos
Nenhum.

---

## 7. Pessoas – complementos e cadastro de escalas (routes/pessoas-extra.js)

Complementos do cadastro de colaboradores e cadastros auxiliares usados no cálculo do ponto:

- **Jornada da pessoa:** horário ou escala, com histórico de vigências (de/até). É esse histórico que o cálculo lê para cada data. Toda inclusão, edição ou exclusão é resolvida sobre o histórico inteiro: a nova vigência corta as que cobre, vizinhas iguais são unidas e buracos são preenchidos. Antes de gravar, a API devolve uma **prévia com alertas (409)** que o usuário precisa confirmar.
- **Situações:** férias, afastamentos, auxílio-maternidade, aviso prévio e desligamento.
- **Tolerâncias:** de atrasos e de hora extra.
- **Escalas:** cabeçalho mais a sequência de dias (T = trabalho, F = folga, D = descanso).

Todas as rotas exigem usuário do site (`Authorization: Bearer <token>`). Nenhuma está liberada para o aparelho (`Device`). Nas rotas `/api/persons/:pk/...`, o middleware de escopo responde 403 quando o colaborador está fora das empresas liberadas para o usuário.

Formato de erro padrão deste módulo:
- **400** `{ ok:false, error }`: erro de validação, com as mensagens listadas em cada rota.
- **409** `{ ok:false, error:'Já existe um registro com esse código.' }`: violação de chave única ou duplicada no banco.
- **500** `{ ok:false, error:'Erro: <mensagem técnica>' }`: falha inesperada.

As gravações rodam em transação (BEGIN/COMMIT/ROLLBACK). Inclusões e alterações de jornada e de situações também gravam um registro no log de auditoria.

### 7.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| GET | `/api/persons/:pk/workday` | Jornada atual, histórico de vigências e alertas do histórico |
| POST | `/api/persons/:pk/workday` | Incluir uma vigência de horário/escala (com prévia/confirmação) |
| PUT | `/api/persons/:pk/workday/:id` | Editar uma vigência existente (com prévia/confirmação) |
| PUT | `/api/persons/:pk/workday` | Compatibilidade: trocar horário/escala "a partir de", com confirmação automática |
| DELETE | `/api/persons/:pk/workday/:id` | Excluir uma vigência (prévia e depois `?confirmar=1`) |
| GET | `/api/persons/:pk/situations` | Listar férias, afastamentos e desligamento do colaborador |
| POST | `/api/persons/:pk/situations` | Lançar férias, afastamento ou desligamento |
| PUT | `/api/persons/:pk/situations/:id` | Alterar um lançamento de situação |
| DELETE | `/api/persons/:pk/situations/:id` | Excluir um lançamento de situação (exclusão lógica) |
| GET | `/api/registrations/tolerances/:tipo` | Listar tolerâncias (`atrasos` ou `hextra`) |
| POST | `/api/registrations/tolerances/:tipo` | Incluir ou alterar uma tolerância |
| GET | `/api/registrations/rosters` | Listar escalas, com a quantidade de pessoas ativas em cada uma |
| GET | `/api/registrations/rosters/:id` | Detalhe de uma escala (flags e sequência de dias) |
| POST | `/api/registrations/rosters` | Cadastrar uma escala |
| PUT | `/api/registrations/rosters/:id` | Alterar uma escala |
| DELETE | `/api/registrations/rosters/:id` | Excluir uma escala (exclusão lógica; bloqueada se houver pessoas ativas) |

---

### 7.1 `GET /api/persons/:pk/workday`
- **Descrição:** devolve a jornada atual do colaborador (horário ou escala do cadastro), o histórico de vigências (do mais recente para o mais antigo) e alertas de inconsistência do histórico. Exemplos de alerta: vigência sem data final com outra posterior, buracos, sobreposições, falta de jornada desde a admissão, última vigência já encerrada.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `pk` (inteiro), id do colaborador.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):**
  - `ok` (true)
  - `tipo` (`'H'` = horário, `'E'` = escala)
  - `horarioId`, `escalaId` (ou null)
  - `admissao` (AAAA-MM-DD)
  - `periodoAberto`: início do período aberto da empresa
  - `atual`: `{ tipo, descricao, codigo }`
  - `historico[]`: `{ id, tipo, ref, descricao, ini, fim (null = em aberto), codigo }`
  - `alertas[]` (textos)
- **Erros de negócio:** 400 `Colaborador não encontrado.`

**Exemplo**

```bash
curl "http://localhost:3000/api/persons/123/workday" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "tipo": "H",
  "horarioId": 7,
  "escalaId": null,
  "admissao": "2024-01-02",
  "periodoAberto": "2026-09-01",
  "atual": { "tipo": "H", "descricao": "COMERCIAL 08-17", "codigo": 1 },
  "historico": [
    { "id": 45, "tipo": "H", "ref": 7, "descricao": "COMERCIAL 08-17", "ini": "2025-03-01", "fim": null, "codigo": 1 },
    { "id": 31, "tipo": "E", "ref": 2, "descricao": "12X36", "ini": "2024-01-02", "fim": "2025-02-28", "codigo": 2 }
  ],
  "alertas": []
}
```

Erro (400):

```json
{ "ok": false, "error": "Colaborador não encontrado." }
```

### 7.2 `POST /api/persons/:pk/workday`
- **Descrição:** inclui uma nova vigência de horário ou escala e ajusta o restante do histórico: divide, encurta, adia ou remove as vigências cobertas, une vizinhas iguais e estende vigências para cobrir buracos. Se a pessoa não tinha histórico, o horário/escala atual passa a valer desde a admissão. Quando há alertas e `confirmar` não é `true`, **nada é gravado**: a resposta é 409 com a prévia. Depois de gravar, o horário/escala do cadastro é sincronizado com a vigência de hoje.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `pk` (inteiro), id do colaborador.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `tipo` (string): `'H'` horário (padrão) ou `'E'` escala.
  - `horarioId` (inteiro): obrigatório quando `tipo = 'H'`.
  - `escalaId` (inteiro): obrigatório quando `tipo = 'E'`.
  - `ini` (string AAAA-MM-DD): início da vigência. Também aceito como `desde`.
  - `fim` (string AAAA-MM-DD, opcional): fim da vigência. Vazio = em aberto.
  - `confirmar` (boolean): `true` para gravar mesmo havendo alertas.
- **Resposta (200):**
  - `ok` (true)
  - `alertas[]`
  - `historico[]`: `{ tipo, descricao, ini, fim, nova }`
  - `mensagem`: inclui a data a partir da qual recalcular no Tratamento de ponto.
- **Resposta (409, prévia):**
  - `ok:false`
  - `confirmar:true`
  - `error:'Confira os ajustes no histórico antes de gravar.'`
  - `alertas[]`
  - `previa[]`: `{ tipo, descricao, ini, fim, nova }`
- **Erros de negócio (400):**
  - `Informe a data inicial da vigência.`
  - `Data final inválida.`
  - `Colaborador não encontrado.`
  - `Escolha um horário válido.` / `Escolha uma escala válida.`
  - `A vigência não pode começar antes da admissão (DD/MM/AAAA).`
  - `A data final não pode ser menor que a inicial.`
- **Erros de negócio (409):** prévia descrita acima.

Exemplo:

```http
POST /api/persons/123/workday
Authorization: Bearer eyJ...exemplo
Content-Type: application/json

{ "tipo": "H", "horarioId": 7, "ini": "2026-09-01", "confirmar": false }
```

```json
{
  "ok": false,
  "confirmar": true,
  "error": "Confira os ajustes no histórico antes de gravar.",
  "alertas": ["A alteração vale a partir de 01/09/2026, dentro de período já FECHADO (...)"],
  "previa": [
    { "tipo": "H", "descricao": "COMERCIAL 08-17", "ini": "2024-01-02", "fim": "2026-08-31", "nova": false },
    { "tipo": "H", "descricao": "COMERCIAL 07-16", "ini": "2026-09-01", "fim": null, "nova": true }
  ]
}
```

Repetindo a mesma chamada com `"confirmar": true`, a vigência é gravada e a resposta é `{ "ok": true, "alertas": [...], "historico": [...], "mensagem": "Vigência incluída: horário \"...\" de 01/09/2026 em diante. Recalcule a partir de 01/09/2026 no Tratamento de ponto." }`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/persons/123/workday" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "tipo": "H", "horarioId": 8, "ini": "2026-10-01", "confirmar": true }'
```

Resposta (200):

```json
{
  "ok": true,
  "alertas": [],
  "historico": [
    { "tipo": "H", "descricao": "COMERCIAL 08-17", "ini": "2024-01-02", "fim": "2026-09-30", "nova": false },
    { "tipo": "H", "descricao": "COMERCIAL 07-16", "ini": "2026-10-01", "fim": null, "nova": true }
  ],
  "mensagem": "Vigência incluída: horário \"COMERCIAL 07-16\" de 01/10/2026 em diante. Recalcule a partir de 01/10/2026 no Tratamento de ponto."
}
```

Erro (400):

```json
{ "ok": false, "error": "A vigência não pode começar antes da admissão (02/01/2024)." }
```

### 7.3 `PUT /api/persons/:pk/workday/:id`
- **Descrição:** edita uma vigência existente. Internamente, remove a vigência `id` e inclui a nova versão, com o mesmo fluxo de prévia/confirmação da rota 7.2.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:**
  - `pk` (inteiro): id do colaborador.
  - `id` (inteiro): id da vigência no histórico.
- **Query:** nenhuma.
- **Corpo (JSON):** os mesmos campos da rota 7.2 (`tipo`, `horarioId`/`escalaId`, `ini`/`desde`, `fim`, `confirmar`).
- **Resposta (200):** igual à rota 7.2. A mensagem começa com "Vigência alterada".
- **Erros de negócio:**
  - As mesmas da rota 7.2.
  - 400 `Vigência não encontrada (atualize a tela).`

**Exemplo**

```bash
curl -X PUT "http://localhost:3000/api/persons/123/workday/45" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "tipo": "H", "horarioId": 8, "ini": "2026-10-01", "fim": "2026-12-31", "confirmar": false }'
```

Resposta (409, prévia — repita com `"confirmar": true` para gravar):

```json
{
  "ok": false,
  "confirmar": true,
  "error": "Confira os ajustes no histórico antes de gravar.",
  "alertas": ["Sem jornada de 01/03/2025 a 30/09/2026: \"12X36\" foi estendido(a) para cobrir esses dias."],
  "previa": [
    { "tipo": "E", "descricao": "12X36", "ini": "2024-01-02", "fim": "2026-09-30", "nova": false },
    { "tipo": "H", "descricao": "COMERCIAL 07-16", "ini": "2026-10-01", "fim": "2026-12-31", "nova": true }
  ]
}
```

Resposta (200, com `"confirmar": true`):

```json
{
  "ok": true,
  "alertas": ["Sem jornada de 01/03/2025 a 30/09/2026: \"12X36\" foi estendido(a) para cobrir esses dias."],
  "historico": [
    { "tipo": "E", "descricao": "12X36", "ini": "2024-01-02", "fim": "2026-09-30", "nova": false },
    { "tipo": "H", "descricao": "COMERCIAL 07-16", "ini": "2026-10-01", "fim": "2026-12-31", "nova": true }
  ],
  "mensagem": "Vigência alterada: horário \"COMERCIAL 07-16\" de 01/10/2026 a 31/12/2026. Recalcule a partir de 01/10/2026 no Tratamento de ponto."
}
```

Erro (400):

```json
{ "ok": false, "error": "Vigência não encontrada (atualize a tela)." }
```

### 7.4 `PUT /api/persons/:pk/workday`
- **Descrição:** rota de compatibilidade, usada ao trocar o horário no cadastro. Inclui uma vigência "a partir de" uma data, sempre em aberto (`fim` = null) e **confirmada automaticamente** (`confirmar = true`). Devolve os alertas sem pedir confirmação.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `pk` (inteiro), id do colaborador.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `tipo` (`'H'`/`'E'`)
  - `horarioId` / `escalaId` (inteiro)
  - `ini` ou `desde` (string AAAA-MM-DD)
  - Qualquer `fim` ou `confirmar` enviado é ignorado.
- **Resposta (200):** igual à rota 7.2.
- **Erros de negócio:** os mesmos 400 da rota 7.2.

**Exemplo**

```bash
curl -X PUT "http://localhost:3000/api/persons/123/workday" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "tipo": "E", "escalaId": 2, "desde": "2026-10-01" }'
```

Resposta (200):

```json
{
  "ok": true,
  "alertas": [],
  "historico": [
    { "tipo": "H", "descricao": "COMERCIAL 08-17", "ini": "2024-01-02", "fim": "2026-09-30", "nova": false },
    { "tipo": "E", "descricao": "12X36", "ini": "2026-10-01", "fim": null, "nova": true }
  ],
  "mensagem": "Vigência incluída: escala \"12X36\" de 01/10/2026 em diante. Recalcule a partir de 01/10/2026 no Tratamento de ponto."
}
```

Erro (400):

```json
{ "ok": false, "error": "Escolha uma escala válida." }
```

### 7.5 `DELETE /api/persons/:pk/workday/:id`
- **Descrição:** exclui uma vigência e reajusta o histórico, estendendo as vigências vizinhas para cobrir o buraco. Sem `?confirmar=1`, a resposta é **sempre** 409 com a prévia. Com `?confirmar=1`, grava: a vigência removida recebe exclusão lógica e o cadastro é sincronizado.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:**
  - `pk` (inteiro): id do colaborador.
  - `id` (inteiro): id da vigência.
- **Query:** `confirmar` (string): `'1'` para efetivar a exclusão.
- **Corpo (JSON):** nenhum.
- **Resposta (200):**
  - `ok` (true)
  - `mensagem`: `Vigência excluída. Recalcule a partir de DD/MM/AAAA no Tratamento de ponto.`
  - `alertas[]`
- **Resposta (409, prévia):** `{ ok:false, confirmar:true, error:'Confira como o histórico fica antes de excluir.', alertas[], previa[] }`
- **Erros de negócio (400):**
  - `Colaborador não encontrado.`
  - `Vigência não encontrada (atualize a tela).`
  - `Esta é a única jornada do colaborador e não pode ser excluída. Para trocar, inclua uma nova vigência.`

**Exemplo**

```bash
# 1) prévia (sempre 409)
curl -X DELETE "http://localhost:3000/api/persons/123/workday/45" \
  -H "Authorization: Bearer $TOKEN"

# 2) efetiva a exclusão
curl -X DELETE "http://localhost:3000/api/persons/123/workday/45?confirmar=1" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (409, prévia):

```json
{
  "ok": false,
  "confirmar": true,
  "error": "Confira como o histórico fica antes de excluir.",
  "alertas": ["Excluída: horário \"COMERCIAL 07-16\" de 01/10/2026 em diante."],
  "previa": [
    { "tipo": "H", "descricao": "COMERCIAL 08-17", "ini": "2024-01-02", "fim": null, "nova": false }
  ]
}
```

Resposta (200, com `?confirmar=1`):

```json
{
  "ok": true,
  "mensagem": "Vigência excluída. Recalcule a partir de 01/10/2026 no Tratamento de ponto.",
  "alertas": ["Excluída: horário \"COMERCIAL 07-16\" de 01/10/2026 em diante."]
}
```

Erro (400):

```json
{ "ok": false, "error": "Esta é a única jornada do colaborador e não pode ser excluída. Para trocar, inclua uma nova vigência." }
```

### 7.6 `GET /api/persons/:pk/situations`
- **Descrição:** lista os lançamentos de situação do colaborador que não foram excluídos (férias, afastamentos, desligamento), do mais recente para o mais antigo.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `pk` (inteiro), id do colaborador.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):**
  - `ok` (true)
  - `tipos`: `['Férias','Afastado','Auxilio Maternidade','Aviso Prévio','Desligado']`
  - `items[]`: `{ id, tipo, inicio, fim, justificativa_id, justificativa, obs, dias }`. `dias` é calculado quando há início e fim.
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/persons/123/situations" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "tipos": ["Férias", "Afastado", "Auxilio Maternidade", "Aviso Prévio", "Desligado"],
  "items": [
    { "id": 88, "tipo": "Férias", "inicio": "2026-07-01", "fim": "2026-07-30", "justificativa_id": 0, "justificativa": null, "obs": "FÉRIAS 2025/2026", "dias": 30 }
  ]
}
```

### 7.7 `POST /api/persons/:pk/situations`
- **Descrição:** lança férias, afastamento, auxílio-maternidade, aviso prévio ou desligamento. Em desligamento, só a data final (data do desligamento) é usada e o cadastro é marcado como desligado. Valida sobreposição com outros lançamentos (exceto desligamento) e data anterior à admissão.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `pk` (inteiro), id do colaborador.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `tipo` (string): um dos `tipos` da rota 7.6.
  - `inicio` (string AAAA-MM-DD): obrigatório, exceto para `Desligado`.
  - `fim` (string AAAA-MM-DD): retorno previsto, ou data do desligamento.
  - `justificativa` (inteiro, opcional): id da justificativa.
  - `obs` (string, opcional): até 200 caracteres.
- **Resposta (200):**
  - `ok` (true)
  - `alertas[]`: por exemplo, férias acima de 30 dias, período já fechado, colaborador desligado antes do fim do período.
  - `mensagem`: `<Tipo> lançado(a). Recalcule de DD/MM/AAAA em diante no Tratamento de ponto para atualizar os eventos.`
- **Erros de negócio (400):**
  - `Escolha o tipo (Férias, Afastado, ...).`
  - `Informe a data inicial.`
  - `Informe a data final (retorno previsto).` / `Informe a data do desligamento.`
  - `A data inicial não pode ser maior que a final.`
  - `Colaborador não encontrado.`
  - `A data não pode ser anterior à admissão (DD/MM/AAAA).`
  - `Esse período se sobrepõe a <tipo> de DD/MM/AAAA a DD/MM/AAAA.`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/persons/123/situations" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "tipo": "Afastado", "inicio": "2026-09-14", "fim": "2026-09-18", "justificativa": 4, "obs": "ATESTADO MÉDICO" }'
```

Resposta (200):

```json
{
  "ok": true,
  "alertas": [],
  "mensagem": "Afastado lançado(a). Recalcule de 14/09/2026 em diante no Tratamento de ponto para atualizar os eventos."
}
```

Erro (400):

```json
{ "ok": false, "error": "Esse período se sobrepõe a Férias de 01/09/2026 a 30/09/2026." }
```

### 7.8 `PUT /api/persons/:pk/situations/:id`
- **Descrição:** altera um lançamento de situação, com as mesmas validações da inclusão (o próprio registro fica fora da checagem de sobreposição). Mantém o indicador de desligado do cadastro coerente. A mensagem de recálculo usa a menor data entre a versão anterior e a nova.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:**
  - `pk` (inteiro): id do colaborador.
  - `id` (inteiro): id do lançamento.
- **Query:** nenhuma.
- **Corpo (JSON):** os mesmos campos da rota 7.7.
- **Resposta (200):** `{ ok:true, alertas[], mensagem:'<Tipo> alterado(a). Recalcule de ...' }`
- **Erros de negócio:**
  - As mesmas da rota 7.7.
  - 400 `Lançamento não encontrado (atualize a tela).`

**Exemplo**

```bash
curl -X PUT "http://localhost:3000/api/persons/123/situations/88" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "tipo": "Férias", "inicio": "2026-07-01", "fim": "2026-07-20", "obs": "FÉRIAS 2025/2026" }'
```

Resposta (200):

```json
{
  "ok": true,
  "alertas": [],
  "mensagem": "Férias alterado(a). Recalcule de 01/07/2026 em diante no Tratamento de ponto para atualizar os eventos."
}
```

Erro (400):

```json
{ "ok": false, "error": "Lançamento não encontrado (atualize a tela)." }
```

### 7.9 `DELETE /api/persons/:pk/situations/:id`
- **Descrição:** exclusão lógica de um lançamento de situação. Se era um desligamento e não há outro, o colaborador volta a ficar ativo.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:**
  - `pk` (inteiro): id do colaborador.
  - `id` (inteiro): id do lançamento.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):**
  - `ok` (true)
  - `alertas[]`: avisa se o lançamento estava em período já fechado.
  - `mensagem`: `<Tipo> excluído(a).[ O colaborador volta a ficar ativo.] Recalcule de DD/MM/AAAA em diante no Tratamento de ponto.`
- **Erros de negócio:** 400 `Lançamento não encontrado (atualize a tela).`

**Exemplo**

```bash
curl -X DELETE "http://localhost:3000/api/persons/123/situations/90" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "alertas": [],
  "mensagem": "Desligado excluído(a). O colaborador volta a ficar ativo. Recalcule de 30/09/2026 em diante no Tratamento de ponto."
}
```

Erro (400):

```json
{ "ok": false, "error": "Lançamento não encontrado (atualize a tela)." }
```

### 7.10 `GET /api/registrations/tolerances/:tipo`
- **Descrição:** lista as tolerâncias não excluídas, ordenadas por código.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `tipo`: `atrasos` ou `hextra` (hora extra).
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items[] }`. Cada item tem:
  - `id`, `codigo`, `descricao`
  - `mne`, `mni`, `mns`, `mnd`: minutos de tolerância na entrada, no intervalo (refeição), na saída e na diária.
  - `mneAbate`, `mniAbate`, `mnsAbate`, `mndAbate` (boolean): quando a tolerância é ultrapassada, desconta a tolerância e conta só o excedente.
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/tolerances/atrasos" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "id": 1, "codigo": 1, "descricao": "PADRÃO 10 MIN", "mne": 5, "mneAbate": false, "mni": 5, "mniAbate": false, "mns": 5, "mnsAbate": false, "mnd": 10, "mndAbate": true }
  ]
}
```

### 7.11 `POST /api/registrations/tolerances/:tipo`
- **Descrição:** inclui uma tolerância (sem `id`) ou altera uma existente (com `id`). A alteração vale para todos que usam essa tolerância.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `tipo`: `atrasos` ou `hextra`.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `id` (inteiro, opcional): quando enviado, altera o registro.
  - `codigo` (inteiro ≥ 1)
  - `descricao` (string): até 100 caracteres.
  - `mne`, `mni`, `mns`, `mnd` (inteiro 0–240 ou vazio/null)
  - `mneAbate`, `mniAbate`, `mnsAbate`, `mndAbate` (boolean)
- **Resposta (200):** `{ ok:true, id, mensagem:'Tolerância salva. Vale para todos que usam essa tolerância.' }`
- **Erros de negócio (400):**
  - `Informe o código da tolerância.`
  - `Informe a descrição da tolerância.`
  - `Já existe uma tolerância com o código <n>.`
  - `As tolerâncias devem ficar entre 0 e 240 minutos.`
  - `Informe pelo menos uma tolerância (entrada, intervalo, saída ou diária).`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/registrations/tolerances/hextra" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "codigo": 2, "descricao": "HE TOLERÂNCIA 10 MIN", "mne": 10, "mni": null, "mns": 10, "mnd": "", "mneAbate": false, "mniAbate": false, "mnsAbate": true, "mndAbate": false }'
```

Resposta (200):

```json
{ "ok": true, "id": 5, "mensagem": "Tolerância salva. Vale para todos que usam essa tolerância." }
```

Erro (400):

```json
{ "ok": false, "error": "As tolerâncias devem ficar entre 0 e 240 minutos." }
```

### 7.12 `GET /api/registrations/rosters`
- **Descrição:** lista as escalas não excluídas, ordenadas por código, com a quantidade de pessoas ativas (não excluídas e não desligadas) que usam cada uma.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items[] }`. Cada item tem:
  - `id`, `codigo`, `descricao`
  - `inicio` (AAAA-MM-DD)
  - `trabalho`: quantidade de dias de trabalho no ciclo.
  - `descanso`: quantidade de dias de folga/descanso.
  - `pessoas` (número)
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/rosters" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "id": 2, "codigo": 2, "descricao": "12X36", "inicio": "2026-01-01", "trabalho": 1, "descanso": 1, "pessoas": 14 }
  ]
}
```

### 7.13 `GET /api/registrations/rosters/:id`
- **Descrição:** detalhe de uma escala.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro), id da escala.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, escala }`. O objeto `escala` tem:
  - `id`, `codigo`, `descricao`
  - `inicio`: 1º dia do ciclo.
  - `horasBase`
  - Flags booleanas: `dsr`, `folgaDescanso`, `adicionalNoturno`, `feriadoDiaNormal`, `domingoNormal`, `faltaEmFeriado`, `feriasDiaNormal`, `ponteCompensado`.
  - `dias[]`: `{ ordem, horario_id, tipo ('T'|'F'|'D'), horario_codigo, horario }`
- **Erros de negócio:** 400 `Escala não encontrada.`

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/rosters/2" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "escala": {
    "id": 2,
    "codigo": 2,
    "descricao": "12X36",
    "inicio": "2026-01-01",
    "horasBase": 180,
    "dsr": false,
    "folgaDescanso": true,
    "adicionalNoturno": true,
    "feriadoDiaNormal": true,
    "domingoNormal": true,
    "faltaEmFeriado": false,
    "feriasDiaNormal": false,
    "ponteCompensado": false,
    "dias": [
      { "ordem": 1, "horario_id": 12, "tipo": "T", "horario_codigo": 12, "horario": "PLANTÃO 07-19" },
      { "ordem": 2, "horario_id": null, "tipo": "F", "horario_codigo": null, "horario": null }
    ]
  }
}
```

Erro (400):

```json
{ "ok": false, "error": "Escala não encontrada." }
```

### 7.14 `POST /api/registrations/rosters`
- **Descrição:** cadastra uma escala com a sequência de dias. A quantidade de dias de trabalho e de descanso é calculada a partir da sequência. Os campos de DSR e de tabela de HE começam com os valores padrão do sistema.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `codigo` (inteiro ≥ 1)
  - `descricao` (string): até 80 caracteres, por exemplo "12x36".
  - `inicio` (string AAAA-MM-DD): 1º dia da sequência.
  - `dias[]` (2 a 60 itens): `{ tipo:'T'|'F'|'D', horarioId }`. `horarioId` é obrigatório nos dias `T`.
  - `horasBase` (inteiro)
  - Flags booleanas: `dsr`, `folgaDescanso`, `adicionalNoturno`, `feriadoDiaNormal`, `domingoNormal`, `faltaEmFeriado`, `feriasDiaNormal`, `ponteCompensado`.
- **Resposta (200):** `{ ok:true, id, mensagem:'Escala cadastrada com sucesso.' }`
- **Erros de negócio (400):**
  - `Informe o código da escala.`
  - `Informe a descrição da escala (ex.: 12x36, 6x1).`
  - `Informe a data de início do ciclo (o 1º dia da sequência).`
  - `A escala precisa ter pelo menos 2 dias na sequência.`
  - `A sequência pode ter no máximo 60 dias.`
  - `Dia <n>: escolha Trabalho, Folga ou Descanso.`
  - `Dia <n>: escolha o horário de trabalho.`
  - `A escala precisa ter pelo menos um dia de trabalho.`
  - `Já existe outra escala com o código <n>.`
- **Erros de negócio (409):** `Já existe um registro com esse código.` (violação de chave única).

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/registrations/rosters" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "codigo": 3,
    "descricao": "6x1",
    "inicio": "2026-10-05",
    "horasBase": 220,
    "dias": [
      { "tipo": "T", "horarioId": 7 }, { "tipo": "T", "horarioId": 7 }, { "tipo": "T", "horarioId": 7 },
      { "tipo": "T", "horarioId": 7 }, { "tipo": "T", "horarioId": 7 }, { "tipo": "T", "horarioId": 7 },
      { "tipo": "D" }
    ],
    "dsr": true, "folgaDescanso": false, "adicionalNoturno": false, "feriadoDiaNormal": false,
    "domingoNormal": false, "faltaEmFeriado": false, "feriasDiaNormal": false, "ponteCompensado": false
  }'
```

Resposta (200):

```json
{ "ok": true, "id": 9, "mensagem": "Escala cadastrada com sucesso." }
```

Erro (400):

```json
{ "ok": false, "error": "Já existe outra escala com o código 3." }
```

### 7.15 `PUT /api/registrations/rosters/:id`
- **Descrição:** altera a escala e regrava toda a sequência de dias: a sequência anterior é apagada e reinserida.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro), id da escala.
- **Query:** nenhuma.
- **Corpo (JSON):** os mesmos campos da rota 7.14.
- **Resposta (200):** `{ ok:true, id, mensagem:'Escala atualizada com sucesso.' }`
- **Erros de negócio:** as mesmas da rota 7.14.

**Exemplo**

```bash
curl -X PUT "http://localhost:3000/api/registrations/rosters/9" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "codigo": 3,
    "descricao": "5x2",
    "inicio": "2026-10-05",
    "horasBase": 220,
    "dias": [
      { "tipo": "T", "horarioId": 7 }, { "tipo": "T", "horarioId": 7 }, { "tipo": "T", "horarioId": 7 },
      { "tipo": "T", "horarioId": 7 }, { "tipo": "T", "horarioId": 7 },
      { "tipo": "F" }, { "tipo": "D" }
    ],
    "dsr": true
  }'
```

Resposta (200):

```json
{ "ok": true, "id": 9, "mensagem": "Escala atualizada com sucesso." }
```

Erro (400):

```json
{ "ok": false, "error": "Dia 6: escolha Trabalho, Folga ou Descanso." }
```

### 7.16 `DELETE /api/registrations/rosters/:id`
- **Descrição:** exclusão lógica da escala. Fica bloqueada se alguma pessoa ativa usa a escala.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro), id da escala.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, mensagem:'Escala excluída.' }`
- **Erros de negócio:** 400 `Não é possível excluir: <n> pessoa(s) ativa(s) usam esta escala.`

**Exemplo**

```bash
curl -X DELETE "http://localhost:3000/api/registrations/rosters/9" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Escala excluída." }
```

Erro (400):

```json
{ "ok": false, "error": "Não é possível excluir: 3 pessoa(s) ativa(s) usam esta escala." }
```

---

### 7.17 Tabelas do banco usadas

- `hs_tb_01170`
- `hs_tb_01050`
- `hs_tb_01140`
- `hs_tb_01330`
- `hs_tb_01331`
- `dt_hist_horario_fun`
- `hs_tb_01171`
- `hs_tb_01180`
- `hs_tb_01090`
- `hs_tb_01080`
- `hs_tb_01981`

### 7.18 Jobs automáticos

Nenhum.

---

## 8. Tratamento de ponto (routes/tratamento.js)

Módulo da tela "Ponto" (manutenção de marcações). Ele mostra o período de um colaborador dia a dia, com batidas, jornada, atividade, eventos calculados e abonos. Também permite incluir, desconsiderar, restaurar e excluir batidas; trocar em lote a atividade, o horário ou o parâmetro de vários dias; lançar abonos e eventos manuais; recalcular e restaurar dias; e gerar e aprovar sugestões automáticas para dias com falta de marcação (F.M.).

As alterações chamam as rotinas originais migradas para o PostgreSQL: `calculo_001` (alinhamento), `apontamento_calculo` (eventos), `calculo_002` (abono), `calculo_005` (inclusão/desconsideração de batida), `calculo_010` (importação de batidas brutas), `calculo_011` (lançamento manual) e `calculo_012` (troca de horário). Antes de usar uma rotina, o código consulta `pg_proc` para saber se ela já existe no schema atual. Se ela ainda não existe, o código usa uma gravação direta equivalente ou devolve um aviso/erro em vez de gravar errado.

O cálculo nunca vai além de **hoje**: o fim do período é limitado à data atual. Toda alteração roda numa transação (`BEGIN`/`COMMIT`/`ROLLBACK`) e, no fim, recalcula os dias afetados.

**Como cada dia fica gravado em `hs_tb_01310` (campo `st_tip_01310`):**

| Tipo | Significado |
|---|---|
| `O` | Batida original do relógio |
| `I` | Batida incluída manualmente |
| `D` | Batida original desconsiderada |
| `F` | F.M. (falta de marcação) gerada pelo cálculo |
| `X` | Linha de controle do dia (`dt_data` = dia às 23:59:59): atividade, horário e parâmetro do dia |
| `Y`, `P`, `>`, `<` | Batida incluída pela rotina original que passa da virada do horário. Na API ela aparece como `I` |

**Atividades (códigos):** 1 Dia normal, 2 Férias, 3 Afastamento, 4 Desligado, 5 Folga, 6 Compensado, 7 Ponte, 8 Descanso, 9 Feriado, 10 Crédito de compensação, 11 Maternidade.

**Regras comuns a todas as rotas do módulo:**
- Todas exigem um usuário do site (`Authorization: Bearer <token>`). Nenhuma delas está na lista de rotas liberadas para aparelho (`Device`). Nenhuma rota exige master.
- O middleware de escopo devolve **403** quando `empresa`, `pk` ou `pessoas` (na query ou no corpo) ou o `:id` de `/api/timesheet/punches/:id/...` apontam para fora das empresas liberadas ao usuário. As mensagens são "Seu usuário não tem acesso a este colaborador (é de outra empresa)." e "Seu usuário não tem acesso a esta empresa.".
- Erro de validação: **400** `{ ok:false, error:'<mensagem>' }`. Erro inesperado: **500** `{ ok:false, error:'Erro: <e.message>' }`.
- Datas sempre no formato `AAAA-MM-DD`. O período tem no máximo **62 dias**.
- Mensagens de validação de período usadas por várias rotas:
  - "Informe as datas inicial e final."
  - "A data inicial não pode ser maior que a final."
  - "Período muito grande (N dias). Use até 62 dias por vez."
- Mensagens de validação da lista de dias (`datas`):
  - "Selecione pelo menos um dia (marque a caixinha ao lado da data)."
  - "Selecione no máximo 62 dias por vez."
- "Colaborador não encontrado." é devolvida com 400 quando o `pk` não existe, nas rotas que leem o cadastro da pessoa.

**Função exportada `montarGrade(pool, pk, ini, fim, verDesconsideradas)`:** o módulo devolve `{ montarGrade, pessoa, importarPendentes }`. A `montarGrade` monta a grade dia a dia de um colaborador. Ela é usada pela rota `/api/timesheet/grid` e também pelos relatórios (espelho de ponto), documentos e rotinas.

Se `ini`/`fim` não forem informados, ela usa o período de apuração da empresa. Se esse período já venceu, ela avança o período, no mesmo formato, até o que contém hoje. O período é validado (máximo de 62 dias).

Para cada dia, a função calcula:
- o status (`ok`, `nao_calculado`, `folga`, `feriado`, `ferias`, `afastamento`, `desligado`, `falta`, `alerta`);
- a jornada prevista do horário para aquele dia da semana;
- as batidas, com o tipo, o deslocamento de dia (-1/0/1), o relógio (série) e, quando houver, o local GPS da batida feita pelo app (`loc_batidas_api`);
- os eventos do dia, somados nas colunas configuradas para o parâmetro da pessoa (`hs_tb_01380..01383`). Os eventos que não estão em nenhuma coluna vão para "outros";
- os eventos que vêm de abono e de lançamento manual, somados ao evento de destino/lançado;
- o abono do dia (total e motivo).

Ela também devolve os totais por coluna e de "outros", se o motor de cálculo está disponível (`motorDisponivel`) e se o mês do fim do período já foi fechado (`jaFechado`, consulta em `hs_tb_01323` com tipo `B`).

### 8.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| GET | `/api/timesheet/employees` | Lista colaboradores para navegação na tela (busca por nome/crachá) |
| GET | `/api/timesheet/grid` | Carrega a grade do período de um colaborador (importa batidas pendentes antes) |
| POST | `/api/timesheet/punches` | Inclui batidas manuais num dia |
| POST | `/api/timesheet/punches/:id/:acao` | Desconsidera, restaura ou exclui uma batida |
| POST | `/api/timesheet/days/:campo` | Troca em lote a atividade, o horário ou o parâmetro dos dias marcados |
| POST | `/api/timesheet/allowance` | Lança abono (rotina `calculo_002`) nos dias marcados |
| POST | `/api/timesheet/posting` | Lança evento manual (rotina `calculo_011`) nos dias marcados |
| POST | `/api/timesheet/calculate` | Recalcula um período do colaborador |
| POST | `/api/timesheet/restore` | Desfaz alterações manuais dos dias marcados e recalcula |
| GET | `/api/timesheet/suggestions` | Gera sugestões de batidas para dias com falta de marcação |
| POST | `/api/timesheet/suggestions/approve` | Grava as sugestões aprovadas |
| GET | `/api/timesheet/options` | Listas auxiliares (horários, parâmetros, eventos, justificativas, atividades, status do motor) |

### 8.1 `GET /api/timesheet/employees`
- **Descrição:** lista os colaboradores não excluídos, em ordem de nome, para navegar com as setas na tela. Só traz empresas do escopo do usuário (`req.empresas`).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:**
  - `q` (string, opcional) — trecho do nome (ILIKE) ou crachá exato.
  - `empresa` (int, opcional) — filtra por empresa.
  - `desligados` (`"1"`, opcional) — inclui desligados.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items:[ { pk, nome, cracha, empresa, desligado } ] }`.
- **Erros de negócio:** 403 de escopo (empresa); 500.

**Exemplo**

```bash
curl "http://localhost:3000/api/timesheet/employees?q=EXEMPLO&empresa=1" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "pk": 123, "nome": "ANA EXEMPLO DA SILVA", "cracha": 1001, "empresa": "EMPRESA EXEMPLO LTDA", "desligado": false },
    { "pk": 124, "nome": "JOÃO EXEMPLO SOUZA", "cracha": 1002, "empresa": "EMPRESA EXEMPLO LTDA", "desligado": false }
  ]
}
```

### 8.2 `GET /api/timesheet/grid`
- **Descrição:** carrega a grade do período de um colaborador. Antes de montar a grade, se `ini` e `fim` forem válidos e a rotina `calculo_010` existir, importa as batidas brutas ainda não trazidas (relógio/web/app). Se entrou alguma batida nova, roda `calculo_001` (alinhamento) até hoje. Falhas nessa importação só vão para o log e não impedem a resposta. Depois chama `montarGrade` (ver acima).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:**
  - `pk` (int, obrigatório) — id do colaborador.
  - `ini` (date, opcional) — início do período.
  - `fim` (date, opcional) — fim do período. Sem `ini`/`fim`, usa o período aberto da empresa.
  - `desconsideradas` (`"1"`, opcional) — também mostra as batidas desconsideradas (`D`).
- **Resposta (200):** `{ ok, periodo:{ini,fim}, motorDisponivel, jaFechado, colaborador:{...}, colunas, totais, outrosTotais, atividades, dias:[...] }`.
  - `colaborador`: `pk`, `nome`, `cracha`, `folha`, `empresa`, `empresaId`, `desligado`, `periodoEmpresa:{ini,fim}`, `admissao`.
  - `colunas`: títulos das colunas.
  - `totais`: total de cada coluna em HH:MM.
  - `outrosTotais`: `[{descricao,total}]`.
  - `atividades`: mapa código → nome.
  - Cada item de `dias` traz:
    - `data`, `diaSemana`, `dsm`, `status`, `jornada`, `horario`, `atividade`, `atividadeNome`, `parametro`, `parametroId`;
    - `marcas:[{id,hora,tipo,deslocamento,relogio,local}]`;
    - `eventos`: valores por coluna, em HH:MM ou `null`;
    - `outros:[{codigo,descricao,total}]`;
    - `eventosDia:[{id,codigo,descricao,minutos,total,origem}]`, com `origem` `calculo`, `abono` ou `lancamento`;
    - `abono:{total,motivo}|null`.
- **Erros de negócio:** 400 "Escolha um colaborador."; 400 "Colaborador não encontrado."; 400 com as mensagens de período; 403 de escopo; 500.

Exemplo:

```http
GET /api/timesheet/grid?pk=123&ini=2026-09-01&fim=2026-09-30 HTTP/1.1
Authorization: Bearer eyJ...exemplo
```

```json
{
  "ok": true,
  "periodo": { "ini": "2026-09-01", "fim": "2026-09-30" },
  "motorDisponivel": true,
  "jaFechado": false,
  "colaborador": { "pk": 123, "nome": "FULANO DE TAL", "cracha": 1001, "folha": 55, "empresa": "EMPRESA EXEMPLO LTDA", "empresaId": 1, "desligado": false,
    "periodoEmpresa": { "ini": "2026-09-01", "fim": "2026-09-30" }, "admissao": "2020-01-02" },
  "colunas": ["Normais", "Extras", "Faltas"],
  "totais": ["176:00", "02:30", null],
  "outrosTotais": [],
  "atividades": { "1": "Dia normal", "5": "Folga" },
  "dias": [
    { "data": "2026-09-01", "diaSemana": "Terça-Feira", "dsm": 2, "status": "ok", "jornada": "08:00 - 17:00",
      "horario": 1, "atividade": 1, "atividadeNome": "Dia normal", "parametro": 1, "parametroId": 1,
      "marcas": [ { "id": 9001, "hora": "08:00", "tipo": "O", "deslocamento": 0, "relogio": "000000000000001", "local": null } ],
      "eventos": ["08:00", null, null], "outros": [],
      "eventosDia": [ { "id": 1, "codigo": 1, "descricao": "NORMAIS", "minutos": 480, "total": "08:00", "origem": "calculo" } ],
      "abono": null }
  ]
}
```

**Exemplo**

```bash
curl "http://localhost:3000/api/timesheet/grid?pk=123&ini=2026-09-01&fim=2026-09-30" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "periodo": { "ini": "2026-09-01", "fim": "2026-09-30" },
  "motorDisponivel": true,
  "jaFechado": false,
  "colaborador": {
    "pk": 123, "nome": "ANA EXEMPLO DA SILVA", "cracha": 1001, "folha": 55,
    "empresa": "EMPRESA EXEMPLO LTDA", "empresaId": 1, "desligado": false,
    "periodoEmpresa": { "ini": "2026-09-01", "fim": "2026-09-30" },
    "admissao": "2024-01-02"
  },
  "colunas": ["Normais", "Extras", "Atrasos"],
  "totais": ["168:00", "01:10", "00:15"],
  "outrosTotais": [{ "descricao": "ADICIONAL NOTURNO", "total": "00:30" }],
  "atividades": { "1": "Dia normal", "2": "Férias", "3": "Afastamento", "4": "Desligado", "5": "Folga", "6": "Compensado", "7": "Ponte", "8": "Descanso", "9": "Feriado", "10": "Crédito de compensação", "11": "Maternidade" },
  "dias": [
    {
      "data": "2026-09-01",
      "diaSemana": "Terça-Feira",
      "dsm": 2,
      "status": "ok",
      "jornada": "08:00 - 17:00",
      "horario": 1,
      "atividade": 1,
      "atividadeNome": "Dia normal",
      "parametro": 1,
      "parametroId": 1,
      "marcas": [
        { "id": 9001, "hora": "07:58", "tipo": "O", "deslocamento": 0, "relogio": "00000000000000001", "local": null },
        { "id": 9002, "hora": "12:00", "tipo": "O", "deslocamento": 0, "relogio": "00000000000000001", "local": null },
        { "id": 9003, "hora": "13:00", "tipo": "I", "deslocamento": 0, "relogio": null, "local": null },
        { "id": 9004, "hora": "17:10", "tipo": "O", "deslocamento": 0, "relogio": null, "local": { "lat": -23.5, "lng": -46.6, "precisao": 12 } }
      ],
      "eventos": ["08:00", "00:10", null],
      "outros": [],
      "eventosDia": [
        { "id": 1, "codigo": 1, "descricao": "NORMAIS", "minutos": 480, "total": "08:00", "origem": "calculo" },
        { "id": 5, "codigo": 5, "descricao": "HORAS EXTRAS 50%", "minutos": 10, "total": "00:10", "origem": "calculo" }
      ],
      "abono": null
    }
  ]
}
```

Erro (400):

```json
{ "ok": false, "error": "Período muito grande (92 dias). Use até 62 dias por vez." }
```

### 8.3 `POST /api/timesheet/punches`
- **Descrição:** inclui uma ou mais batidas manuais num dia. Antes, garante que o dia tenha a linha de controle `X`, criando-a se precisar com atividade 1 e o horário/parâmetro do cadastro.
  - Se a rotina `calculo_005` existir, cada batida é gravada por ela, com tipo `I` (mesmo dia), `>` (dia seguinte) ou `<` (dia anterior). A rotina grava log e gera a F.M. de novo.
  - Se a rotina não existir, a batida é gravada direto como `I`, com série `WEB`, e as F.M. (`F`) do dia são apagadas.
  - No fim, o dia é recalculado.
- **Quem pode chamar:** site (Bearer).
- **Corpo (JSON):**
  - `pk` (int) — colaborador.
  - `data` (date) — dia do ponto.
  - `horas` (array) — `[{ hora:"HH:MM", deslocamento:-1|0|1 }]`. O deslocamento indica dia anterior, mesmo dia ou dia seguinte; o padrão é 0.
  - `justificativa` (int, opcional) — id da justificativa. Só é usada na gravação direta, sem `calculo_005`.
- **Resposta (200):** `{ ok:true, mensagem:'N batida(s) incluída(s).', recalculado:boolean, aviso?:string }`.
  - O `aviso` aparece quando o motor de cálculo ainda não foi migrado ("Alteração gravada. O cálculo automático será liberado quando a migração do motor de cálculo terminar; até lá os eventos do dia não são atualizados.") ou quando o dia é futuro ("Dia futuro: nada a calcular.").
- **Erros de negócio (400):**
  - "Informe colaborador e data."
  - "Digite pelo menos uma hora (ex.: 08:00)."
  - `Hora inválida: "<hora>". Use HH:MM, por exemplo 08:00.`
  - "Já existe uma batida às HH:MM nesse dia."
  - "Colaborador não encontrado."
- **Outros erros:** 403 de escopo; 500.

Exemplo:

```http
POST /api/timesheet/punches HTTP/1.1
Authorization: Bearer eyJ...exemplo
Content-Type: application/json

{ "pk": 123, "data": "2026-09-01", "horas": [ { "hora": "12:00", "deslocamento": 0 }, { "hora": "13:00", "deslocamento": 0 } ] }
```

```json
{ "ok": true, "mensagem": "2 batida(s) incluída(s).", "recalculado": true }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/timesheet/punches" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "pk": 123, "data": "2026-09-01", "horas": [ { "hora": "12:00", "deslocamento": 0 }, { "hora": "13:00", "deslocamento": 0 } ] }'
```

Resposta (200):

```json
{ "ok": true, "mensagem": "2 batida(s) incluída(s).", "recalculado": true }
```

Erro (400):

```json
{ "ok": false, "error": "Já existe uma batida às 12:00 nesse dia." }
```

### 8.4 `POST /api/timesheet/punches/:id/:acao`
- **Descrição:** aplica uma ação a uma batida e depois recalcula o dia dela.
  - `desconsiderar`: só vale para batida do relógio (`O`), que passa a `D`. Usa `calculo_005` com tipo `D` quando a rotina existe; senão, um UPDATE.
  - `restaurar`: a batida `D` volta a `O` e é gravado um log em `hs_tb_01981`.
  - `excluir`: só vale para batida incluída. Usa `calculo_005` com tipo `E` ou faz DELETE direto.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:**
  - `id` (int) — `pk_id_01310` da batida.
  - `acao` — `desconsiderar`, `restaurar` ou `excluir`.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, mensagem:'Batida desconsiderada.' | 'Batida restaurada.' | 'Batida excluída.', recalculado, aviso? }`.
- **Erros de negócio (400):**
  - "Batida não encontrada. Atualize a tela."
  - 'Batida incluída manualmente: use "Excluir" em vez de desconsiderar.'
  - "Só batidas do relógio podem ser desconsideradas."
  - "Essa batida não está desconsiderada."
  - 'Batidas do relógio não podem ser excluídas (exigência da Portaria 671). Use "Desconsiderar".'
- **Outros erros:** 403 de escopo (o `:id` pertence a colaborador de outra empresa); 500.

Exemplo:

```http
POST /api/timesheet/punches/9001/desconsiderar HTTP/1.1
Authorization: Bearer eyJ...exemplo
```

```json
{ "ok": true, "mensagem": "Batida desconsiderada.", "recalculado": true }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/timesheet/punches/9001/desconsiderar" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Batida desconsiderada.", "recalculado": true }
```

Erro (400):

```json
{ "ok": false, "error": "Batidas do relógio não podem ser excluídas (exigência da Portaria 671). Use \"Desconsiderar\"." }
```

### 8.5 `POST /api/timesheet/days/:campo`
- **Descrição:** troca a atividade, o horário ou o parâmetro de vários dias de uma vez. Para cada dia:
  - garante a linha de controle `X`;
  - para atividade e horário, registra a troca em `hs_tb_01315` (tabela de alterações do dia que o `calculo_001` respeita);
  - aplica a troca. No horário, usa `calculo_012` com tipo `H` se a rotina existir. Nos demais casos, faz UPDATE no controle e nas batidas do dia.

  No fim, recalcula do primeiro ao último dia.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `campo` — `atividade`, `horario` ou `parametro`.
- **Corpo (JSON):**
  - `pk` (int) — colaborador.
  - `datas` (array de date) — dias marcados.
  - `valor` (int) — código da atividade (1–11), código do horário (`cd_codigo`) ou id do parâmetro (`pk_id_01120`).
- **Resposta (200):** `{ ok:true, mensagem:'<Atividade|Horário|Parâmetro> alterado em N dia(s).', recalculado, aviso? }`.
- **Erros de negócio (400):**
  - "Escolha um colaborador."
  - As mensagens de `datas`.
  - "Escolha a atividade."
  - "Escolha um horário válido."
  - "Escolha um parâmetro válido."
- **Outros erros:** 403 de escopo; 500.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/timesheet/days/atividade" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "pk": 123, "datas": ["2026-09-07", "2026-09-08"], "valor": 7 }'
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Atividade alterado em 2 dia(s).", "recalculado": true }
```

Erro (400):

```json
{ "ok": false, "error": "Selecione pelo menos um dia (marque a caixinha ao lado da data)." }
```

### 8.6 `POST /api/timesheet/allowance`
- **Descrição:** lança abono nos dias marcados pela rotina original `calculo_002`, chamada uma vez por dia. Há dois tipos:
  - `T`: abona todo o evento de origem do dia (`integral: true`);
  - `P`: abona só as horas informadas.

  As horas abonadas vão para o evento de destino.
- **Quem pode chamar:** site (Bearer).
- **Corpo (JSON):**
  - `pk` (int) — colaborador.
  - `datas` (array de date) — dias marcados.
  - `eventoOrigem` (int) — evento a abonar (ex.: faltas, atrasos).
  - `eventoDestino` (int) — evento que recebe as horas abonadas.
  - `justificativa` (int, opcional) — id da justificativa.
  - `integral` (boolean) — `true` abona o dia inteiro.
  - `horas` (string `H:MM`/`HH:MM`) — obrigatório quando `integral` não é `true`.
- **Resposta (200):** `{ ok:true, mensagem:'Abono lançado em N dia(s).', recalculado:true }`.
- **Erros de negócio (400):**
  - "Escolha um colaborador."
  - As mensagens de `datas`.
  - "Escolha o evento a abonar (ex.: Faltas, Atrasos)."
  - "Escolha o evento de abono (para onde vão as horas abonadas)."
  - 'Informe as horas a abonar (HH:MM) ou marque "abonar o dia inteiro".'
  - "As horas a abonar precisam ser maiores que zero."
  - "A rotina de abono ainda está em migração."
- **Outros erros:** 403 de escopo; 500.

Exemplo:

```http
POST /api/timesheet/allowance HTTP/1.1
Authorization: Bearer eyJ...exemplo
Content-Type: application/json

{ "pk": 123, "datas": ["2026-09-02"], "eventoOrigem": 3, "eventoDestino": 20, "justificativa": 4, "integral": false, "horas": "01:30" }
```

```json
{ "ok": true, "mensagem": "Abono lançado em 1 dia(s).", "recalculado": true }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/timesheet/allowance" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "pk": 123, "datas": ["2026-09-02"], "eventoOrigem": 3, "eventoDestino": 20, "justificativa": 4, "integral": false, "horas": "01:30" }'
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Abono lançado em 1 dia(s).", "recalculado": true }
```

Erro (400):

```json
{ "ok": false, "error": "Informe as horas a abonar (HH:MM) ou marque \"abonar o dia inteiro\"." }
```

### 8.7 `POST /api/timesheet/posting`
- **Descrição:** lança um valor manual de um evento nos dias marcados, pela rotina `calculo_011` (uma chamada por dia).
- **Quem pode chamar:** site (Bearer).
- **Corpo (JSON):**
  - `pk` (int) — colaborador.
  - `datas` (array de date) — dias marcados.
  - `evento` (int) — id do evento (`hs_tb_01100`).
  - `horas` (string `HHH:MM`, até 3 dígitos de hora) — valor a lançar.
- **Resposta (200):** `{ ok:true, mensagem:'Lançamento feito em N dia(s).', recalculado:true }`.
- **Erros de negócio (400):**
  - "Escolha um colaborador."
  - As mensagens de `datas`.
  - "Escolha o evento."
  - "Informe as horas (HH:MM)."
  - "A rotina de lançamento manual ainda está em migração (onda 1). Tente novamente em breve."
  - "Evento não encontrado."
- **Outros erros:** 403 de escopo; 500.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/timesheet/posting" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "pk": 123, "datas": ["2026-09-15", "2026-09-16"], "evento": 12, "horas": "02:00" }'
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Lançamento feito em 2 dia(s).", "recalculado": true }
```

Erro (400):

```json
{ "ok": false, "error": "Evento não encontrado." }
```

### 8.8 `POST /api/timesheet/calculate`
- **Descrição:** importa as batidas pendentes e recalcula o período com `calculo_001` + `apontamento_calculo`, mantendo os abonos. O cálculo vai no máximo até hoje.
- **Quem pode chamar:** site (Bearer).
- **Corpo (JSON):**
  - `pk` (int) — colaborador.
  - `ini` (date) — início do período.
  - `fim` (date) — fim do período (máximo de 62 dias).
- **Resposta (200):** `{ ok:true, mensagem:'Período recalculado.', recalculado, aviso? }`.
- **Erros de negócio (400):**
  - "Escolha um colaborador."
  - As mensagens de período.
  - "O motor de cálculo ainda está em migração. Os eventos mostrados são os últimos calculados pelo sistema anterior."
- **Outros erros:** 403 de escopo; 500.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/timesheet/calculate" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "pk": 123, "ini": "2026-09-01", "fim": "2026-09-30" }'
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Período recalculado.", "recalculado": true }
```

Erro (400):

```json
{ "ok": false, "error": "O motor de cálculo ainda está em migração. Os eventos mostrados são os últimos calculados pelo sistema anterior." }
```

### 8.9 `POST /api/timesheet/restore`
- **Descrição:** desfaz as alterações manuais dos dias marcados e recalcula. Usa `calculo_001` com as opções de limpeza e depois `apontamento_calculo`. O período recalculado vai do primeiro ao último dia marcado.
- **Quem pode chamar:** site (Bearer).
- **Corpo (JSON):**
  - `pk` (int) — colaborador.
  - `datas` (array de date) — dias marcados.
  - `opcoes` (objeto) — booleanos que dizem o que restaurar:
    - `batidas`: remove as batidas incluídas;
    - `horario`;
    - `atividade`;
    - `virada`;
    - `parametro`;
    - `abonos`: quando `true`, os abonos **não** são mantidos.
- **Resposta (200):** `{ ok:true, mensagem:'Dias restaurados e recalculados.', recalculado, aviso? }`.
- **Erros de negócio (400):**
  - "Escolha um colaborador."
  - As mensagens de `datas`.
  - "Marque o que deseja restaurar (batidas incluídas, horário, atividade...)."
  - "A restauração usa o motor de cálculo, que ainda está em migração."
- **Outros erros:** 403 de escopo; 500.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/timesheet/restore" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "pk": 123, "datas": ["2026-09-01", "2026-09-02"], "opcoes": { "batidas": true, "horario": false, "atividade": true, "virada": false, "parametro": false, "abonos": false } }'
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Dias restaurados e recalculados.", "recalculado": true }
```

Erro (400):

```json
{ "ok": false, "error": "Marque o que deseja restaurar (batidas incluídas, horário, atividade...)." }
```

### 8.10 `GET /api/timesheet/suggestions`
- **Descrição:** sugestão "inteligente" de batidas para os dias normais (atividade 1 ou sem controle) que têm F.M. ou número ímpar de batidas válidas e pelo menos uma batida. Os passos são:
  1. Batidas a até 5 minutos da anterior são tratadas como repetidas, e a sugestão é desconsiderar a do relógio.
  2. As batidas existentes são encaixadas nos horários previstos, respeitando a ordem do dia.
  3. As batidas que faltam são completadas pelo horário previsto, pela duração do intervalo previsto ou pelo costume do almoço da pessoa. O costume é a mediana dos últimos 60 dias com 4 batidas, usada quando há pelo menos 5 dias e fica a até 90 minutos do previsto. Também pode haver ajuste para completar a carga do dia.
  4. Nenhuma batida sugerida fica fora de ordem.

  Se o motor existir e `simular` não for `0`, cada opção é simulada com o próprio cálculo, numa transação desfeita no fim (SAVEPOINT/ROLLBACK). A rota escolhe a opção que fecha o dia sem atraso, falta ou hora extra, com até 3 ajustes finos. Nada fica gravado.
- **Quem pode chamar:** site (Bearer).
- **Query:**
  - `pk` (int, obrigatório) — colaborador.
  - `ini`, `fim` (date, opcionais) — período; o padrão é o mesmo da grade.
  - `simular` (`"0"` desliga a simulação; padrão `"1"`).
- **Resposta (200):** `{ ok:true, periodo:{ini,fim}, sugestoes:[...], costume:{saida,dias}|null, simulado:boolean }`.
  - Cada item de `sugestoes` traz `data`, `diaSemana`, `jornada`, `existentes:[HH:MM]`, `incluir`, `desconsiderar` e `resultado:{ok,texto}|null`.
  - `incluir:[{hora,deslocamento,motivo,j}]`.
  - `desconsiderar:[{id,hora,motivo}]`.
- **Erros de negócio:** 400 "Escolha um colaborador."; 400 com as mensagens de período; 400 "Colaborador não encontrado."; 403 de escopo; 500.

**Exemplo**

```bash
curl "http://localhost:3000/api/timesheet/suggestions?pk=123&ini=2026-09-01&fim=2026-09-30" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "periodo": { "ini": "2026-09-01", "fim": "2026-09-30" },
  "sugestoes": [
    {
      "data": "2026-09-03",
      "diaSemana": "Quinta-Feira",
      "jornada": "08:00 - 17:00",
      "existentes": ["07:59", "12:02", "17:01"],
      "incluir": [
        { "hora": "13:02", "deslocamento": 0, "motivo": "mantém o intervalo previsto (01:00)", "j": 2 }
      ],
      "desconsiderar": [],
      "resultado": { "ok": true, "texto": "fecha o dia sem atraso e sem hora extra" }
    }
  ],
  "costume": { "saida": 720, "dias": 18 },
  "simulado": true
}
```

Erro (400):

```json
{ "ok": false, "error": "Escolha um colaborador." }
```

### 8.11 `POST /api/timesheet/suggestions/approve`
- **Descrição:** grava as sugestões aprovadas.
  - As batidas a desconsiderar são aceitas só se forem do colaborador e do dia, e do tipo `O`. São processadas via `calculo_005` com tipo `D` ou por UPDATE.
  - As batidas a incluir são gravadas via `calculo_005` com tipo `I`/`>` ou por INSERT com série `SUGESTAO`. Batidas que já existem são ignoradas.
  - Itens com data inválida são ignorados.
  - No fim, recalcula do primeiro ao último dia aprovado.
- **Quem pode chamar:** site (Bearer).
- **Corpo (JSON):**
  - `pk` (int) — colaborador.
  - `itens` (array) — `[{ data, incluir:[{hora,deslocamento}], desconsiderar:[id | {id}] }]`. O `deslocamento` aceita só 0 ou 1.
- **Resposta (200):** `{ ok:true, mensagem:'N batida(s) incluída(s)[ e M repetida(s) desconsiderada(s)] a partir das sugestões.', recalculado?, aviso? }`.
- **Erros de negócio:** 400 "Nenhuma sugestão selecionada."; 400 "Hora inválida na sugestão: <hora>"; 403 de escopo; 500.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/timesheet/suggestions/approve" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "pk": 123, "itens": [ { "data": "2026-09-03", "incluir": [ { "hora": "13:02", "deslocamento": 0 } ], "desconsiderar": [ { "id": 9105 } ] } ] }'
```

Resposta (200):

```json
{ "ok": true, "mensagem": "1 batida(s) incluída(s) e 1 repetida(s) desconsiderada(s) a partir das sugestões.", "recalculado": true }
```

Erro (400):

```json
{ "ok": false, "error": "Nenhuma sugestão selecionada." }
```

### 8.12 `GET /api/timesheet/options`
- **Descrição:** listas auxiliares da tela e situação das rotinas migradas.
- **Quem pode chamar:** site (Bearer).
- **Query:** nenhuma.
- **Resposta (200):** `{ ok:true, horarios, parametros, eventos, justificativas, atividades, motor }`.
  - `horarios:[{codigo,descricao}]`.
  - `parametros:[{id,codigo,descricao}]`.
  - `eventos:[{id,codigo,descricao}]`.
  - `justificativas:[{id,codigo,descricao}]`.
  - `atividades`: mapa código → nome.
  - `motor:{ calculo, abono, lancamento }` (booleanos).
- **Erros de negócio:** 500.

**Exemplo**

```bash
curl "http://localhost:3000/api/timesheet/options" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "horarios": [{ "codigo": 1, "descricao": "COMERCIAL 08-17" }],
  "parametros": [{ "id": 1, "codigo": 1, "descricao": "PARÂMETRO PADRÃO" }],
  "eventos": [{ "id": 1, "codigo": 1, "descricao": "NORMAIS" }],
  "justificativas": [{ "id": 4, "codigo": 4, "descricao": "ATESTADO MÉDICO" }],
  "atividades": { "1": "Dia normal", "2": "Férias", "3": "Afastamento", "4": "Desligado", "5": "Folga", "6": "Compensado", "7": "Ponte", "8": "Descanso", "9": "Feriado", "10": "Crédito de compensação", "11": "Maternidade" },
  "motor": { "calculo": true, "abono": true, "lancamento": true }
}
```

### 8.13 Tabelas do banco usadas
`hs_tb_01050`, `hs_tb_01100`, `hs_tb_01120`, `hs_tb_01140`, `hs_tb_01170`, `hs_tb_01180`, `hs_tb_01310`, `hs_tb_01315`, `hs_tb_01320`, `hs_tb_01321`, `hs_tb_01322`, `hs_tb_01323`, `hs_tb_01381`, `hs_tb_01382`, `hs_tb_01383`, `hs_tb_01981`, `loc_batidas_api` e o catálogo `pg_proc`.

As rotinas chamadas também gravam em outras tabelas, que não aparecem nas queries deste arquivo. A importação de batidas brutas é feita em `routes/batida.js`.

### 8.14 Jobs automáticos
Nenhum.

---

## 9. Relatórios (routes/relatorios.js)

Módulo dos relatórios do site: espelho de ponto, fechamento, ocorrências/inconsistências, totalizador acumulado de eventos e banco de horas. Os relatórios usam as rotinas de relatório originais migradas para o PostgreSQL (`relatorio_*`, `dt_retorna_banco_horas_sintetico`). Cada relatório roda numa transação que sempre termina em `ROLLBACK`: as rotinas criam tabelas temporárias e nada fica gravado.

As rotas devolvem JSON. A montagem visual e a impressão ficam no front-end. Nenhuma rota deste arquivo gera PDF.

**Regras comuns a todas as rotas do módulo:**
- Todas exigem um usuário do site (`Authorization: Bearer <token>`). Nenhuma delas está na lista de rotas liberadas para aparelho (`Device`). Nenhuma rota exige master.
- O middleware de escopo devolve **403** quando `empresa` ou `pessoas` do corpo apontam para fora das empresas liberadas ao usuário. As mensagens são "Seu usuário não tem acesso a este colaborador (é de outra empresa)." e "Seu usuário não tem acesso a esta empresa.". Além disso, a seleção de colaboradores sempre se limita a `req.empresas`.
- Erro de validação: **400** `{ ok:false, error:'<mensagem>' }`. Erro inesperado: **500** `{ ok:false, error:'Erro ao gerar o relatório: <e.message>' }`.
- Datas sempre no formato `AAAA-MM-DD`.

**Validação do período (`ini`/`fim`):**
- "Informe a data inicial e a final."
- "A data inicial não pode ser maior que a final."
- "Período muito grande. Use até N dias." O limite N é 62 no espelho e 400 nos demais relatórios.

**Filtro de colaboradores (comum a todos os POST).** Campos do corpo:
- `empresa` (int, opcional);
- `departamento` (int, opcional);
- `cargo` (int, opcional);
- `pessoas` (array de int, opcional; vazio = todos);
- `desligados` (boolean, opcional; `true` inclui os desligados).

Colaboradores excluídos nunca entram. Erros do filtro:
- 400 "Nenhum colaborador encontrado com esses filtros."
- 400 "Os filtros trouxeram N colaboradores. Filtre por empresa/departamento (máximo 300 por vez)."

### 9.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| GET | `/api/reports/filters` | Listas para os filtros (empresas, departamentos, cargos, pessoas) |
| POST | `/api/reports/time-card` | Espelho de ponto por colaborador (grade, resumo, justificativas, banco de horas) |
| POST | `/api/reports/closure` | Fechamento do período de apuração (eventos por colaborador) |
| POST | `/api/reports/occurrences` | Ocorrências e inconsistências do período |
| POST | `/api/reports/totals` | Totalizador acumulado de eventos escolhidos |
| POST | `/api/reports/hour-bank` | Banco de horas sintético (saldo anterior, crédito, débito, saldo atual) |

### 9.1 `GET /api/reports/filters`
- **Descrição:** devolve as listas para montar os filtros dos relatórios. As empresas e pessoas são limitadas ao escopo do usuário e nenhuma lista traz registros excluídos.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho / Query / Corpo:** nenhum.
- **Resposta (200):** `{ ok:true, empresas, departamentos, cargos, pessoas }`.
  - `empresas:[{id,codigo,descricao,ini,fim}]`, em que `ini`/`fim` é o período de apuração da empresa.
  - `departamentos:[{id,codigo,descricao}]`.
  - `cargos:[{id,codigo,descricao}]`.
  - `pessoas:[{pk,nome,cracha,empresa,departamento,cargo,desligado}]`.
- **Erros de negócio:** 500.

**Exemplo**

```bash
curl "http://localhost:3000/api/reports/filters" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "empresas": [{ "id": 1, "codigo": 1, "descricao": "EMPRESA EXEMPLO LTDA", "ini": "2026-09-01", "fim": "2026-09-30" }],
  "departamentos": [{ "id": 3, "codigo": 10, "descricao": "ADMINISTRATIVO" }],
  "cargos": [{ "id": 7, "codigo": 21, "descricao": "AUXILIAR ADMINISTRATIVO" }],
  "pessoas": [
    { "pk": 123, "nome": "ANA EXEMPLO DA SILVA", "cracha": 1001, "empresa": 1, "departamento": 3, "cargo": 7, "desligado": false }
  ]
}
```

### 9.2 `POST /api/reports/time-card`
- **Descrição:** gera o espelho de ponto de cada colaborador filtrado. Para cada pessoa:
  - a grade dia a dia vem de `montarGrade` (exportada por `routes/tratamento.js`), sem as desconsideradas;
  - o cabeçalho vem de `relatorio_espelho_ponto_retorna_funcionarios`;
  - o resumo de eventos vem de `relatorio_espelho_ponto_retorna_resumo`;
  - as justificativas vêm de `relatorio_espelho_ponto_retorna_justificativas`;
  - o saldo de banco de horas vem de `relatorio_espelho_ponto_retorna_bancohoras`. O saldo é contado a partir da admissão, se ela cair dentro do período. Fica `null` se a rotina falhar ou se tudo vier zerado.
- **Quem pode chamar:** site (Bearer).
- **Corpo (JSON):** `ini` (date), `fim` (date; período de até 62 dias) e os campos do filtro de colaboradores.
- **Resposta (200):** `{ ok:true, periodo:{ini,fim}, espelhos:[...] }`. Cada espelho traz:
  - `cabecalho`: `empresa`, `cnpj`, `tipoDoc` (`CPF`/`CNPJ`), `cei`, `endereco`, `horario`, `categoria`, `nome`, `cracha`, `folha`, `admissao`, `departamento`, `cargo`, `pis`, `cpf`, `ctps`;
  - `colunas`, `totais`, `outrosTotais` e `dias`, no mesmo formato da grade do tratamento (seção 8.2);
  - `resumo:[{codigo,descricao,tipo,valor}]`;
  - `justificativas:[{data,codigo,descricao}]`;
  - `bh:{anterior,credito,debito,saldo}|null`, em minutos.
- **Erros de negócio:** 400 com as mensagens de período (máximo de 62 dias) e do filtro; 403 de escopo; 500.

Exemplo:

```http
POST /api/reports/time-card HTTP/1.1
Authorization: Bearer eyJ...exemplo
Content-Type: application/json

{ "ini": "2026-09-01", "fim": "2026-09-30", "empresa": 1, "pessoas": [123] }
```

```json
{ "ok": true, "periodo": { "ini": "2026-09-01", "fim": "2026-09-30" },
  "espelhos": [ { "cabecalho": { "empresa": "EMPRESA EXEMPLO LTDA", "nome": "FULANO DE TAL", "cpf": "000.000.000-00", "cracha": 1001, "folha": 55 },
    "colunas": ["Normais"], "totais": ["176:00"], "outrosTotais": [], "dias": [], "resumo": [], "justificativas": [], "bh": null } ] }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/reports/time-card" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "ini": "2026-09-01", "fim": "2026-09-30", "empresa": 1, "pessoas": [123] }'
```

Resposta (200):

```json
{
  "ok": true,
  "periodo": { "ini": "2026-09-01", "fim": "2026-09-30" },
  "espelhos": [
    {
      "cabecalho": {
        "empresa": "EMPRESA EXEMPLO LTDA", "cnpj": "00.000.000/0000-00", "tipoDoc": "CNPJ", "cei": "",
        "endereco": "RUA EXEMPLO, 100 - CENTRO - CIDADE EXEMPLO/SP", "horario": "1 001 – 08:00 às 17:00", "categoria": "MENSALISTA",
        "nome": "ANA EXEMPLO DA SILVA", "cracha": 1001, "folha": 55, "admissao": "2024-02-01",
        "departamento": "ADMINISTRATIVO", "cargo": "AUXILIAR ADMINISTRATIVO", "pis": "000.00000.00-0", "cpf": "000.000.000-00", "ctps": "0000000/000-0"
      },
      "colunas": ["Normais", "Extras 50%"],
      "totais": ["168:00", "02:30"],
      "outrosTotais": [],
      "dias": [],
      "resumo": [{ "codigo": 1, "descricao": "HORAS NORMAIS", "tipo": "H", "valor": 10080 }],
      "justificativas": [{ "data": "2026-09-15", "codigo": 4, "descricao": "ATESTADO MÉDICO" }],
      "bh": { "anterior": 120, "credito": 150, "debito": 30, "saldo": 240 }
    }
  ]
}
```

Erro (400):

```json
{ "ok": false, "error": "Período muito grande. Use até 62 dias." }
```

### 9.3 `POST /api/reports/closure`
- **Descrição:** relatório de fechamento do período de apuração que contém a data de referência (rotina `relatorio_fechamento`). Agrupa os eventos por colaborador.
- **Quem pode chamar:** site (Bearer).
- **Corpo (JSON):**
  - `referencia` (date) — uma data dentro do período de apuração desejado.
  - `somenteResumo` (boolean; padrão `true`) — só eventos que geram resumo.
  - `somenteFolha` (boolean; padrão `false`) — só eventos de folha.
  - Os campos do filtro de colaboradores.
- **Resposta (200):** `{ ok:true, pessoas:[...] }`.
  - Cada pessoa: `empresa`, `cnpj`, `periodo:{ini,fim}`, `departamento`, `cracha`, `folha`, `nome`, `cargo`, `situacao`, `eventos`.
  - `eventos:[{codigo,descricao,valor,tipoValor,exibicao,folha,resumo}]`. O campo `exibicao` vem em HH:MM quando o tipo é hora (`H` ou nulo); nos outros tipos vem com 2 casas decimais e vírgula.
- **Erros de negócio:** 400 "Informe uma data dentro do período de apuração que deseja ver."; 400 com as mensagens do filtro; 403 de escopo; 500.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/reports/closure" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "referencia": "2026-09-15", "somenteResumo": true, "somenteFolha": false, "empresa": 1 }'
```

Resposta (200):

```json
{
  "ok": true,
  "pessoas": [
    {
      "empresa": "EMPRESA EXEMPLO LTDA", "cnpj": "00.000.000/0000-00",
      "periodo": { "ini": "2026-09-01", "fim": "2026-09-30" },
      "departamento": "ADMINISTRATIVO", "cracha": 1001, "folha": 55, "nome": "ANA EXEMPLO DA SILVA",
      "cargo": "AUXILIAR ADMINISTRATIVO", "situacao": "ATIVO",
      "eventos": [
        { "codigo": 1, "descricao": "HORAS NORMAIS", "valor": 10080, "tipoValor": "H", "exibicao": "168:00", "folha": "001", "resumo": true }
      ]
    }
  ]
}
```

Erro (400):

```json
{ "ok": false, "error": "Informe uma data dentro do período de apuração que deseja ver." }
```

### 9.4 `POST /api/reports/occurrences`
- **Descrição:** lista as ocorrências e inconsistências do período (rotina `relatorio_001`), filtradas pelos colaboradores do filtro. A lista sai ordenada por nome e data.
- **Quem pode chamar:** site (Bearer).
- **Corpo (JSON):**
  - `ini`, `fim` (date; até 400 dias) — período.
  - `tipos` (objeto de booleanos):
    - ligados por padrão (desliga com `false`): `fm`, `falta`, `horaExtra`, `atraso`, `semJornada`, `divergencia`;
    - desligados por padrão (liga com `true`): `afastado`, `ferias`, `desligado`, `folga`, `descanso`, `feriado`.
  - `minimoHoraExtra` (int, minutos) — mínimo de hora extra para entrar no relatório.
  - `minimoAtraso` (int, minutos) — mínimo de atraso para entrar no relatório.
  - Os campos do filtro de colaboradores. `empresa` também é repassado à rotina; 0 = todas.
- **Resposta (200):** `{ ok:true, periodo:{ini,fim}, ocorrencias:[{ data, semana, empresa, departamento, cargo, pk, cracha, nome, tipo, horas }] }`. O campo `horas` vem em HH:MM ou `null`.
- **Erros de negócio:** 400 com as mensagens de período e do filtro; 403 de escopo; 500.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/reports/occurrences" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "ini": "2026-09-01", "fim": "2026-09-30", "empresa": 1, "tipos": { "fm": true, "falta": true, "horaExtra": true, "atraso": true, "feriado": false }, "minimoHoraExtra": 10, "minimoAtraso": 5 }'
```

Resposta (200):

```json
{
  "ok": true,
  "periodo": { "ini": "2026-09-01", "fim": "2026-09-30" },
  "ocorrencias": [
    { "data": "03/09/2026", "semana": "QUA", "empresa": "EMPRESA EXEMPLO LTDA", "departamento": "ADMINISTRATIVO", "cargo": "AUXILIAR ADMINISTRATIVO",
      "pk": 123, "cracha": 1001, "nome": "ANA EXEMPLO DA SILVA", "tipo": "HORA EXTRA", "horas": "01:15" }
  ]
}
```

Erro (400):

```json
{ "ok": false, "error": "Nenhum colaborador encontrado com esses filtros." }
```

### 9.5 `POST /api/reports/totals`
- **Descrição:** totaliza os eventos escolhidos por colaborador no período (rotina `relatorio_totalizador_valores`). A lista sai ordenada por empresa, departamento e nome.
- **Quem pode chamar:** site (Bearer).
- **Corpo (JSON):**
  - `ini`, `fim` (date; até 400 dias) — período.
  - `eventos` (array de int, obrigatório) — ids dos eventos.
  - `mostrarZerados` (boolean) — inclui colaboradores com todos os valores zerados.
  - Os campos do filtro de colaboradores.
- **Resposta (200):** `{ ok:true, periodo:{ini,fim}, linhas, eventos }`.
  - `linhas:[{ pk, empresa, departamento, cracha, nome, valores:{ <idEvento>: número } }]`.
  - `eventos:[{id,codigo,descricao,monetario}]`.
- **Erros de negócio:** 400 "Escolha pelo menos um evento para totalizar."; 400 com as mensagens de período e do filtro; 403 de escopo; 500.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/reports/totals" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "ini": "2026-01-01", "fim": "2026-09-30", "eventos": [5, 8], "mostrarZerados": false, "empresa": 1 }'
```

Resposta (200):

```json
{
  "ok": true,
  "periodo": { "ini": "2026-01-01", "fim": "2026-09-30" },
  "linhas": [
    { "pk": 123, "empresa": "EMPRESA EXEMPLO LTDA", "departamento": "ADMINISTRATIVO", "cracha": 1001, "nome": "ANA EXEMPLO DA SILVA", "valores": { "5": 540, "8": 2 } }
  ],
  "eventos": [
    { "id": 5, "codigo": 20, "descricao": "HORAS EXTRAS 50%", "monetario": false },
    { "id": 8, "codigo": 40, "descricao": "FALTAS", "monetario": false }
  ]
}
```

Erro (400):

```json
{ "ok": false, "error": "Escolha pelo menos um evento para totalizar." }
```

### 9.6 `POST /api/reports/hour-bank`
- **Descrição:** banco de horas sintético do período (rotina `dt_retorna_banco_horas_sintetico`), filtrado pelos colaboradores do filtro.
- **Quem pode chamar:** site (Bearer).
- **Corpo (JSON):** `ini`, `fim` (date; até 400 dias) e os campos do filtro de colaboradores. `empresa` também é repassado à rotina; 0 = todas.
- **Resposta (200):** `{ ok:true, periodo:{ini,fim}, linhas:[{ empresa, cracha, nome, departamento, cargo, saldoAnterior, credito, debito, saldoAtual, pk }] }`. Os saldos vêm como texto, já formatados pela rotina.
- **Erros de negócio:** 400 com as mensagens de período e do filtro; 403 de escopo; 500.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/reports/hour-bank" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "ini": "2026-09-01", "fim": "2026-09-30", "empresa": 1, "departamento": 3 }'
```

Resposta (200):

```json
{
  "ok": true,
  "periodo": { "ini": "2026-09-01", "fim": "2026-09-30" },
  "linhas": [
    { "empresa": "EMPRESA EXEMPLO LTDA", "cracha": 1001, "nome": "ANA EXEMPLO DA SILVA", "departamento": "ADMINISTRATIVO", "cargo": "AUXILIAR ADMINISTRATIVO",
      "saldoAnterior": "02:00", "credito": "02:30", "debito": "00:30", "saldoAtual": "04:00", "pk": 123 }
  ]
}
```

Erro (400):

```json
{ "ok": false, "error": "A data inicial não pode ser maior que a final." }
```

### 9.7 Tabelas do banco usadas
Tabelas lidas direto neste arquivo: `hs_tb_01050`, `hs_tb_01060`, `hs_tb_01100`, `hs_tb_01160` e `hs_tb_01170`.

Funções de relatório chamadas: `relatorio_espelho_ponto_retorna_funcionarios`, `relatorio_espelho_ponto_retorna_resumo`, `relatorio_espelho_ponto_retorna_justificativas`, `relatorio_espelho_ponto_retorna_bancohoras`, `relatorio_fechamento`, `relatorio_001`, `relatorio_totalizador_valores` e `dt_retorna_banco_horas_sintetico`.

O espelho também usa as tabelas da `montarGrade` (ver 8.X).

### 9.8 Jobs automáticos
Nenhum.

---

## 10. Documentos (routes/documentos.js)

Módulo de documentos para os colaboradores assinarem eletronicamente. O site (RH) publica documentos (PDF, imagem JPG/PNG convertida em PDF de 1 página, Word `.docx` convertido em HTML, ou HTML escrito/enviado) para uma lista de colaboradores — uma linha de assinatura por pessoa. O app de ponto (token do aparelho) lista, abre e **assina** o documento: desenho da assinatura + foto tirada na hora, conferida com o rosto cadastrado da pessoa. O arquivo assinado é gerado sob demanda: PDF com a assinatura carimbada no retângulo escolhido + folha de "Comprovante de assinatura eletrônica" (foto, data, aparelho, IP, localização, similaridade facial, hash SHA-256); ou HTML com o bloco de assinatura (no fim ou no marcador `{{ASSINATURA}}`) + comprovante. O módulo também oferece painel, busca com filtros e download em lote (ZIP).

As tabelas `doc_documentos_api` e `doc_assinaturas_api` são criadas automaticamente (`CREATE TABLE IF NOT EXISTS`) na primeira chamada de cada base (tenant). Documentos excluídos não são apagados: apenas arquivados (`ck_ativo = false`).

O módulo exporta ainda a função interna `publicarFechamento` (sem rota própria), usada pelo Fechamento (cap. 11) para publicar o espelho de ponto do período de cada colaborador (HTML individual por pessoa, origem `fechamento`, assinatura no fim) e até 10 anexos (PDF com assinatura na última página, retângulo padrão x 0.55 / y 0.86 / w 0.38 / h 0.09).

Erros seguem o padrão `{ ok:false, error:'mensagem' }`. Erros de negócio usam o status indicado em cada rota (400 por padrão); falhas inesperadas retornam 500 com `error: 'Erro: ' + mensagem`. O middleware de escopo (server.js) devolve 403 quando `empresa`, `pk` ou `pessoas` (query/corpo) apontam para fora das empresas liberadas ao usuário.

### 10.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| POST | `/api/documents/convert` | Pré-visualizar a conversão do arquivo antes de publicar |
| POST | `/api/documents` | Publicar um documento para colaboradores assinarem |
| GET | `/api/documents/persons` | Listar colaboradores ativos que podem ser destinatários |
| GET | `/api/documents` | Listar documentos ativos com contagem de assinaturas |
| GET | `/api/documents/panel` | Indicadores do painel de assinaturas |
| GET | `/api/documents/:id` | Detalhe de um documento e situação de cada destinatário |
| DELETE | `/api/documents/:id` | Arquivar um documento |
| GET | `/api/documents/:id/original` | Conteúdo original (PDF ou HTML) do documento |
| GET | `/api/documents/signatures/:aid/:item` | Foto, imagem da assinatura ou arquivo assinado de uma linha |
| GET | `/api/documents/filters` | Opções de filtro (empresas, departamentos, cargos) da busca |
| GET | `/api/documents/search` | Buscar linhas de assinatura por pessoa, empresa, situação, período… |
| POST | `/api/documents/batch` | Baixar em lote (ZIP) os arquivos assinados |
| GET | `/api/app/documents` | App: documentos do colaborador |
| GET | `/api/app/documents/:aid` | App: abrir um documento para leitura/assinatura |
| POST | `/api/app/documents/:aid/sign` | App: assinar com desenho + foto conferida pelo rosto |

### 10.1 `POST /api/documents/convert`
- **Descrição:** Converte o arquivo enviado sem gravar nada, para pré-visualização na tela de publicar. Regras de conversão: se vier `html` sem `base64`, usa o HTML; PDF (extensão `.pdf` ou conteúdo iniciando com `%PDF`) é validado; JPG/PNG vira PDF A4 de 1 página (retrato ou paisagem conforme a imagem, margem 20 pt); `.docx` vira HTML; `.html/.htm` é lido como HTML. Todo HTML é "limpo" (remove `<script>`, `<iframe>/<object>/<embed>`, atributos `on*` e `javascript:`).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):** `nome` (string) — nome do arquivo (a extensão define o tipo); `base64` (string) — conteúdo em base64 (aceita prefixo `data:...,`); `html` (string) — HTML digitado (usado quando não há `base64`).
- **Resposta (200):** `{ ok, tipo: 'pdf'|'html', html (string|null), pdfBase64 (string|null) }`.
- **Erros de negócio (400):** `Arquivo vazio.`; `Arquivo muito grande (máximo 15 MB).`; `PDF inválido ou protegido.`; `Word antigo (.doc) não é aceito: salve como .docx ou PDF e envie de novo.`; `Tipo de arquivo não aceito. Use PDF, Word (.docx), JPG, PNG ou HTML.`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/documents/convert" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "nome": "Termo de exemplo.pdf", "base64": "JVBERi0xLjQK...exemplo" }'
```

Resposta (200):

```json
{ "ok": true, "tipo": "pdf", "html": null, "pdfBase64": "JVBERi0xLjQK...exemplo" }
```

Erro (400):

```json
{ "ok": false, "error": "Tipo de arquivo não aceito. Use PDF, Word (.docx), JPG, PNG ou HTML." }
```

### 10.2 `POST /api/documents`
- **Descrição:** Publica um documento (converte como em 10.1) e cria uma linha de assinatura `pendente` para cada colaborador escolhido. Grava o hash SHA-256 do conteúdo e o login de quem criou. Se o usuário tiver acesso restrito a empresas, colaboradores de outras empresas são descartados silenciosamente da lista `pessoas`.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `titulo` (string, obrigatório) — até 200 caracteres.
  - `descricao` (string) — texto opcional.
  - `pessoas` (int[]) — ids (pk) dos colaboradores destinatários (duplicados são ignorados).
  - `nome`, `base64`, `html` — arquivo/conteúdo, como em 10.1.
  - `posicao` (objeto) — onde a assinatura vai:
    - PDF: `pagina` (int; `-1`/vazio = última página), `x`, `y`, `w`, `h` (frações 0–1 da página a partir do canto superior esquerdo; padrões 0.6, 0.85, 0.3, 0.08; valores fora da faixa são limitados a 0–1).
    - HTML: `html` (`'marcador'` = no lugar de `{{ASSINATURA}}`; qualquer outro valor = `'fim'`).
  - `periodo_ini`, `periodo_fim` (date `AAAA-MM-DD`) — período de referência, opcional.
  - `empresa` (int) — empresa associada, opcional.
  - `origem` (string) — padrão `manual` (o fechamento usa `fechamento`).
- **Resposta (200):** `{ ok, id, destinatarios, mensagem: 'Documento publicado para N colaborador(es) assinarem no app.' }`.
- **Erros de negócio (400):** `Informe o título do documento.`; `Escolha pelo menos um colaborador.`; e os erros de conversão de 10.1.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/documents" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "titulo": "Termo de exemplo",
    "descricao": "Leia e assine pelo app.",
    "nome": "Termo de exemplo.pdf",
    "base64": "JVBERi0xLjQK...exemplo",
    "pessoas": [123, 124],
    "posicao": { "pagina": -1, "x": 0.6, "y": 0.85, "w": 0.3, "h": 0.08 },
    "empresa": 1
  }'
```

Resposta (200):

```json
{ "ok": true, "id": 42, "destinatarios": 2, "mensagem": "Documento publicado para 2 colaborador(es) assinarem no app." }
```

Erro (400):

```json
{ "ok": false, "error": "Escolha pelo menos um colaborador." }
```

### 10.3 `GET /api/documents/persons`
- **Descrição:** Lista colaboradores ativos (não excluídos e não desligados) para escolher destinatários, com dados para filtrar na tela. Respeita as empresas liberadas ao usuário.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho / Query / Corpo:** nenhum.
- **Resposta (200):** `{ ok, items: [{ pk, nome, cracha, empresa_id, empresa, departamento, cargo, tem_face }] }` — `tem_face` indica se há rosto cadastrado (necessário para assinar no app). Ordenado por nome.
- **Erros de negócio:** nenhum específico.

**Exemplo**

```bash
curl "http://localhost:3000/api/documents/persons" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "pk": 123, "nome": "ANA EXEMPLO DA SILVA", "cracha": 1001, "empresa_id": 1, "empresa": "EMPRESA EXEMPLO LTDA",
      "departamento": "ADMINISTRATIVO", "cargo": "AUXILIAR ADMINISTRATIVO", "tem_face": true }
  ]
}
```

### 10.4 `GET /api/documents`
- **Descrição:** Lista os documentos ativos (até 500, mais recentes primeiro) com contagens das linhas de assinatura. Para usuário restrito, só conta (e só mostra documentos com) destinatários das empresas liberadas.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho / Query / Corpo:** nenhum.
- **Resposta (200):** `{ ok, items: [{ id, titulo, descricao, tipo, origem, ini, fim, criado, por, total, assinados, vistos }] }` — `vistos` = abertos no app mas ainda não assinados; `ini`/`fim` em `AAAA-MM-DD` ou `null`.
- **Erros de negócio:** nenhum específico.

**Exemplo**

```bash
curl "http://localhost:3000/api/documents" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "id": 42, "titulo": "Termo de exemplo", "descricao": "Leia e assine pelo app.", "tipo": "pdf", "origem": "manual",
      "ini": null, "fim": null, "criado": "2026-10-01T13:20:00.000Z", "por": "admin", "total": 2, "assinados": 1, "vistos": 1 }
  ]
}
```

### 10.5 `GET /api/documents/panel`
- **Descrição:** Indicadores do painel de assinaturas (documentos ativos, respeitando o escopo de empresas).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho / Query / Corpo:** nenhum.
- **Resposta (200):**
  - `totais`: `{ documentos, total, assinados, pendentes, vistos, ultimos7, pessoas_pendentes, similaridade_media }`.
  - `porPeriodo`: até 12 períodos `{ ini, fim, total, assinados }`.
  - `porDoc`: 8 documentos mais recentes `{ id, titulo, total, assinados }`.
  - `pendentes`: até 10 colaboradores com mais pendências `{ pk, nome, cracha, pendentes, mais_antigo }`.
  - `recentes`: 8 últimas assinaturas `{ aid, doc, titulo, nome, em, similaridade }`.
  - `dias`: assinaturas por dia nos últimos 14 dias `{ dia: 'AAAA-MM-DD', n }`.
- **Erros de negócio:** nenhum específico.

**Exemplo**

```bash
curl "http://localhost:3000/api/documents/panel" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "totais": { "documentos": 3, "total": 40, "assinados": 31, "pendentes": 9, "vistos": 4, "ultimos7": 12, "pessoas_pendentes": 7, "similaridade_media": 81 },
  "porPeriodo": [{ "ini": "2026-09-01", "fim": "2026-09-30", "total": 30, "assinados": 24 }],
  "porDoc": [{ "id": 42, "titulo": "Termo de exemplo", "total": 2, "assinados": 1 }],
  "pendentes": [{ "pk": 124, "nome": "JOÃO EXEMPLO SOUZA", "cracha": 1002, "pendentes": 2, "mais_antigo": "2026-09-01T10:00:00.000Z" }],
  "recentes": [{ "aid": 501, "doc": 42, "titulo": "Termo de exemplo", "nome": "ANA EXEMPLO DA SILVA", "em": "2026-10-02T11:45:00.000Z", "similaridade": 82.4 }],
  "dias": [{ "dia": "2026-10-02", "n": 5 }]
}
```

### 10.6 `GET /api/documents/:id`
- **Descrição:** Detalhe de um documento ativo e a situação de cada destinatário (pendentes primeiro, depois por nome). Para usuário restrito, só lista destinatários das empresas liberadas.
- **Quem pode chamar:** site (Bearer). Usuário com escopo de empresas só abre documento que tenha destinatário nas empresas dele (senão 404).
- **Parâmetros de caminho:** `id` (int) — id do documento.
- **Query / Corpo:** nenhum.
- **Resposta (200):** `{ ok, documento: { id, titulo, descricao, tipo, origem, arquivo, pagina, x, y, w, h, pos_html, ini, fim, criado, por }, assinaturas: [{ aid, pk, nome, cracha, status, visto, assinado, similaridade, dispositivo, geo, tem_foto }] }`.
- **Erros de negócio:** 404 `Documento não encontrado.`

**Exemplo**

```bash
curl "http://localhost:3000/api/documents/42" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "documento": {
    "id": 42, "titulo": "Termo de exemplo", "descricao": "Leia e assine pelo app.", "tipo": "pdf", "origem": "manual",
    "arquivo": "Termo de exemplo.pdf", "pagina": -1, "x": 0.6, "y": 0.85, "w": 0.3, "h": 0.08, "pos_html": null,
    "ini": null, "fim": null, "criado": "2026-10-01T13:20:00.000Z", "por": "admin"
  },
  "assinaturas": [
    { "aid": 502, "pk": 124, "nome": "JOÃO EXEMPLO SOUZA", "cracha": 1002, "status": "pendente", "visto": null, "assinado": null,
      "similaridade": null, "dispositivo": null, "geo": null, "tem_foto": false },
    { "aid": 501, "pk": 123, "nome": "ANA EXEMPLO DA SILVA", "cracha": 1001, "status": "assinado", "visto": "2026-10-02T11:40:00.000Z",
      "assinado": "2026-10-02T11:45:00.000Z", "similaridade": 82.4, "dispositivo": "Tablet Recepção", "geo": "-23.55052, -46.63331 (±12 m)", "tem_foto": true }
  ]
}
```

Erro (404):

```json
{ "ok": false, "error": "Documento não encontrado." }
```

### 10.7 `DELETE /api/documents/:id`
- **Descrição:** Arquiva o documento (`ck_ativo = false`): some das listas e do app; nada é apagado.
- **Quem pode chamar:** site (Bearer). Usuário com escopo: 404 se nenhum destinatário for das empresas dele; 403 se algum destinatário for de empresa que ele não acessa (só quem acessa todas pode arquivar).
- **Parâmetros de caminho:** `id` (int).
- **Query / Corpo:** nenhum.
- **Resposta (200):** `{ ok: true }` (também quando o id não existe).
- **Erros de negócio:** nenhum específico.

**Exemplo**

```bash
curl -X DELETE "http://localhost:3000/api/documents/42" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true }
```

Erro (403):

```json
{ "ok": false, "error": "Este documento também foi enviado a colaboradores de empresas que você não acessa: só quem acessa todas pode arquivá-lo." }
```

### 10.8 `GET /api/documents/:id/original`
- **Descrição:** Devolve o conteúdo original publicado. PDF: o arquivo binário. HTML: página HTML completa; em documentos personalizados por colaborador (espelho do fechamento) mostra o aviso "(conteúdo personalizado por colaborador)". Só documento ativo; usuário com escopo de empresas só abre documento com destinatário nas empresas dele (senão 404).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (int).
- **Query / Corpo:** nenhum.
- **Resposta (200):** corpo binário/HTML.
- **Content-Type:** `application/pdf` (tipo pdf) ou `text/html; charset=utf-8` (tipo html).
- **Erros de negócio:** 404 `Documento não encontrado.`

**Exemplo**

Resposta: arquivo `Content-Type: application/pdf` (documento PDF) ou `text/html; charset=utf-8` (documento HTML).

```bash
curl "http://localhost:3000/api/documents/42/original" \
  -H "Authorization: Bearer $TOKEN" \
  -o original.pdf
```

Erro (404):

```json
{ "ok": false, "error": "Documento não encontrado." }
```

### 10.9 `GET /api/documents/signatures/:aid/:item`
- **Descrição:** Conteúdo de uma linha de assinatura (documento ativo): a foto tirada no momento da assinatura, a imagem da assinatura desenhada, ou o arquivo final. O arquivo (`arquivo`) é gerado na hora: se assinado, PDF com assinatura carimbada + folha de comprovante, ou HTML com bloco de assinatura + comprovante; se pendente, o original (HTML com "Assinatura pendente" no marcador).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `aid` (int) — id da linha de assinatura; `item` — `foto` | `assinatura` | `arquivo`.
- **Query:** `baixar` (qualquer valor) — em `arquivo`, envia `Content-Disposition: attachment; filename="<titulo>_<primeiro nome>.pdf|.html"`.
- **Corpo:** nenhum.
- **Resposta (200):** binário/HTML.
- **Content-Type:** `foto` → `image/jpeg`; `assinatura` → `image/png`; `arquivo` → `application/pdf` ou `text/html; charset=utf-8`.
- **Erros de negócio:** 404 `Documento não encontrado.`; 403 `Sem acesso a este colaborador.` (colaborador de empresa fora do escopo); 404 `Sem foto.`; 404 `Sem assinatura.`

**Exemplo**

Resposta: arquivo `Content-Type: application/pdf` (ou `text/html; charset=utf-8` em documento HTML); `foto` devolve `image/jpeg` e `assinatura` devolve `image/png`.

```bash
curl "http://localhost:3000/api/documents/signatures/501/arquivo?baixar=1" \
  -H "Authorization: Bearer $TOKEN" \
  -o Termo_de_exemplo_ANA.pdf

curl "http://localhost:3000/api/documents/signatures/501/foto" \
  -H "Authorization: Bearer $TOKEN" \
  -o foto.jpg
```

Erro (404):

```json
{ "ok": false, "error": "Sem foto." }
```

### 10.10 `GET /api/documents/filters`
- **Descrição:** Opções para os filtros da busca: só empresas, departamentos e cargos que aparecem nas linhas de assinatura de documentos ativos (respeitando o escopo).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho / Query / Corpo:** nenhum.
- **Resposta (200):** `{ ok, empresas: [{ id, nome }], departamentos: [{ id, nome }], cargos: [{ id, nome }] }` (ordenados por nome).
- **Erros de negócio:** nenhum específico.

**Exemplo**

```bash
curl "http://localhost:3000/api/documents/filters" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "empresas": [{ "id": 1, "nome": "EMPRESA EXEMPLO LTDA" }],
  "departamentos": [{ "id": 3, "nome": "ADMINISTRATIVO" }],
  "cargos": [{ "id": 7, "nome": "AUXILIAR ADMINISTRATIVO" }]
}
```

### 10.11 `GET /api/documents/search`
- **Descrição:** Busca linhas de assinatura de documentos ativos (uma por pessoa × documento), ordenadas por empresa, nome e data de publicação. Limite de 3000 resultados.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:**
  - `pessoa` (string) — só dígitos: crachá ou número de Folha exatos; texto: parte do nome (sem diferenciar acentos/maiúsculas).
  - `empresa`, `departamento`, `cargo` (int) — ids.
  - `documento` (string) — parte do título (sem acentos).
  - `status` (string) — `assinado` ou `pendente`.
  - `origem` (string) — `fechamento` ou `manual`.
  - `de`, `ate` (date `AAAA-MM-DD`) — documentos cujo período (ou, sem período, a data de criação) se sobrepõe ao intervalo.
- **Corpo:** nenhum.
- **Resposta (200):** `{ ok, items: [{ aid, doc, titulo, tipo, origem, ini, fim, publicado, pk, nome, cracha, empresa, departamento, cargo, status, visto, assinado, similaridade }], mais }` — `mais = true` quando havia mais de 3000.
- **Erros de negócio:** nenhum específico.

**Exemplo**

```bash
curl "http://localhost:3000/api/documents/search?pessoa=ana&empresa=1&status=assinado&de=2026-09-01&ate=2026-09-30" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "aid": 501, "doc": 42, "titulo": "Termo de exemplo", "tipo": "pdf", "origem": "manual", "ini": null, "fim": null,
      "publicado": "2026-09-20T13:20:00.000Z", "pk": 123, "nome": "ANA EXEMPLO DA SILVA", "cracha": 1001,
      "empresa": "EMPRESA EXEMPLO LTDA", "departamento": "ADMINISTRATIVO", "cargo": "AUXILIAR ADMINISTRATIVO",
      "status": "assinado", "visto": "2026-09-21T11:40:00.000Z", "assinado": "2026-09-21T11:45:00.000Z", "similaridade": 82.4 }
  ],
  "mais": false
}
```

### 10.12 `POST /api/documents/batch`
- **Descrição:** Gera um ZIP com os arquivos (como em 10.9 `arquivo`) organizados em `Empresa/Colaborador (crachá)/documento.pdf|html`, mais um `indice.csv` (separador `;`, UTF-8 com BOM; colunas Empresa, Colaborador, Crachá, Documento, Período, Situação, Assinado em, Semelhança facial, Arquivo no ZIP). Linhas fora do escopo ou inexistentes são puladas; pendentes só entram com `incluirPendentes` (nome com sufixo " - PENDENTE").
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho / Query:** nenhum.
- **Corpo (JSON):**
  - `aids` (int[]) — linhas selecionadas. Se informado (mesmo vazio), é usado; lista vazia = nada.
  - `filtro` (objeto) — usado quando `aids` não é enviado; mesmos campos da query de 10.11.
  - `incluirPendentes` (boolean) — incluir os ainda não assinados.
- **Resposta (200):** arquivo ZIP, com cabeçalhos `Content-Disposition: attachment; filename="documentos_AAAAMMDD_HHMM.zip"`, `X-Arquivos` (quantidade incluída) e `X-Pulados` (quantidade pulada).
- **Content-Type:** `application/zip`.
- **Erros de negócio (400):** `Nada para baixar com esse filtro.`; `Muitos documentos de uma vez (máximo 1500): filtre mais (empresa, período…).`; `Nada para baixar.` (com `incluirPendentes`); `Nenhum documento ASSINADO na seleção (marque "incluir pendentes" para baixar os originais).`

**Exemplo**

Resposta: arquivo `Content-Type: application/zip` (cabeçalhos `X-Arquivos` e `X-Pulados` com as quantidades).

```bash
curl -X POST "http://localhost:3000/api/documents/batch" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "filtro": { "empresa": 1, "status": "assinado", "de": "2026-09-01", "ate": "2026-09-30" }, "incluirPendentes": false }' \
  -o documentos.zip
```

Erro (400):

```json
{ "ok": false, "error": "Nada para baixar com esse filtro." }
```

### 10.13 `GET /api/app/documents`
- **Descrição:** Lista (até 200) os documentos ativos do colaborador: pendentes primeiro, depois os mais recentes.
- **Quem pode chamar:** dispositivo (Device) — rota liberada para o token do aparelho; o login do site (Bearer) recebe 403 `Rota exclusiva do app de ponto.`
- **Parâmetros de caminho:** nenhum.
- **Query:** `pk` (int, obrigatório) — id do colaborador (também aceito no corpo).
- **Corpo:** nenhum.
- **Resposta (200):** `{ ok, items: [{ aid, titulo, descricao, tipo, origem, ini, fim, publicado, status, assinado }], pendentes }`.
- **Erros de negócio:** 400 `pk obrigatório.`

**Exemplo**

```bash
curl "http://localhost:3000/api/app/documents?pk=123" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "aid": 502, "titulo": "Termo de exemplo", "descricao": "Leia e assine pelo app.", "tipo": "pdf", "origem": "manual",
      "ini": null, "fim": null, "publicado": "2026-10-01T13:20:00.000Z", "status": "pendente", "assinado": null }
  ],
  "pendentes": 1
}
```

Erro (400):

```json
{ "ok": false, "error": "pk obrigatório." }
```

### 10.14 `GET /api/app/documents/:aid`
- **Descrição:** Abre um documento no app. Na primeira abertura grava `dt_visto`. Se já assinado, devolve o arquivo assinado (PDF em base64 ou HTML com comprovante). Se pendente, devolve o original e a posição da assinatura; no HTML, o marcador `{{ASSINATURA}}` (ou o fim do documento) é substituído por um aviso "✍ Sua assinatura vai aqui".
- **Quem pode chamar:** dispositivo (Device); idem 10.13 quanto ao site.
- **Parâmetros de caminho:** `aid` (int) — id da linha de assinatura.
- **Query:** `pk` (int, obrigatório) — colaborador dono da linha.
- **Corpo:** nenhum.
- **Resposta (200):**
  - Assinado: `{ ok, aid, titulo, status: 'assinado', assinado, tipo, pdfBase64|null, html|null }`.
  - Pendente: `{ ok, aid, titulo, status, tipo, pdfBase64|null, html|null, posicao }` — `posicao` = `{ pagina, x, y, w, h }` (PDF) ou `{ html: 'marcador'|'fim' }` (HTML).
- **Erros de negócio:** 400 `pk obrigatório.`; 404 `Documento não encontrado.`; 403 `Este documento não é deste colaborador.`

**Exemplo**

```bash
curl "http://localhost:3000/api/app/documents/502?pk=124" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200), documento pendente:

```json
{
  "ok": true,
  "aid": 502,
  "titulo": "Termo de exemplo",
  "status": "pendente",
  "tipo": "pdf",
  "pdfBase64": "JVBERi0xLjQK...exemplo",
  "html": null,
  "posicao": { "pagina": -1, "x": 0.6, "y": 0.85, "w": 0.3, "h": 0.08 }
}
```

Erro (403):

```json
{ "ok": false, "error": "Este documento não é deste colaborador." }
```

### 10.15 `POST /api/app/documents/:aid/sign`
- **Descrição:** Assina o documento com o desenho da assinatura e uma foto tirada na hora, conferida com o rosto cadastrado. Regras da conferência facial:
  1. O app envia o descritor facial da foto (128 números); ele é normalizado.
  2. São carregados os descritores cadastrados (tabela `faces`) do colaborador e, em caso de duplo vínculo, dos outros cadastros com o mesmo CPF.
  3. Distância = menor distância euclidiana entre a foto e os cadastros; similaridade = `(1 − distância) × 100`, arredondada a 1 casa.
  4. Rejeita se a distância passar do limite do ponto (`FACE.LIMITE`; padrão do módulo 0.32, ≈ 68% de similaridade).
  5. Anti-fraude: rejeita se a foto não for claramente mais parecida com o próprio colaborador do que com qualquer outra pessoa cadastrada (diferença de distância menor que `FACE.MARGEM`, padrão 0.06).
  6. Se a similaridade for ≥ 75%, a amostra é usada para aprimorar o reconhecimento do colaborador (em segundo plano).
  Ao assinar, grava: status `assinado`, data/hora, PNG da assinatura, JPEG da foto, similaridade, aparelho, IP (primeiro de `X-Forwarded-For` ou o do socket), localização (se enviada) e o hash SHA-256 do conteúdo assinado. A atualização só ocorre se a linha ainda não estiver assinada (protege contra dupla assinatura simultânea).
- **Quem pode chamar:** dispositivo (Device); idem 10.13 quanto ao site.
- **Parâmetros de caminho:** `aid` (int) — id da linha de assinatura.
- **Query:** `pk` (int) — alternativa ao `pk` do corpo.
- **Corpo (JSON):**
  - `pk` (int, obrigatório) — colaborador que assina.
  - `assinatura` (string) — data URL `data:image/png;base64,...` (mín. 300 bytes, máx. 2 MB).
  - `foto` (string) — data URL `data:image/jpeg;base64,...` (mín. 2000 bytes, máx. 4 MB).
  - `descritor` (number[128]) — descritor facial calculado no app a partir da foto.
  - `dispositivo` (string) — identificação do aparelho (até 120 caracteres).
  - `geo` (objeto) — `{ lat, lng, precisao }` opcional; gravado como "lat, lng (±N m)".
- **Resposta (200):** `{ ok, similaridade, mensagem: 'Documento assinado (N% de semelhança com o seu cadastro).' }`.
- **Erros de negócio:**
  - 400 `pk obrigatório.`
  - 404 `Documento não encontrado.`
  - 403 `Este documento não é deste colaborador.`
  - 409 `Este documento já foi assinado.`
  - 400 `Faça a assinatura no quadro.`
  - 400 `A foto no momento da assinatura é obrigatória.`
  - 400 `Imagem grande demais.`
  - 400 `Não foi possível ler o rosto na foto. Tire outra, com boa luz.`
  - 409 `Este colaborador não tem rosto cadastrado: peça ao RH para cadastrar antes de assinar.`
  - 403 `O rosto da foto não confere com o cadastro (N%). Tire outra foto, olhando para a câmera.`
  - 403 `A foto ficou parecida demais com outra pessoa cadastrada. Tire outra foto, de frente e com boa luz.`

**Exemplo — assinatura pelo app:**

```http
POST /api/app/documents/123/sign HTTP/1.1
Authorization: Device dvc_...exemplo
Content-Type: application/json

{
  "pk": 456,
  "assinatura": "data:image/png;base64,iVBORw0KGgo...",
  "foto": "data:image/jpeg;base64,/9j/4AAQSkZJRg...",
  "descritor": [-0.0812, 0.1034, 0.0457, "... (128 números)"],
  "dispositivo": "Tablet Recepção",
  "geo": { "lat": -23.55052, "lng": -46.63331, "precisao": 12 }
}
```

```json
{ "ok": true, "similaridade": 82.4, "mensagem": "Documento assinado (82.4% de semelhança com o seu cadastro)." }
```

**Exemplo — publicar um PDF:**

```http
POST /api/documents HTTP/1.1
Authorization: Bearer eyJ...exemplo
Content-Type: application/json

{
  "titulo": "Termo de uso de EPI",
  "nome": "termo_epi.pdf",
  "base64": "JVBERi0xLjQK...",
  "pessoas": [456, 789],
  "posicao": { "pagina": -1, "x": 0.6, "y": 0.85, "w": 0.3, "h": 0.08 }
}
```

```json
{ "ok": true, "id": 123, "destinatarios": 2, "mensagem": "Documento publicado para 2 colaborador(es) assinarem no app." }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/app/documents/502/sign" \
  -H "Authorization: Device $TOKEN_APARELHO" \
  -H "Content-Type: application/json" \
  -d '{
    "pk": 124,
    "assinatura": "data:image/png;base64,iVBORw0KGgo...exemplo",
    "foto": "data:image/jpeg;base64,/9j/4AAQSkZJRg...exemplo",
    "descritor": [-0.0812, 0.1034, 0.0457],
    "dispositivo": "Tablet Recepção",
    "geo": { "lat": -23.55052, "lng": -46.63331, "precisao": 12 }
  }'
```

(O `descritor` real tem 128 números; abreviado aqui.)

Resposta (200):

```json
{ "ok": true, "similaridade": 82.4, "mensagem": "Documento assinado (82.4% de semelhança com o seu cadastro)." }
```

Erro (409):

```json
{ "ok": false, "error": "Este documento já foi assinado." }
```

### 10.16 Tabelas do banco usadas
- `doc_documentos_api`
- `doc_assinaturas_api`
- `hs_tb_01170` (colaboradores)
- `hs_tb_01050` (empresas)
- `hs_tb_01060` (departamentos)
- `hs_tb_01160` (cargos)
- `hs_tb_01175` (CPF do colaborador)
- `faces` (descritores faciais cadastrados)

(O espelho do fechamento é montado pela função `montarGrade` e a anti-fraude/aprendizado facial por `rostosDosOutros`/`aprenderAmostra`, recebidas de outros módulos; suas tabelas não estão neste arquivo.)

### 10.17 Jobs automáticos
Nenhum. (A criação das tabelas é feita sob demanda na primeira chamada de cada base.)

---

## 11. Fechamento (routes/fechamento.js)

Fechamento do período de apuração por empresa. **Fechar** processa cada colaborador da empresa (ativos + desligados dentro do período): recalcula o período (se o motor de cálculo `apontamento_calculo` existir na base), fecha o banco de horas (`calculo_006`, com quitação opcional) e grava o resumo do período (`calculo_008`); em seguida **avança** o período da empresa (não existe fechamento sem troca de período) e, opcionalmente, publica o espelho de ponto e anexos para assinatura no app (via módulo Documentos, cap. 10). Também permite alterar o período aberto, reabrir períodos anteriores apenas para consulta, voltar ao período aberto "natural", consultar o histórico e os saldos de banco de horas, e desfazer a quitação automática.

O trabalho pesado roda em segundo plano como "job" em memória (consultável por `GET /api/closure/job/:id`); cada colaborador é processado em transação própria (o erro de um não derruba os demais). Só um job por empresa (por base) pode rodar de cada vez. Toda mudança de período é registrada no log `hs_tb_01981`.

Datas sempre no formato `AAAA-MM-DD`. Erros de validação retornam 400 `{ ok:false, error }`; falhas inesperadas 500 com `error: 'Erro: ' + mensagem`. O middleware de escopo (server.js) devolve 403 quando `empresa` (query/corpo) aponta para fora das empresas liberadas ao usuário.

**Regra do "pulo" de dias:** quando o período escolhido começa **depois** do início do período aberto da empresa, os dias intermediários ficariam sem cálculo e sem fechamento. Nesse caso as rotas de fechar/alterar período retornam **409** com o campo `pulo: { de, ate, dias }` e a mensagem *"O período escolhido começa em …, mas o período aberto começa em …: N dia(s) (… a …) ficariam sem cálculo e sem fechamento. Confirme se é isso mesmo antes de &lt;ação&gt;."* — para prosseguir, reenviar com `confirmarPulo: true`. Outras validações de período: `A data inicial não pode ser maior que a final.`; `Período muito grande: use até 13 meses.` (mais de 400 dias).

**Período "natural":** o período aberto mais adiante já alcançado por um fechamento (lido do log). Se o período atual da empresa estiver antes dele, a empresa está "reaberta" (só consulta).

### 11.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| GET | `/api/closure/companies` | Situação de fechamento de cada empresa |
| GET | `/api/closure/job/:id` | Progresso de um processamento em segundo plano |
| POST | `/api/closure/close` | Fechar o período da empresa (e avançar para o próximo) |
| POST | `/api/closure/period` | Alterar livremente as datas do período aberto |
| POST | `/api/closure/open` | Voltar um período (reabrir o anterior para consulta) |
| GET | `/api/closure/history` | Histórico de períodos fechados da empresa |
| POST | `/api/closure/reopen` | Reabrir um período do histórico para consulta |
| POST | `/api/closure/revert` | Voltar ao período aberto "natural" sem recalcular |
| GET | `/api/closure/hour-bank` | Saldos de banco de horas e eventos de quitação |
| POST | `/api/closure/settle` | Aposentada: sempre responde 400 |
| POST | `/api/closure/undo-settlement` | Desfazer a quitação automática do mês |
| POST | `/api/closure/auto` | Atualização automática do resumo no login |

### 11.1 `GET /api/closure/companies`
- **Descrição:** Lista as empresas não excluídas (limitadas às liberadas ao usuário), com o período aberto, quantidade de colaboradores ativos, próximo/anterior período, período natural e o último job da empresa.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho / Query / Corpo:** nenhum.
- **Resposta (200):** `{ ok, motor (bool — motor de cálculo disponível na base), hoje, items: [{ id, codigo, nome, ini, fim, pessoas, vencido (fim < hoje), proximo: {ini, fim}, anterior: {ini, fim}, natural: {ini, fim}, reaberto (bool), job (último job da empresa ou null) }] }`.
- **Erros de negócio:** nenhum específico.

**Exemplo**

```bash
curl "http://localhost:3000/api/closure/companies" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "motor": true,
  "hoje": "2026-10-07",
  "items": [
    {
      "id": 1, "codigo": 1, "nome": "EMPRESA EXEMPLO LTDA",
      "ini": "2026-09-01", "fim": "2026-09-30", "pessoas": 42, "vencido": true,
      "proximo": { "ini": "2026-10-01", "fim": "2026-10-31" },
      "anterior": { "ini": "2026-08-01", "fim": "2026-08-31" },
      "natural": { "ini": "2026-09-01", "fim": "2026-09-30" },
      "reaberto": false,
      "job": null
    }
  ]
}
```

### 11.2 `GET /api/closure/job/:id`
- **Descrição:** Consulta o progresso de um job (fechar ou auto). Os jobs ficam só na memória do servidor; o id é um UUID aleatório.
- **Quem pode chamar:** site (Bearer), só da própria base e, para usuário com escopo, só das empresas dele (senão 404).
- **Parâmetros de caminho:** `id` (string) — id do job.
- **Query / Corpo:** nenhum.
- **Resposta (200):** `{ ok, job: { id, tipo ('fechar'|'auto'), empresa (chave base|empresa), total, feitos, erros: [{ pk, nome, erro }], status ('rodando'|'ok'|'erro'), mensagem, inicio (timestamp ms) } }`.
- **Erros de negócio:** 404 `Processamento não encontrado (o servidor pode ter reiniciado).`

**Exemplo**

```bash
curl "http://localhost:3000/api/closure/job/3f1c2b9e-0d4a-4c1e-9b7a-2e5d8c6f1a00" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "job": {
    "id": "3f1c2b9e-0d4a-4c1e-9b7a-2e5d8c6f1a00", "tipo": "fechar", "empresa": "BASE_EXEMPLO|1",
    "total": 42, "feitos": 42,
    "erros": [{ "pk": 123, "nome": "ANA EXEMPLO DA SILVA", "erro": "mensagem do banco" }],
    "status": "ok",
    "mensagem": "Período 01/09/2026 a 30/09/2026 fechado (41 de 42 colaboradores). Novo período: 01/10/2026 a 31/10/2026. Banco de horas transferido pelo parâmetro. 1 colaborador(es) com erro — veja a lista.",
    "inicio": 1791400000000
  }
}
```

Erro (404):

```json
{ "ok": false, "error": "Processamento não encontrado (o servidor pode ter reiniciado)." }
```

### 11.3 `POST /api/closure/close`
- **Descrição:** Inicia em segundo plano o fechamento do período. Para cada colaborador (ativos + desligados com desligamento a partir do início do período): importa batidas brutas pendentes e recalcula até hoje (se o motor existir), fecha o banco de horas (`calculo_006`, com quitação se pedida) e grava o resumo (`calculo_008`). Depois troca o período da empresa para o próximo (começa no dia seguinte ao fechado e mantém o formato: mês cheio ou dia X a dia Y), grava log e, se pedido, publica para assinatura no app o espelho de ponto de cada colaborador fechado sem erro e os anexos. Se **todos** os colaboradores falharem, o job termina com erro e o período **não** é alterado.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho / Query:** nenhum.
- **Corpo (JSON):**
  - `empresa` (int, obrigatório).
  - `periodoIni`, `periodoFim` (date, obrigatórios) — período aberto que a tela exibia; precisam ser iguais ao atual da empresa.
  - `ini`, `fim` (date, opcionais) — período a fechar (padrão: o período aberto).
  - `confirmarPulo` (boolean) — confirma o fechamento quando há dias pulados.
  - `quitar` (string, opcional) — `positivo` | `negativo` | `ambos`: quita o banco de horas (saldo vai para os eventos excedentes do parâmetro, ex. hora extra / atraso). Sem `quitar`, o banco é transferido pelo parâmetro.
  - `publicar` (objeto, opcional) — `{ espelho (boolean), anexos: [{ nome, base64 | html, titulo }] }` (até 10 anexos; mesmos formatos aceitos em 10.1).
- **Resposta (200):** `{ ok, job }` (ver 11.2). A mensagem final do job informa o período fechado, quantos colaboradores, o novo período, o resultado da publicação e da quitação/transferência do banco.
- **Erros de negócio:**
  - 400 `Empresa não encontrada.`
  - 400 `O período da empresa mudou desde que a tela foi aberta. Atualize a tela e confira antes de fechar.`
  - 400 `A data inicial não pode ser maior que a final.` / `Período muito grande: use até 13 meses.`
  - 409 (com `pulo`) mensagem de pulo de dias terminando em "… antes de fechar."
  - 400 `Já existe um processamento em andamento para esta empresa. Aguarde terminar.`
  - No job (status `erro`): `Nenhum colaborador pôde ser fechado. O período NÃO foi alterado. Primeiro erro: …`

**Exemplo — fechamento do período com quitação e publicação do espelho:**

```http
POST /api/closure/close HTTP/1.1
Authorization: Bearer eyJ...exemplo
Content-Type: application/json

{
  "empresa": 1,
  "periodoIni": "2026-09-01",
  "periodoFim": "2026-09-30",
  "quitar": "ambos",
  "publicar": { "espelho": true, "anexos": [] }
}
```

```json
{
  "ok": true,
  "job": { "id": "mg3k2x1a9f", "tipo": "fechar", "empresa": "|1", "total": 0, "feitos": 0,
           "erros": [], "status": "rodando", "mensagem": "Iniciando…", "inicio": 1791400000000 }
}
```

Acompanhar com `GET /api/closure/job/3f1c2b9e-0d4a-4c1e-9b7a-2e5d8c6f1a00` até `status` = `ok` ou `erro`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/closure/close" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"empresa":1,"periodoIni":"2026-09-01","periodoFim":"2026-09-30","quitar":"ambos","publicar":{"espelho":true,"anexos":[]}}'
```

Resposta (200):

```json
{
  "ok": true,
  "job": {
    "id": "3f1c2b9e-0d4a-4c1e-9b7a-2e5d8c6f1a00", "tipo": "fechar", "empresa": "BASE_EXEMPLO|1",
    "total": 0, "feitos": 0, "erros": [], "status": "rodando", "mensagem": "Iniciando…", "inicio": 1791400000000
  }
}
```

Consulta do job (`GET /api/closure/job/3f1c2b9e-0d4a-4c1e-9b7a-2e5d8c6f1a00`), ao terminar:

```json
{
  "ok": true,
  "job": {
    "id": "3f1c2b9e-0d4a-4c1e-9b7a-2e5d8c6f1a00", "tipo": "fechar", "empresa": "BASE_EXEMPLO|1",
    "total": 42, "feitos": 42, "erros": [], "status": "ok",
    "mensagem": "Período 01/09/2026 a 30/09/2026 fechado (42 de 42 colaboradores). Novo período: 01/10/2026 a 31/10/2026. Publicado para assinar no app: 42 espelho(s) de ponto. Banco de horas QUITADO (ambos): o saldo foi para os eventos excedentes do parâmetro (hora extra / atraso).",
    "inicio": 1791400000000
  }
}
```

Erro (400):

```json
{ "ok": false, "error": "O período da empresa mudou desde que a tela foi aberta. Atualize a tela e confira antes de fechar." }
```

Erro (409), período escolhido pulando dias (reenviar com `"confirmarPulo": true`):

```json
{
  "ok": false,
  "pulo": { "de": "2026-09-01", "ate": "2026-09-09", "dias": 9 },
  "error": "O período escolhido começa em 10/09/2026, mas o período aberto começa em 01/09/2026: 9 dia(s) (01/09/2026 a 09/09/2026) ficariam sem cálculo e sem fechamento. Confirme se é isso mesmo antes de fechar."
}
```

### 11.4 `POST /api/closure/period`
- **Descrição:** Altera as datas do período aberto da empresa (sem recalcular). Se o novo início for anterior ao atual, avisa que os dias já fechados precisam ser fechados de novo.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho / Query:** nenhum.
- **Corpo (JSON):** `empresa` (int); `ini`, `fim` (date, obrigatórios); `confirmarPulo` (boolean).
- **Resposta (200):** `{ ok, periodo: { ini, fim }, mensagem }`.
- **Erros de negócio:** 400 `Empresa não encontrada.`; 400 `Informe a data inicial e a final do período.`; 400 validações de período; 409 (com `pulo`) "… antes de alterar o período."; 400 `Há um processamento em andamento para esta empresa. Aguarde terminar.`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/closure/period" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"empresa":1,"ini":"2026-08-21","fim":"2026-09-20"}'
```

Resposta (200):

```json
{
  "ok": true,
  "periodo": { "ini": "2026-08-21", "fim": "2026-09-20" },
  "mensagem": "Período de EMPRESA EXEMPLO LTDA alterado para 21/08/2026 a 20/09/2026. Os dias 21/08/2026 a 31/08/2026 já tinham sido fechados: feche de novo para atualizar o resumo."
}
```

Erro (400):

```json
{ "ok": false, "error": "Informe a data inicial e a final do período." }
```

### 11.5 `POST /api/closure/open`
- **Descrição:** Volta o período da empresa para o anterior (mesmo formato), apenas para CONSULTA: não desfaz fechamento nem transferências de banco. Se algo for alterado, é preciso fechar de novo (novo fechamento substitui o do mês).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho / Query:** nenhum.
- **Corpo (JSON):** `empresa` (int).
- **Resposta (200):** `{ ok, periodo: { ini, fim }, mensagem }`.
- **Erros de negócio:** 400 `Empresa não encontrada.`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/closure/open" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"empresa":1}'
```

Resposta (200):

```json
{
  "ok": true,
  "periodo": { "ini": "2026-08-01", "fim": "2026-08-31" },
  "mensagem": "Período 01/08/2026 a 31/08/2026 reaberto para CONSULTA: o fechamento e o banco de horas continuam como estavam. Se alterar algo, feche de novo — será um NOVO fechamento, que substitui o anterior, e volta para 01/09/2026 a 30/09/2026."
}
```

Erro (400):

```json
{ "ok": false, "error": "Empresa não encontrada." }
```

### 11.6 `GET /api/closure/history`
- **Descrição:** Histórico de períodos já fechados da empresa (anteriores ao período natural), a partir dos resumos gravados, combinado com o log de fechamentos e a contagem de colaboradores com banco de horas no mês.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** `empresa` (int, obrigatório).
- **Corpo:** nenhum.
- **Resposta (200):** `{ ok, empresa: { id, codigo, nome, ini, fim }, natural: { ini, fim }, reaberto (bool), itens: [{ ini, fim, pessoas, gravado, fechadoEm, quitou (bool), origem ('sistema'|'legado'), bancoPessoas, aberto (bool) }] }`.
- **Erros de negócio:** 400 `Empresa fora do seu acesso.`; 400 `Empresa não encontrada.`

**Exemplo**

```bash
curl "http://localhost:3000/api/closure/history?empresa=1" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "empresa": { "id": 1, "codigo": 1, "nome": "EMPRESA EXEMPLO LTDA", "ini": "2026-09-01", "fim": "2026-09-30" },
  "natural": { "ini": "2026-09-01", "fim": "2026-09-30" },
  "reaberto": false,
  "itens": [
    {
      "ini": "2026-08-01", "fim": "2026-08-31", "pessoas": 42, "gravado": "2026-09-01T08:15:00.000Z",
      "fechadoEm": "2026-09-01T08:16:00.000Z", "quitou": false, "origem": "sistema", "bancoPessoas": 40, "aberto": false
    }
  ]
}
```

Erro (400):

```json
{ "ok": false, "error": "Empresa fora do seu acesso." }
```

### 11.7 `POST /api/closure/reopen`
- **Descrição:** Torna um período do histórico o período aberto da empresa, apenas para CONSULTA. A mensagem orienta a usar "Voltar ao período aberto" se nada for alterado, ou a fechar de novo (e, havendo períodos posteriores, fechá-los também em ordem, pois o saldo do banco passa de um mês para o outro).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho / Query:** nenhum.
- **Corpo (JSON):** `empresa` (int); `ini`, `fim` (date) — período exatamente como consta no histórico.
- **Resposta (200):** `{ ok, periodo: { ini, fim }, mensagem }`.
- **Erros de negócio:** 400 `Empresa não encontrada.`; 400 `Escolha o período do histórico.`; 400 `Há um processamento em andamento para esta empresa. Aguarde terminar.`; 400 `Esse período não está no histórico de fechamentos da empresa.`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/closure/reopen" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"empresa":1,"ini":"2026-07-01","fim":"2026-07-31"}'
```

Resposta (200):

```json
{
  "ok": true,
  "periodo": { "ini": "2026-07-01", "fim": "2026-07-31" },
  "mensagem": "Período 01/07/2026 a 31/07/2026 reaberto para CONSULTA: o fechamento e o banco de horas continuam como estavam. Se não alterar nada, use \"Voltar ao período aberto\" (01/09/2026 a 30/09/2026). Se alterar, feche de novo — será um NOVO fechamento, que substitui o anterior; e, como o saldo do banco passa de um mês para o outro, feche também, em ordem, os 1 período(s) seguinte(s)."
}
```

Erro (400):

```json
{ "ok": false, "error": "Esse período não está no histórico de fechamentos da empresa." }
```

### 11.8 `POST /api/closure/revert`
- **Descrição:** Volta a empresa ao período aberto natural, sem recalcular nada.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho / Query:** nenhum.
- **Corpo (JSON):** `empresa` (int).
- **Resposta (200):** `{ ok, periodo: { ini, fim }, mensagem }`.
- **Erros de negócio:** 400 `Empresa não encontrada.`; 400 `Há um processamento em andamento para esta empresa. Aguarde terminar.`; 400 `A empresa já está no período aberto.`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/closure/revert" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"empresa":1}'
```

Resposta (200):

```json
{
  "ok": true,
  "periodo": { "ini": "2026-09-01", "fim": "2026-09-30" },
  "mensagem": "EMPRESA EXEMPLO LTDA voltou ao período aberto 01/09/2026 a 30/09/2026. Nada foi recalculado: o fechamento consultado ficou como estava."
}
```

Erro (400):

```json
{ "ok": false, "error": "A empresa já está no período aberto." }
```

### 11.9 `GET /api/closure/hour-bank`
- **Descrição:** Saldos de banco de horas (apenas colaboradores com saldo diferente de zero) no período, via função sintética do banco, com a lista de eventos e a sugestão dos eventos de quitação (os mais comuns no parâmetro de banco dos colaboradores: excedente do crédito para saldo positivo, do débito para negativo).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** `empresa` (int, obrigatório); `ini`, `fim` (date, opcionais; padrão: período aberto).
- **Corpo:** nenhum.
- **Resposta (200):** `{ ok, periodo: { ini, fim }, itens: [{ pk, nome, departamento, saldo ('HH:MM'), minutos }], eventos: [{ id, codigo, descricao }], sugestao: { pagamento, desconto }, semParametro: [nomes sem evento de quitação no parâmetro], totais: { positivos, negativos } }`.
- **Erros de negócio:** 400 `Empresa não encontrada.`; 400 validações de período.

**Exemplo**

```bash
curl "http://localhost:3000/api/closure/hour-bank?empresa=1&ini=2026-09-01&fim=2026-09-30" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "periodo": { "ini": "2026-09-01", "fim": "2026-09-30" },
  "itens": [
    { "pk": 123, "nome": "ANA EXEMPLO DA SILVA", "departamento": "ADMINISTRATIVO", "saldo": "05:30", "minutos": 330 }
  ],
  "eventos": [{ "id": 10, "codigo": 101, "descricao": "HORA EXTRA 60%" }],
  "sugestao": { "pagamento": 10, "desconto": 12 },
  "semParametro": [],
  "totais": { "positivos": 1, "negativos": 0 }
}
```

Erro (400):

```json
{ "ok": false, "error": "A data inicial não pode ser maior que a final." }
```

### 11.10 `POST /api/closure/settle`
- **Descrição:** Rota aposentada (a quitação avulsa por lançamento manual foi substituída pela quitação no próprio fechamento). Sempre responde erro.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho / Query / Corpo:** ignorados.
- **Resposta:** sempre 400.
- **Erros de negócio:** 400 `A quitação do banco de horas agora é feita no Fechar período: marque "Quitar banco de horas" (igual ao legado).`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/closure/settle" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"empresa":1}'
```

Erro (400) — sempre:

```json
{ "ok": false, "error": "A quitação do banco de horas agora é feita no Fechar período: marque \"Quitar banco de horas\" (igual ao legado)." }
```

### 11.11 `POST /api/closure/undo-settlement`
- **Descrição:** Remove (exclusão definitiva) os lançamentos automáticos de quitação do banco de horas (`QUITACAO BH …`) da empresa no mês informado; lançamentos manuais não são mexidos. Registra log. Depois é preciso fechar o período de novo para o resumo e a folha refletirem. Com `simular`, apenas conta.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho / Query:** nenhum.
- **Corpo (JSON):** `empresa` (int); `fim` (date, opcional) — qualquer data do mês alvo (padrão: fim do período anterior ao aberto); `simular` (boolean).
- **Resposta (200):**
  - Simulação: `{ ok, simulado: true, mes, n, pessoas }`.
  - Execução: `{ ok, mes, removidos, mensagem }`.
- **Erros de negócio:** 400 `Empresa não encontrada.`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/closure/undo-settlement" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"empresa":1,"fim":"2026-08-31","simular":true}'
```

Resposta (200), simulação:

```json
{ "ok": true, "simulado": true, "mes": "2026-08-31", "n": 38, "pessoas": 38 }
```

Resposta (200), execução (sem `simular`):

```json
{
  "ok": true,
  "mes": "2026-08-31",
  "removidos": 38,
  "mensagem": "Quitação de 08/2026 desfeita em EMPRESA EXEMPLO LTDA: 38 lançamento(s) automático(s) removido(s). Os lançamentos manuais não foram mexidos. Feche o período de novo para o resumo e a folha refletirem."
}
```

### 11.12 `POST /api/closure/auto`
- **Descrição:** Chamado no login: atualiza em segundo plano o resumo (`calculo_008`, com recálculo se o motor existir, sem mexer no banco de horas) do período aberto de cada empresa liberada, calculando até hoje. Roda no máximo a cada 4 horas por base; empresas cujo período ainda não começou são puladas, e empresas com job em andamento são ignoradas. Também informa as empresas com período vencido.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho / Query / Corpo:** nenhum.
- **Resposta (200):** `{ ok, executado: false }` (dentro da janela de 4 h) ou `{ ok, executado: true, vencidas: [{ id, nome, ini, fim }] }`.
- **Erros de negócio:** nenhum específico (falhas de cada colaborador ficam em `erros` do job `auto`).

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/closure/auto" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200), executado:

```json
{
  "ok": true,
  "executado": true,
  "vencidas": [{ "id": 1, "nome": "EMPRESA EXEMPLO LTDA", "ini": "2026-09-01", "fim": "2026-09-30" }]
}
```

Resposta (200), dentro da janela de 4 h:

```json
{ "ok": true, "executado": false }
```

### 11.13 Tabelas do banco usadas
- `hs_tb_01050` (empresas / período de apuração)
- `hs_tb_01170` (colaboradores)
- `hs_tb_01171` (situações — desligamento)
- `hs_tb_01981` (log)
- `hs_tb_01900` (resumo do período)
- `hs_tb_01323` (banco de horas por mês)
- `hs_tb_01121` (parâmetro do banco de horas — eventos excedentes)
- `hs_tb_01100` (eventos)
- `hs_tb_01322` (lançamentos de banco de horas)
- `pg_proc` (verifica se o motor de cálculo existe)

Rotinas do banco chamadas: `calculo_001`, `apontamento_calculo`, `calculo_006`, `calculo_008`, `dt_retorna_banco_horas_sintetico`. A importação de batidas brutas usa `importarBrutas` do módulo `routes/batida.js`, e a publicação usa `publicarFechamento` de `routes/documentos.js` (tabelas `doc_documentos_api` / `doc_assinaturas_api`).

### 11.14 Jobs automáticos
Nenhum `setInterval` ou agendamento por horário. Os processamentos em segundo plano (jobs `fechar` e `auto`) são disparados pelas rotas `POST /api/closure/close` e `POST /api/closure/auto` (esta chamada no login, limitada a uma execução a cada 4 horas por base) e ficam registrados apenas na memória do servidor.

---

## 12. Rotinas (routes/rotinas.js)

Rotinas avulsas do menu **Rotinas**:

- **Recálculo:** recalcula marcações e eventos de um período (inclusive datas antigas), de uma empresa, de colaboradores escolhidos ou de datas soltas. Dia futuro **nunca** é calculado. Não refaz fechamento: se um período já fechado mudar, ele precisa ser fechado de novo.
- **Importação de AFD:** importa o arquivo do relógio (Portaria 1510 com PIS ou Portaria 671 com CPF), grava as marcações brutas sem duplicar NSR e leva as marcações para os colaboradores, recalculando os dias.
- **Limpeza de dias:** apaga definitivamente tudo dos dias escolhidos. Só o usuário master pode usar, e é preciso confirmar digitando `LIMPAR`.
- **Ponto diário:** um dia, com todos os colaboradores de uma empresa na mesma tela. Usa `montarGrade`, a mesma grade do Tratamento de ponto.
- **Programação de abonos:** cadastro de abonos automáticos que o motor de cálculo aplica quando calcula o dia.

Todas as rotas exigem usuário do site (`Authorization: Bearer <token>`). Nenhuma está liberada para o aparelho (`Device`). As consultas de colaboradores respeitam as empresas liberadas para o usuário (`req.empresas`).

**Rotinas longas e jobs em memória.** O recálculo, a importação de AFD e a limpeza rodam em segundo plano como um *job* guardado na memória do servidor. A rota devolve o objeto `job` na hora, e a tela acompanha o andamento por `GET /api/routines/job/:id`. Só pode haver **uma rotina em andamento por base**. Se o servidor reiniciar, os jobs se perdem.

O objeto `job` tem estes campos:
- `id`
- `tipo`: `'recalculo'`, `'afd'` ou `'limpeza'`.
- `base`
- `total`, `feitos`
- `erros[]`
- `status`: `'rodando'`, `'ok'` ou `'erro'`.
- `mensagem`
- `inicio` (timestamp em ms)

Formato de erro: 400 `{ ok:false, error }` para validação; 500 `{ ok:false, error:'Erro: <mensagem técnica>' }` para falha inesperada. A mensagem 400 `Já existe uma rotina em andamento nesta base. Aguarde terminar.` pode vir de qualquer rota que inicia um job.

### 12.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| GET | `/api/routines/job/:id` | Andamento/resultado de uma rotina em segundo plano |
| GET | `/api/routines/persons` | Colaboradores ativos que podem ser recalculados (filtro por empresa/calendário) |
| POST | `/api/routines/recalculate` | Iniciar o recálculo de um período ou de datas soltas |
| POST | `/api/routines/afd/import` | Simular ou importar um arquivo AFD do relógio |
| POST | `/api/routines/cleanup` | Simular ou apagar definitivamente os dados de dias (só master) |
| GET | `/api/routines/daily` | Ponto diário: grade de um dia para todos os colaboradores de uma empresa |
| GET | `/api/routines/allowance-schedules` | Listar programações de abono |
| GET | `/api/routines/allowance-schedules/:id` | Detalhe de uma programação de abono (datas e colaboradores) |
| POST | `/api/routines/allowance-schedules` | Incluir ou alterar uma programação de abono |
| DELETE | `/api/routines/allowance-schedules/:id` | Excluir uma programação de abono |

---

### 12.1 `GET /api/routines/job/:id`
- **Descrição:** devolve o estado atual de uma rotina em segundo plano (recálculo, AFD ou limpeza). Só encontra jobs da mesma base do usuário.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (string), id do job devolvido pela rota que o iniciou.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, job }`. Os campos de `job` estão na visão geral acima. Quando `status` é `'ok'` ou `'erro'`, `mensagem` traz o texto final.
- **Erros de negócio:** 404 `Rotina não encontrada (o servidor pode ter reiniciado).`

**Exemplo**

```bash
curl "http://localhost:3000/api/routines/job/mgf1x2ab3c9d" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "job": {
    "id": "mgf1x2ab3c9d", "tipo": "recalculo", "base": "BASE_EXEMPLO",
    "total": 2, "feitos": 2, "erros": [], "status": "ok",
    "mensagem": "Recalculado 01/09/2026 a 30/09/2026: 2 de 2 colaborador(es).",
    "inicio": 1791400000000
  }
}
```

Erro (404):

```json
{ "ok": false, "error": "Rotina não encontrada (o servidor pode ter reiniciado)." }
```

### 12.2 `GET /api/routines/persons`
- **Descrição:** lista os colaboradores ativos (não excluídos e não desligados) que podem ser recalculados, ordenados por nome e limitados às empresas do usuário.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:**
  - `empresa` (inteiro, opcional): id da empresa.
  - `calendario` (inteiro, opcional): id do calendário.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items[] }`. Cada item tem:
  - `pk`, `nome`, `cracha`, `empresa`
  - `aberto`: data de início do período aberto da empresa, em AAAA-MM-DD.
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/routines/persons?empresa=1" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "pk": 123, "nome": "ANA EXEMPLO DA SILVA", "cracha": 1001, "empresa": 1, "aberto": "2026-09-01" }
  ]
}
```

### 12.3 `POST /api/routines/recalculate`
- **Descrição:** inicia em segundo plano o recálculo de cada colaborador escolhido. Para cada colaborador, numa transação própria, o recálculo:
  1. traz as marcações brutas;
  2. reprocessa as marcações (rotina `calculo_001`);
  3. recalcula os eventos (rotina `apontamento_calculo`).

  O período pode ser uma faixa (`ini`/`fim`, cortada em hoje) ou datas soltas (`datas`), que são agrupadas em faixas contínuas, sempre sem dia futuro. No final, grava um registro no log de auditoria. Um erro num colaborador não interrompe os demais: ele vai para `job.erros`.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `datas` (array de strings AAAA-MM-DD, opcional). Quando enviado, substitui `ini`/`fim`.
  - `ini`, `fim` (string AAAA-MM-DD): obrigatórios se `datas` não for enviado. No máximo cerca de 13 meses (400 dias).
  - `empresa` (inteiro, opcional)
  - `pessoas` (array de inteiros, opcional): até 5000 ids de colaboradores.
  - `calendario` (inteiro, opcional)
- **Resposta (200):**
  - `ok` (true)
  - `job`
  - `faixas[]`: `{ ini, fim }`
  - `pessoas`: quantidade de colaboradores.
  - `fechados`: quantos colaboradores têm dias em período já fechado.
- **Erros de negócio (400):**
  - `O motor de cálculo não está instalado nesta base.`
  - `Informe a data inicial e a final.`
  - `A data inicial não pode ser maior que a final.`
  - `Período muito grande: use até 13 meses por vez.`
  - `Nada a recalcular: só dias que já passaram são calculados (dia futuro nunca é calculado).`
  - `Nenhum colaborador ativo para recalcular.`
  - `Já existe uma rotina em andamento nesta base. Aguarde terminar.`

Exemplo:

```http
POST /api/routines/recalculate
Authorization: Bearer eyJ...exemplo
Content-Type: application/json

{ "ini": "2026-09-01", "fim": "2026-09-30", "empresa": 1, "pessoas": [123, 456] }
```

```json
{
  "ok": true,
  "job": { "id": "lx3k9a1b2c", "tipo": "recalculo", "total": 0, "feitos": 0, "erros": [], "status": "rodando", "mensagem": "Iniciando…", "inicio": 1790000000000 },
  "faixas": [{ "ini": "2026-09-01", "fim": "2026-09-30" }],
  "pessoas": 2,
  "fechados": 0
}
```

Depois, `GET /api/routines/job/lx3k9a1b2c` devolve, ao terminar, `status: "ok"` e uma `mensagem` como `"Recalculado 01/09/2026 a 30/09/2026: 2 de 2 colaborador(es)."`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/routines/recalculate" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"ini":"2026-09-01","fim":"2026-09-30","empresa":1,"pessoas":[123,456]}'
```

Resposta (200):

```json
{
  "ok": true,
  "job": {
    "id": "mgf1x2ab3c9d", "tipo": "recalculo", "base": "BASE_EXEMPLO",
    "total": 0, "feitos": 0, "erros": [], "status": "rodando", "mensagem": "Iniciando…", "inicio": 1791400000000
  },
  "faixas": [{ "ini": "2026-09-01", "fim": "2026-09-30" }],
  "pessoas": 2,
  "fechados": 0
}
```

Consulta do job (`GET /api/routines/job/mgf1x2ab3c9d`), ao terminar:

```json
{
  "ok": true,
  "job": {
    "id": "mgf1x2ab3c9d", "tipo": "recalculo", "base": "BASE_EXEMPLO",
    "total": 2, "feitos": 2, "erros": [], "status": "ok",
    "mensagem": "Recalculado 01/09/2026 a 30/09/2026: 2 de 2 colaborador(es).", "inicio": 1791400000000
  }
}
```

Erro (400):

```json
{ "ok": false, "error": "Nada a recalcular: só dias que já passaram são calculados (dia futuro nunca é calculado)." }
```

### 12.4 `POST /api/routines/afd/import`
- **Descrição:** lê o conteúdo de um AFD e identifica o leiaute.
  - **Portaria 1510:** marcação tipo 3, com PIS.
  - **Portaria 671:** marcação tipo 3 (REP-C) ou tipo 7 (REP-P), com CPF.

  Lê o número do REP (17 dígitos), o CNPJ e a razão social do cabeçalho. Marcações de dia futuro ou anteriores a `aPartir` ficam de fora, e NSRs já gravados para o mesmo REP são ignorados. Com `simular`, só devolve o resumo. Sem `simular`, inicia um job que:
  1. grava as marcações brutas, em lotes e com trava por número de série;
  2. registra a importação no log de auditoria;
  3. leva as marcações a cada colaborador, casando por PIS ou CPF dentro das empresas do usuário;
  4. recalcula os dias que receberam marcação. Isso só acontece se `calcular` não for `false` e o motor de cálculo estiver instalado.

  Marcações sem colaborador correspondente ficam gravadas e entram quando o cadastro for corrigido.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `texto` (string): conteúdo completo do arquivo AFD.
  - `nome` (string, opcional): nome do arquivo (até 120 caracteres, só para o resumo e o log).
  - `aPartir` (string AAAA-MM-DD, opcional): ignora marcações anteriores.
  - `simular` (boolean): `true` devolve só o resumo, sem gravar.
  - `calcular` (boolean, padrão true): `false` importa sem recalcular.
- **Resposta (200):**
  - Simulação: `{ ok:true, simulado:true, resumo }`
  - Nada novo: `{ ok:true, resumo, mensagem:'Nada novo para importar: todas as marcações deste AFD já estavam gravadas.' }`
  - Importação iniciada: `{ ok:true, resumo, job }`

  O objeto `resumo` tem:
  - `arquivo`, `leiaute`, `serie`, `cnpj`, `razao`
  - `lidas`, `ignoradas`, `futuras`, `antesDoCorte`, `jaImportadas`, `novas`, `semColaborador`
  - `de`, `ate`: primeira e última data das marcações novas.
- **Erros de negócio (400):**
  - `Arquivo vazio.`
  - `Não é um AFD: falta o cabeçalho (registro tipo 1).`
  - `Não achei o número do REP (17 dígitos) no cabeçalho do AFD.`
  - `Já existe uma rotina em andamento nesta base. Aguarde terminar.`

Exemplo (simulação):

```http
POST /api/routines/afd/import
Authorization: Bearer eyJ...exemplo
Content-Type: application/json

{ "nome": "AFD_exemplo.txt", "texto": "0000000001...(conteúdo do AFD)...", "simular": true }
```

```json
{
  "ok": true,
  "simulado": true,
  "resumo": {
    "arquivo": "AFD_exemplo.txt", "leiaute": "Portaria 671", "serie": "00000000000000000",
    "cnpj": "00000000000000", "razao": "EMPRESA EXEMPLO LTDA",
    "lidas": 120, "ignoradas": 0, "futuras": 0, "antesDoCorte": 0,
    "jaImportadas": 20, "novas": 100, "semColaborador": 2, "de": "2026-09-01", "ate": "2026-09-30"
  }
}
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/routines/afd/import" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"nome":"AFD_exemplo.txt","texto":"0000000001...(conteúdo do AFD)...","aPartir":"2026-09-01","calcular":true}'
```

Resposta (200), importação iniciada:

```json
{
  "ok": true,
  "resumo": {
    "arquivo": "AFD_exemplo.txt", "leiaute": "Portaria 671", "serie": "00000000000000000",
    "cnpj": "00000000000000", "razao": "EMPRESA EXEMPLO LTDA",
    "lidas": 120, "ignoradas": 0, "futuras": 0, "antesDoCorte": 0,
    "jaImportadas": 20, "novas": 100, "semColaborador": 2, "de": "2026-09-01", "ate": "2026-09-30"
  },
  "job": {
    "id": "mgf1y7cd4e2a", "tipo": "afd", "base": "BASE_EXEMPLO",
    "total": 0, "feitos": 0, "erros": [], "status": "rodando", "mensagem": "Iniciando…", "inicio": 1791400000000
  }
}
```

Consulta do job (`GET /api/routines/job/mgf1y7cd4e2a`), ao terminar:

```json
{
  "ok": true,
  "job": {
    "id": "mgf1y7cd4e2a", "tipo": "afd", "base": "BASE_EXEMPLO",
    "total": 10, "feitos": 10, "erros": [], "status": "ok",
    "mensagem": "AFD 00000000000000000 importado: 100 marcação(ões) nova(s) de 01/09/2026 a 30/09/2026 para 10 colaborador(es), dias recalculados. 2 marcação(ões) sem colaborador com esse PIS/CPF ficaram gravadas e entram quando o cadastro for corrigido.",
    "inicio": 1791400000000
  }
}
```

Erro (400):

```json
{ "ok": false, "error": "Não é um AFD: falta o cabeçalho (registro tipo 1)." }
```

### 12.5 `POST /api/routines/cleanup`
- **Descrição:** apaga **definitivamente** (DELETE físico, sem cópia) tudo o que pertence aos dias escolhidos:
  - marcações brutas;
  - marcações e abertura do dia (com o log de alteração dessas marcações);
  - eventos calculados, abonos e lançamentos manuais;
  - banco de horas (transferências);
  - resumo do fechamento;
  - locais das batidas.

  Só entram as tabelas que existem na base. O registro legal do REP-P (ARP) não é apagado.

  Há dois modos:
  - `dias` (padrão): de `de` (opcional; vazio = desde o começo) até `ate`.
  - `admissao`: apaga o que é anterior à data de admissão de cada colaborador. Uma batida bruta só sai se for anterior à admissão de todos os cadastros com o mesmo PIS/CPF.

  Com `simular`, só conta as linhas por item. Sem `simular`, exige `confirmacao: 'LIMPAR'` e inicia um job que apaga tudo numa única transação e grava o log de auditoria. Se algo falhar, nada é apagado, e a mensagem do job começa com `Nada foi apagado:`.
- **Quem pode chamar:** somente **master** (site/Bearer com `req.master`).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `modo` (string): `'dias'` (padrão) ou `'admissao'`.
  - `de` (string AAAA-MM-DD, opcional): só no modo `dias`.
  - `ate` (string AAAA-MM-DD): obrigatório no modo `dias`.
  - `empresa` (inteiro): obrigatório quando o usuário tem acesso restrito a empresas.
  - `pessoas` (array de inteiros, opcional): ids dos colaboradores.
  - `simular` (boolean): `true` só conta, sem apagar.
  - `confirmacao` (string): precisa ser exatamente `LIMPAR` para executar.
- **Resposta (200):**
  - Simulação: `{ ok:true, simulado:true, total, itens[] }`, com `itens[]` = `{ item, rotulo, linhas }`. Os valores possíveis de `item` são `brutas`, `marcacoes`, `eventos`, `abonos`, `lancamentos`, `banco`, `resumo` e `locais`.
  - Nada a apagar: `{ ok:true, mensagem:'Nada a apagar (<período>).' }`
  - Execução iniciada: `{ ok:true, job, total }`
- **Erros de negócio:**
  - 403 `Somente o usuário master pode apagar dias.`
  - 400 `Informe até que dia apagar.`
  - 400 `A data inicial não pode ser maior que a final.`
  - 400 `Escolha uma empresa do seu acesso.`
  - 400 `Digite LIMPAR para confirmar.`
  - 400 `Já existe uma rotina em andamento nesta base. Aguarde terminar.`

Exemplo (simulação):

```http
POST /api/routines/cleanup
Authorization: Bearer eyJ...exemplo
Content-Type: application/json

{ "modo": "dias", "de": "2026-09-01", "ate": "2026-09-02", "empresa": 1, "simular": true }
```

```json
{ "ok": true, "simulado": true, "total": 42,
  "itens": [ { "item": "brutas", "rotulo": "Marcações brutas (relógio/AFD/app)", "linhas": 20 },
             { "item": "marcacoes", "rotulo": "Marcações e abertura do dia", "linhas": 22 } ] }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/routines/cleanup" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"modo":"dias","de":"2026-09-01","ate":"2026-09-02","empresa":1,"confirmacao":"LIMPAR"}'
```

Resposta (200), execução iniciada:

```json
{
  "ok": true,
  "job": {
    "id": "mgf1z0ef5b7c", "tipo": "limpeza", "base": "BASE_EXEMPLO",
    "total": 0, "feitos": 0, "erros": [], "status": "rodando", "mensagem": "Iniciando…", "inicio": 1791400000000
  },
  "total": 42
}
```

Consulta do job (`GET /api/routines/job/mgf1z0ef5b7c`), ao terminar:

```json
{
  "ok": true,
  "job": {
    "id": "mgf1z0ef5b7c", "tipo": "limpeza", "base": "BASE_EXEMPLO",
    "total": 42, "feitos": 42, "erros": [], "status": "ok",
    "mensagem": "Dias 01/09/2026 a 02/09/2026 apagados: 42 registro(s) (marcações brutas (relógio/afd/app): 20; marcações e abertura do dia: 22).",
    "inicio": 1791400000000
  }
}
```

Erro (403):

```json
{ "ok": false, "error": "Somente o usuário master pode apagar dias." }
```

Erro (400):

```json
{ "ok": false, "error": "Digite LIMPAR para confirmar." }
```

### 12.6 `GET /api/routines/daily`
- **Descrição:** ponto diário, com a grade de um único dia para todos os colaboradores da empresa. Entram os colaboradores admitidos até o dia, não excluídos, e não desligados ou desligados com data igual ou posterior ao dia. Para dia que já passou, antes de montar a grade, traz para cada colaborador as batidas novas do relógio/app daquele dia e só realinha as marcações (rotina `calculo_001`) se entrou alguma. Uma falha nessa etapa é ignorada. Usa `montarGrade` (a mesma do Tratamento de ponto) com período = o dia, processando até 6 colaboradores em paralelo. As ações sobre a grade (incluir, desconsiderar, abonar, recalcular) usam as rotas do Tratamento.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:**
  - `dia` (string AAAA-MM-DD): obrigatório.
  - `empresa` (inteiro): obrigatório.
- **Corpo (JSON):** nenhum.
- **Resposta (200):**
  - `ok` (true)
  - `dia`
  - `futuro` (boolean): true quando o dia é posterior a hoje.
  - `itens[]`: `{ pk, nome, cracha, departamento, jaFechado, dia }`, onde `dia` é a linha do dia na grade do tratamento. Em caso de falha no colaborador, o item vem como `{ pk, nome, cracha, departamento, erro }`.
- **Erros de negócio (400):**
  - `Tratamento indisponível.`
  - `Escolha o dia.`
  - `Escolha a empresa.`

**Exemplo**

```bash
curl "http://localhost:3000/api/routines/daily?dia=2026-10-06&empresa=1" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "dia": "2026-10-06",
  "futuro": false,
  "itens": [
    {
      "pk": 123, "nome": "ANA EXEMPLO DA SILVA", "cracha": 1001, "departamento": "ADMINISTRATIVO", "jaFechado": false,
      "dia": {
        "data": "2026-10-06", "diaSemana": "Terça-Feira", "dsm": 2, "status": "ok", "jornada": "08:00 - 17:00",
        "horario": 1, "atividade": 1, "atividadeNome": "Dia normal", "parametro": 1, "parametroId": 1,
        "marcas": [{ "id": 9001, "hora": "08:00", "tipo": "O", "deslocamento": 0, "relogio": "00000000000000000", "local": null }],
        "eventos": ["08:00", null], "outros": [], "eventosDia": [], "abono": null
      }
    }
  ]
}
```

Erro (400):

```json
{ "ok": false, "error": "Escolha a empresa." }
```

### 12.7 `GET /api/routines/allowance-schedules`
- **Descrição:** lista as programações de abono (ordenadas por código) e sugere o próximo código. O motor de cálculo aplica a programação quando calcula o dia: abona o evento de origem (todo ou até X minutos, desde que esteja entre o mínimo e o máximo) e lança no evento destino.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items[], proximoCodigo }`. Cada item tem:
  - `id`, `codigo`, `descricao`
  - `tipo`: `T` = todo, `P` = parcial.
  - `valor`
  - `origem`, `destino`: "código – descrição" do evento.
  - `justificativa`
  - `datas`: quantidade de datas.
  - `primeira`, `ultima`: primeira e última data.
  - `pessoas`: quantidade de colaboradores.
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/routines/allowance-schedules" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    {
      "id": 5, "codigo": 1, "descricao": "ABONO VÉSPERA DE FERIADO", "tipo": "T", "valor": 0,
      "origem": "20 – FALTA", "destino": "30 – ABONO", "justificativa": "FERIADO MUNICIPAL",
      "datas": 2, "primeira": "2026-11-01", "ultima": "2026-12-24", "pessoas": 42
    }
  ],
  "proximoCodigo": 2
}
```

### 12.8 `GET /api/routines/allowance-schedules/:id`
- **Descrição:** detalhe de uma programação de abono, com as datas e os colaboradores. Os dados vêm da rotina de banco `retorna_programacao_abono`.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro), id da programação.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, programacao, datas[], pessoas[] }`.
  - `programacao`: `{ id, codigo, descricao, atuacao, tipo, valor, minimo, maximo, origem, destino, justificativa }`
  - `datas[]`: strings AAAA-MM-DD.
  - `pessoas[]`: `{ pk, nome, cracha, empresa }`
- **Erros de negócio:** 400 `Programação não encontrada.`

**Exemplo**

```bash
curl "http://localhost:3000/api/routines/allowance-schedules/5" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "programacao": {
    "id": 5, "codigo": 1, "descricao": "ABONO VÉSPERA DE FERIADO", "atuacao": "A", "tipo": "T",
    "valor": 0, "minimo": 0, "maximo": 0, "origem": 20, "destino": 30, "justificativa": null
  },
  "datas": ["2026-11-01", "2026-12-24"],
  "pessoas": [{ "pk": 123, "nome": "ANA EXEMPLO DA SILVA", "cracha": 1001, "empresa": 1 }]
}
```

Erro (400):

```json
{ "ok": false, "error": "Programação não encontrada." }
```

### 12.9 `POST /api/routines/allowance-schedules`
- **Descrição:** inclui (sem `id` ou com `id` 0) ou altera uma programação de abono. A gravação é feita pela rotina de banco original `salva_programacao_abonos`, que recebe colaboradores e datas em XML. Todos os colaboradores precisam estar nas empresas do usuário. A resposta traz `antes` (datas e pessoas da versão anterior), para a tela oferecer o recálculo do que mudou. A rota em si não recalcula nada.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `id` (inteiro, opcional): id para alteração.
  - `codigo` (inteiro ≥ 1)
  - `descricao` (string): até 100 caracteres.
  - `origem` (inteiro ≥ 1): evento a abonar.
  - `destino` (inteiro ≥ 1): evento de abono.
  - `justificativa` (inteiro, opcional)
  - `tipo` (string): `'T'` todo (padrão) ou `'P'` parcial.
  - `valor` (inteiro ≥ 1): horas a abonar; obrigatório quando `tipo = 'P'`.
  - `atuacao` (string): `'A'` (padrão), `'E'` ou `'S'`.
  - `minimo`, `maximo` (inteiro, opcionais)
  - `datas` (array de strings AAAA-MM-DD): 1 a 1000.
  - `pessoas` (array de inteiros): ids de colaboradores, pelo menos 1.
- **Resposta (200):**
  - `ok` (true)
  - `id`
  - `mensagem`: `'Programação de abono salva.'`
  - `antes`: `{ datas[], pessoas[] }`
- **Erros de negócio (400):**
  - `<campo> inválido.`: o nome do campo é `Id`, `Código`, `Evento a abonar`, `Evento de abono`, `Justificativa`, `Horas a abonar`, `Mínimo` ou `Máximo`.
  - `Informe a descrição.`
  - `O máximo não pode ser menor que o mínimo.`
  - `Inclua pelo menos uma data.`
  - `Máximo de 1000 datas por programação.`
  - `Escolha pelo menos um colaborador.`
  - `Há colaborador fora do seu acesso.`
  - A mensagem devolvida pela rotina de banco, ou `Não foi possível salvar.`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/routines/allowance-schedules" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"codigo":2,"descricao":"ABONO PARCIAL DE ATRASO","origem":21,"destino":30,"tipo":"P","valor":1,"atuacao":"A","minimo":0,"maximo":60,"datas":["2026-12-24"],"pessoas":[123,456]}'
```

Resposta (200):

```json
{
  "ok": true,
  "id": 6,
  "mensagem": "Programação de abono salva.",
  "antes": { "datas": [], "pessoas": [] }
}
```

Erro (400):

```json
{ "ok": false, "error": "Há colaborador fora do seu acesso." }
```

### 12.10 `DELETE /api/routines/allowance-schedules/:id`
- **Descrição:** exclui uma programação de abono pela rotina de banco original `exclui_programacao_abono`. Devolve as datas e as pessoas que ela tinha, para a tela oferecer o recálculo.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro), id da programação.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, mensagem:'Programação excluída.', antes:{ datas[], pessoas[] } }`
- **Erros de negócio:** 400 com a mensagem devolvida pela rotina de banco, ou `Não foi possível excluir.`

**Exemplo**

```bash
curl -X DELETE "http://localhost:3000/api/routines/allowance-schedules/6" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "mensagem": "Programação excluída.",
  "antes": { "datas": ["2026-12-24"], "pessoas": [123, 456] }
}
```

Erro (400):

```json
{ "ok": false, "error": "Não foi possível excluir." }
```

---

### 12.11 Tabelas do banco usadas

Tabelas usadas nas consultas deste arquivo:

- `hs_tb_01170`
- `hs_tb_01050`
- `hs_tb_01060`
- `hs_tb_01171`
- `hs_tb_01175`
- `hs_tb_01311`
- `hs_tb_01310`
- `hs_tb_01320`
- `hs_tb_01321`
- `hs_tb_01322`
- `hs_tb_01323`
- `hs_tb_01900`
- `loc_batidas_api`
- `hs_tb_01982`
- `hs_tb_01981`
- `hs_tb_01370`
- `hs_tb_01371`
- `hs_tb_01372`
- `hs_tb_01100`
- `hs_tb_01180`

Catálogos consultados: `pg_proc`, para verificar se o motor `apontamento_calculo` existe, e `information_schema.tables`.

Rotinas de banco chamadas:
- `calculo_001`
- `apontamento_calculo`
- `retorna_programacao_abono`
- `salva_programacao_abonos`
- `exclui_programacao_abono`

O módulo também usa `importarBrutas`, de `routes/batida.js`, que acessa suas próprias tabelas.

### 12.12 Jobs automáticos

Nenhum agendamento (não há `setInterval` nem cron). O recálculo, a importação de AFD e a limpeza rodam como jobs em segundo plano disparados pelas próprias rotas. Eles ficam guardados em memória (`Map`) e são consultados por `GET /api/routines/job/:id`, com no máximo um job rodando por base.

---

## 13. EPI e gestor de materiais (routes/epi.js)

Este módulo controla a entrega, a devolução, o transporte e o descarte de EPIs, uniformes, ferramentas e materiais. Cada operação gera um termo em PDF assinado pelo rosto: a foto tirada na hora é comparada com a face cadastrada. Também cuida de:

- cadastro de materiais, com o CA guardado na mesma tabela;
- consulta à base oficial CAEPI do Ministério do Trabalho, gravada no schema master;
- perfis de materiais ligados aos cargos (`hs_tb_01160`);
- almoxarifados, estoque, transações e inventário;
- painel de alertas.

As tabelas `epi_*_api` de cada base são criadas no primeiro uso (`garantir`). Na mesma hora entram o almoxarifado `1` ("ALMOXARIFADO CENTRAL"), os textos padrão dos termos e os motivos padrão: E01..E06 (entrega, tipo 0), D01..D04 (devolução, tipo 1), P01 (perda, tipo 2) e X01..X05 (descarte, tipo 3).

Um movimento passa por estes status:

- Nasce como `PENDENTE`.
- Ao ser concluído vira `CONCLUIDO`. No `TRANSPORTE`, a primeira conclusão leva a `EM_TRANSITO`, e a segunda (chegada) leva a `CONCLUIDO`.
- Também pode ir para `CANCELADO`.

Todas as rotas `/api/ppe/*` passam pelo wrapper `comPool`. Quando a regra de negócio falha, a resposta é `{ ok:false, error }` com o status da `ErroEpi`, que é 400 por padrão. Em exceção inesperada, a resposta é **500** com `error: "Erro: " + e.message`.

**Gestor de materiais e `viaGestor`.** O "gestor" é um colaborador (pk de `hs_tb_01170`) marcado na tabela `epi_gestor_api`. A marcação é feita em Cadastros > Pessoas, pela rota `POST /api/ppe/managers/:pk`. Ele usa o app de ponto em "modo gestor" e é reconhecido pelo rosto no aparelho, que então envia o pk dele.

As rotas `/api/app/ppe/manager/*` são atalhos para rotas do site, com este funcionamento:

1. `viaGestor` lê `gestor` em `query.gestor` ou, se ausente, em `body.gestor`.
2. Confere se esse pk existe em `epi_gestor_api` (`gestorDe`). Se não existir, devolve **403** "Só gestor de materiais usa o almoxarifado pelo app (marque em Cadastros > Pessoas)."
3. Define `req.session.login = "gestor <NOME>"` (até 80 caracteres). Esse login fica registrado como usuário em criado_por, concluido_por e nas transações.
4. Aplica um ajuste opcional na requisição.
5. Chama o mesmo handler da rota do site correspondente.

Portanto, essas rotas exigem o token do aparelho (`Device`), ou do site, e mais o parâmetro `gestor` com o pk de um gestor válido.

### 13.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| GET | `/api/ppe/ca/:ca` | Consulta um CA na base oficial CAEPI |
| GET | `/api/ppe/ca-registry/status` | Status da base CAEPI (quantidade, última atualização) |
| — | ~~`/api/ppe/ca-registry/update`~~ | Removida: a base CAEPI atualiza sozinha todo dia às 03:15 |
| GET | `/api/ppe/materials` | Lista materiais (com estoque, circulação, situação do CA) |
| GET | `/api/ppe/materials/:id` | Detalhe de um material + estoque por almoxarifado + CA oficial |
| GET | `/api/ppe/materials/:id/photo` | Foto do material (imagem) |
| POST | `/api/ppe/materials` | Cadastra material |
| PUT | `/api/ppe/materials/:id` | Altera material |
| POST | `/api/ppe/materials/:id/photo` | Grava a foto do material (arquivo/câmera ou link ConsultaCA) |
| GET | `/api/ppe/job-titles` | Cargos (funções) com nº de pessoas e perfis ligados |
| GET | `/api/ppe/profiles` | Perfis de materiais com itens e cargos |
| POST | `/api/ppe/profiles` | Cria/altera perfil de materiais |
| GET | `/api/ppe/support` | Almoxarifados, motivos, parâmetros e status CAEPI |
| POST | `/api/ppe/warehouse` | Cria/altera almoxarifado |
| POST | `/api/ppe/params` | Salva parâmetros (textos dos termos, alertas, bloqueio) |
| GET | `/api/ppe/stock` | Saldo de estoque e últimas transações |
| POST | `/api/ppe/stock/entry` | Entrada de estoque ou ajuste por contagem |
| GET | `/api/ppe/employees` | Busca colaboradores (nome/crachá) |
| GET | `/api/ppe/employees/:pk` | Ficha EPI do colaborador (perfil, posse, histórico) |
| POST | `/api/ppe/movements` | Cria movimento PENDENTE (entrega, devolução, transporte, descarte) |
| GET | `/api/ppe/movements` | Lista/apura movimentos |
| GET | `/api/ppe/movements/:id` | Detalhe de um movimento |
| POST | `/api/ppe/movements/:id/cancel` | Cancela movimento pendente |
| POST | `/api/ppe/movements/:id/complete` | Conclui com rosto (ou senha) e movimenta estoque; chegada de transporte |
| GET | `/api/ppe/movements/:id/term` | Termo do movimento em PDF |
| GET | `/api/ppe/inventory` | Itens do almoxarifado para contagem + histórico de inventários |
| POST | `/api/ppe/inventory` | Registra inventário e ajusta o estoque |
| GET | `/api/ppe/inventory/:id/term` | Termo de inventário em PDF |
| GET | `/api/app/ppe` | App: "Meus EPIs" (posse, perfil, catálogo, requisições, se é gestor) |
| GET | `/api/app/ppe/photo/:id` | App: foto de material ativo |
| POST | `/api/app/ppe/request` | App: requisição de entrega (somente gestor) |
| GET | `/api/ppe/managers/:pk` | Diz se o colaborador é gestor de materiais |
| POST | `/api/ppe/managers/:pk` | Marca/desmarca gestor de materiais |
| GET | `/api/ppe/managers` | Lista gestores de materiais |
| GET | `/api/app/ppe/manager/pending` | Gestor: entregas pendentes |
| GET | `/api/app/ppe/manager/employees` | Gestor: busca colaboradores |
| GET | `/api/app/ppe/manager/employees/:pk` | Gestor: ficha EPI do colaborador |
| GET | `/api/app/ppe/manager/materials` | Gestor: materiais ativos |
| POST | `/api/app/ppe/manager/movements` | Gestor: cria entrega ou descarte |
| GET | `/api/app/ppe/manager/support` | Gestor: dados de apoio |
| GET | `/api/app/ppe/manager/inventory` | Gestor: itens para contagem + histórico |
| GET | `/api/app/ppe/manager/panel` | Gestor: painel |
| GET | `/api/app/ppe/manager/movements` | Gestor: lista/apuração de movimentos |
| GET | `/api/app/ppe/manager/movements/:id/term` | Gestor: termo do movimento (PDF) |
| GET | `/api/app/ppe/manager/inventory/:id/term` | Gestor: termo de inventário (PDF) |
| GET | `/api/app/ppe/manager/ca/:ca` | Gestor: consulta CA |
| POST | `/api/app/ppe/manager/materials` | Gestor: cadastra material |
| PUT | `/api/app/ppe/manager/materials/:id` | Gestor: altera material |
| POST | `/api/app/ppe/manager/materials/:id/photo` | Gestor: foto do material |
| POST | `/api/app/ppe/manager/inventory` | Gestor: registra inventário |
| POST | `/api/app/ppe/manager/movements/:id/complete` | Gestor: conclui movimento com o rosto |
| GET | `/api/ppe/panel` | Painel (alertas de CA, estoque baixo, trocas, pendências, mensal) |

---

### 13.1 `GET /api/ppe/ca/:ca`
- **Descrição:** Consulta o CA na base oficial CAEPI (tabela do schema master). O número é normalizado: só dígitos, sem zeros à esquerda, até 10 caracteres.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `ca` (string): número do CA.
- **Query:** nenhum.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, ca:{ ca, validade (YYYY-MM-DD|null), situacao, fabricante, equipamento, descricao, marca, referencia, cor, aprovado_para, norma, natureza }, consultaca: "https://consultaca.com/<ca>" }`.
- **Erros de negócio:** 404 "CA não encontrado na base oficial do Ministério do Trabalho. Confira o número (ou atualize a base de CA)."

**Exemplo**

```bash
curl "http://localhost:3000/api/ppe/ca/12345" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "ca": {
    "ca": "12345",
    "validade": "2028-03-15",
    "situacao": "VÁLIDO",
    "fabricante": "FABRICANTE EXEMPLO LTDA",
    "equipamento": "LUVA DE SEGURANÇA",
    "descricao": "Luva de segurança confeccionada em vaqueta...",
    "marca": "MARCA EXEMPLO",
    "referencia": "REF-01",
    "cor": "BRANCA",
    "aprovado_para": "PROTEÇÃO DAS MÃOS CONTRA AGENTES ABRASIVOS E ESCORIANTES.",
    "norma": "EN 388:2016",
    "natureza": "Nacional"
  },
  "consultaca": "https://consultaca.com/12345"
}
```

Erro (404):

```json
{ "ok": false, "error": "CA não encontrado na base oficial do Ministério do Trabalho. Confira o número (ou atualize a base de CA)." }
```

### 13.2 `GET /api/ppe/ca-registry/status`
- **Descrição:** Mostra quantos CAs há na base oficial e quando ela foi atualizada pela última vez.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, cas (int), atualizado_em (timestamp|null), atualizando (bool: há atualização em andamento) }`.
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/ppe/ca-registry/status" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true, "cas": 98765, "atualizado_em": "2026-10-07T09:00:12.345Z", "atualizando": false }
```

### 13.3 Atualização da base CAEPI (sem rota)
- **Removida em 23/10/2026:** `POST /api/ppe/ca-registry/update` não existe mais. A base oficial de CA é baixada **uma vez por dia, às 03:15**, pela tarefa do servidor (`Tarefas` → `EpiRotas.autoCaepi`), sem interação de usuário. Ao subir, a API só baixa se a base estiver vazia. O andamento aparece em `GET /api/ppe/ca-registry/status`.

### 13.4 `GET /api/ppe/materials`
- **Descrição:** Lista os materiais ordenados pela descrição. A validade e a situação do CA vêm da base oficial; se o CA não estiver nela, valem os dados gravados no material.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** `todos` (string): `1` inclui os inativos. Por padrão, só os ativos.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items:[...] }`. Cada item tem:
  - identificação: `id, codigo, descricao, tipo, ativo`;
  - dados do CA: `ca, ca_validade, ca_situacao, ca_fabricante, ca_equipamento`;
  - regras e valores: `troca_dias, valor_unit, estoque_minimo, max_requisicao, controla_estoque`;
  - foto: `tem_foto, foto_origem`;
  - `estoque` (soma de todos os almoxarifados) e `circulacao` (entregue menos devolvido, só movimentos concluídos);
  - `ca_oficial` (bool), `ca_vencido` (bool) e `ca_dias` (dias até a validade).
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/ppe/materials?todos=1" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    {
      "id": 3,
      "codigo": "LUV-001",
      "descricao": "LUVA DE VAQUETA",
      "tipo": "EPI",
      "ca": "12345",
      "ca_validade": "2028-03-15",
      "ca_situacao": "VÁLIDO",
      "ca_fabricante": "FABRICANTE EXEMPLO LTDA",
      "ca_equipamento": "LUVA DE SEGURANÇA",
      "troca_dias": 90,
      "valor_unit": "18.50",
      "estoque_minimo": 10,
      "max_requisicao": 2,
      "controla_estoque": true,
      "ativo": true,
      "tem_foto": true,
      "foto_origem": "consultaca",
      "estoque": 42,
      "circulacao": 15,
      "ca_oficial": true,
      "ca_vencido": false,
      "ca_dias": 525
    }
  ]
}
```

### 13.5 `GET /api/ppe/materials/:id`
- **Descrição:** Detalhe do material, com o estoque por almoxarifado e o registro oficial do CA.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (int).
- **Query:** nenhum.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, material:{...os mesmos campos de 13.4}, estoque:[{ almox, descricao, quantidade, localizacao }], caOficial:{...como em 13.1}|null }`.
- **Erros de negócio:** 404 "Material não encontrado."

**Exemplo**

```bash
curl "http://localhost:3000/api/ppe/materials/3" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "material": {
    "id": 3, "codigo": "LUV-001", "descricao": "LUVA DE VAQUETA", "tipo": "EPI",
    "ca": "12345", "ca_validade": "2028-03-15", "ca_situacao": "VÁLIDO",
    "ca_fabricante": "FABRICANTE EXEMPLO LTDA", "ca_equipamento": "LUVA DE SEGURANÇA",
    "troca_dias": 90, "valor_unit": "18.50", "estoque_minimo": 10, "max_requisicao": 2,
    "controla_estoque": true, "ativo": true, "tem_foto": true, "foto_origem": "consultaca",
    "estoque": 42, "circulacao": 15, "ca_oficial": true, "ca_vencido": false, "ca_dias": 525
  },
  "estoque": [
    { "almox": "1", "descricao": "ALMOXARIFADO CENTRAL", "quantidade": 42, "localizacao": null }
  ],
  "caOficial": {
    "ca": "12345", "validade": "2028-03-15", "situacao": "VÁLIDO",
    "fabricante": "FABRICANTE EXEMPLO LTDA", "equipamento": "LUVA DE SEGURANÇA",
    "descricao": "Luva de segurança confeccionada em vaqueta...", "marca": "MARCA EXEMPLO",
    "referencia": "REF-01", "cor": "BRANCA", "aprovado_para": "PROTEÇÃO DAS MÃOS...",
    "norma": "EN 388:2016", "natureza": "Nacional"
  }
}
```

Erro (404):

```json
{ "ok": false, "error": "Material não encontrado." }
```

### 13.6 `GET /api/ppe/materials/:id/photo`
- **Descrição:** Devolve a foto gravada do material.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (int).
- **Query:** nenhum.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** os bytes da imagem, com `Cache-Control: private, max-age=300`.
- **Content-Type:** o `foto_tipo` gravado (`image/jpeg`, `image/png` ou `image/webp`). Se não houver, `image/jpeg`.
- **Erros de negócio:** 404 com corpo vazio quando não há foto.

**Exemplo**

Resposta: arquivo `Content-Type: image/jpeg` (ou `image/png` / `image/webp`, conforme o `foto_tipo` gravado). Sem foto: 404 com corpo vazio.

```bash
curl "http://localhost:3000/api/ppe/materials/3/photo" \
  -H "Authorization: Bearer $TOKEN" \
  -o material-3.jpg
```

### 13.7 `POST /api/ppe/materials`
- **Descrição:** Cadastra um material. Se o CA for informado, ele é conferido na base oficial, que então preenche validade, situação, fabricante, equipamento e descrição.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):**
  - `codigo` (string, até 40): obrigatório.
  - `descricao` (string, até 200): obrigatório, gravada em maiúsculas.
  - `tipo` (string): `EPI`, `UNIFORME`, `FERRAMENTA` ou `MATERIAL`. O padrão é `EPI`.
  - `ca` (string|número): opcional.
  - `caManual` (bool): `true` aceita um CA que não está na base oficial; a situação fica `INFORMADO`.
  - `caValidade` (string YYYY-MM-DD): usada quando o CA não está na base.
  - `caFabricante` (string): usado quando o CA não está na base.
  - `trocaDias` (int): periodicidade de troca.
  - `valorUnit` (número).
  - `estoqueMinimo` (int).
  - `maxRequisicao` (int).
  - `controlaEstoque` (bool): o padrão é true.
  - `ativo` (bool): o padrão é true.
- **Resposta (200):** `{ ok:true, id, mensagem:"Material cadastrado." }`.
- **Erros de negócio:**
  - 400 "Informe o código do material.";
  - 400 "Informe a descrição do material.";
  - 409 "Já existe um material com o código <codigo>.";
  - 400 `O CA <ca> não está na base oficial do Ministério do Trabalho. Confira o número ou marque "CA fora da base oficial".`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/ppe/materials" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "codigo": "LUV-001",
    "descricao": "Luva de vaqueta",
    "tipo": "EPI",
    "ca": "12345",
    "trocaDias": 90,
    "valorUnit": 18.5,
    "estoqueMinimo": 10,
    "maxRequisicao": 2,
    "controlaEstoque": true,
    "ativo": true
  }'
```

Resposta (200):

```json
{ "ok": true, "id": 3, "mensagem": "Material cadastrado." }
```

Erro (409):

```json
{ "ok": false, "error": "Já existe um material com o código LUV-001." }
```

### 13.8 `PUT /api/ppe/materials/:id`
- **Descrição:** Altera um material. Aplica as mesmas regras e validações do cadastro e atualiza `atualizado_em`.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (int).
- **Query:** nenhum.
- **Corpo (JSON):** os mesmos campos de 13.7.
- **Resposta (200):** `{ ok:true, id, mensagem:"Material atualizado." }`.
- **Erros de negócio:** os mesmos de 13.7, mais 404 "Material não encontrado."

**Exemplo**

```bash
curl -X PUT "http://localhost:3000/api/ppe/materials/3" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "codigo": "LUV-001",
    "descricao": "Luva de vaqueta cano curto",
    "tipo": "EPI",
    "ca": "12345",
    "trocaDias": 60,
    "valorUnit": 19.9,
    "estoqueMinimo": 15,
    "controlaEstoque": true,
    "ativo": true
  }'
```

Resposta (200):

```json
{ "ok": true, "id": 3, "mensagem": "Material atualizado." }
```

Erro (400):

```json
{ "ok": false, "error": "O CA 12345 não está na base oficial do Ministério do Trabalho. Confira o número ou marque \"CA fora da base oficial\"." }
```

### 13.9 `POST /api/ppe/materials/:id/photo`
- **Descrição:** Grava a foto do material de uma de duas formas:
  - imagem em dataURL (arquivo ou câmera);
  - link da foto no ConsultaCA. O link precisa ser `https://consultaca.com/files/fotos_ca/<CA>-<n>.jpg|jpeg|png|webp` (com ou sem `www.`). O servidor baixa a imagem, e o CA do link precisa ser o mesmo do material.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (int).
- **Query:** nenhum.
- **Corpo (JSON):**
  - `url` (string): link do ConsultaCA. É uma alternativa ao `dataUrl`.
  - `dataUrl` (string): `data:image/jpeg|png|webp;base64,...`.
  - `camera` (bool): marca a origem como `camera`; sem ele, a origem é `arquivo`.
- **Resposta (200):** `{ ok:true, mensagem:"Foto do material salva.", origem:"consultaca"|"camera"|"arquivo" }`.
- **Erros de negócio:**
  - 404 "Material não encontrado.";
  - 400 "Link inválido.";
  - 400 "Use o link da FOTO do equipamento no ConsultaCA (clique com o botão direito na foto > Copiar endereço da imagem).";
  - 400 "Essa foto é do CA <x>, mas o material é do CA <y>.";
  - 400 "Não foi possível baixar a foto do ConsultaCA.";
  - 400 "Envie uma imagem JPG, PNG ou WEBP.";
  - 400 "Imagem vazia ou grande demais (máx. 4 MB)." (menos de 500 bytes ou mais de 4 MB).

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/ppe/materials/3/photo" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "url": "https://consultaca.com/files/fotos_ca/12345-1.jpg" }'
```

Ou, com imagem da câmera:

```bash
curl -X POST "http://localhost:3000/api/ppe/materials/3/photo" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "dataUrl": "data:image/jpeg;base64,/9j/4AAQ...exemplo", "camera": true }'
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Foto do material salva.", "origem": "consultaca" }
```

Erro (400):

```json
{ "ok": false, "error": "Essa foto é do CA 54321, mas o material é do CA 12345." }
```

### 13.10 `GET /api/ppe/job-titles`
- **Descrição:** Lista os cargos (funções) que não foram excluídos, com a quantidade de pessoas ativas em cada um e os perfis de materiais ligados.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items:[{ id, codigo, descricao, pessoas (int), perfis (string com as descrições separadas por vírgula) }] }`.
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/ppe/job-titles" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "id": 4, "codigo": 12, "descricao": "AUXILIAR DE PRODUÇÃO", "pessoas": 18, "perfis": "KIT PRODUÇÃO, UNIFORME BÁSICO" },
    { "id": 7, "codigo": 15, "descricao": "ELETRICISTA", "pessoas": 3, "perfis": null }
  ]
}
```

### 13.11 `GET /api/ppe/profiles`
- **Descrição:** Lista os perfis de materiais com seus itens e cargos.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items:[{ id, codigo, descricao, ativo, materiais:[{ perfil_id, material_id, quantidade, troca_dias, descricao, ca }], cargos:[{ perfil_id, cargo_id, descricao }] }] }`.
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/ppe/profiles" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    {
      "id": 2,
      "codigo": "PROD",
      "descricao": "KIT PRODUÇÃO",
      "ativo": true,
      "materiais": [
        { "perfil_id": 2, "material_id": 3, "quantidade": 2, "troca_dias": 90, "descricao": "LUVA DE VAQUETA", "ca": "12345" }
      ],
      "cargos": [
        { "perfil_id": 2, "cargo_id": 4, "descricao": "AUXILIAR DE PRODUÇÃO" }
      ]
    }
  ]
}
```

### 13.12 `POST /api/ppe/profiles`
- **Descrição:** Cria um perfil (sem `id`) ou altera um existente (com `id`). Os materiais e os cargos do perfil são substituídos por inteiro, numa transação.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):**
  - `id` (int, opcional);
  - `codigo` (string, até 40);
  - `descricao` (string, até 200, gravada em maiúsculas);
  - `ativo` (bool, usado só na alteração);
  - `materiais` (array de `{ materialId (int), quantidade (int, mínimo 1), trocaDias (int) }`);
  - `cargos` (array de ids de cargo, int).
- **Resposta (200):** `{ ok:true, id, mensagem:"Perfil de materiais salvo." }`.
- **Erros de negócio:**
  - 400 "Informe código e descrição do perfil.";
  - 409 "Já existe um perfil com o código <codigo>."

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/ppe/profiles" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "codigo": "PROD",
    "descricao": "Kit produção",
    "materiais": [
      { "materialId": 3, "quantidade": 2, "trocaDias": 90 },
      { "materialId": 5, "quantidade": 1, "trocaDias": 180 }
    ],
    "cargos": [4, 9]
  }'
```

Resposta (200):

```json
{ "ok": true, "id": 2, "mensagem": "Perfil de materiais salvo." }
```

Erro (409):

```json
{ "ok": false, "error": "Já existe um perfil com o código PROD." }
```

### 13.13 `GET /api/ppe/support`
- **Descrição:** Reúne os dados de apoio para as telas: almoxarifados, motivos, parâmetros e status da base CAEPI.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):** nenhum.
- **Resposta (200):**
  - `almox:[{ codigo, descricao, ativo }]`;
  - `motivos:[{ id, codigo, descricao, tipo (0 entrega, 1 devolução, 2 perda, 3 descarte), volta_estoque, ativo }]`;
  - `param` (a linha de `epi_param_api`): `texto_entrega, texto_devolucao, texto_transporte, texto_descarte, dias_alerta_ca, dias_alerta_troca, bloqueia_sem_estoque`;
  - `caepi:{ cas, atualizado_em }|null`.
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/ppe/support" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "almox": [
    { "codigo": "1", "descricao": "ALMOXARIFADO CENTRAL", "ativo": true },
    { "codigo": "2", "descricao": "ALMOXARIFADO OBRA NORTE", "ativo": true }
  ],
  "motivos": [
    { "id": 1, "codigo": "E01", "descricao": "ADMISSÃO", "tipo": 0, "volta_estoque": true, "ativo": true },
    { "id": 7, "codigo": "D01", "descricao": "DEVOLUÇÃO EM BOM ESTADO", "tipo": 1, "volta_estoque": true, "ativo": true }
  ],
  "param": {
    "id": true,
    "texto_entrega": "Declaro que recebi de {EMPRESA} os equipamentos e materiais relacionados abaixo...",
    "texto_devolucao": "Declaro que devolvi a {EMPRESA} os equipamentos e materiais relacionados abaixo...",
    "texto_transporte": "Declaro que retirei de {ORIGEM} os materiais relacionados abaixo para transporte até {DESTINO}...",
    "dias_alerta_ca": 30,
    "dias_alerta_troca": 7,
    "bloqueia_sem_estoque": false,
    "texto_descarte": null
  },
  "caepi": { "cas": 98765, "atualizado_em": "2026-10-07T09:00:12.345Z" }
}
```

### 13.14 `POST /api/ppe/warehouse`
- **Descrição:** Cria ou altera um almoxarifado (upsert pelo código).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):** `codigo` (string, até 30); `descricao` (string, até 120, gravada em maiúsculas); `ativo` (bool, padrão true).
- **Resposta (200):** `{ ok:true, mensagem:"Almoxarifado salvo." }`.
- **Erros de negócio:** 400 "Informe código e nome do almoxarifado."

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/ppe/warehouse" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "codigo": "2", "descricao": "Almoxarifado obra norte", "ativo": true }'
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Almoxarifado salvo." }
```

Erro (400):

```json
{ "ok": false, "error": "Informe código e nome do almoxarifado." }
```

### 13.15 `POST /api/ppe/params`
- **Descrição:** Salva os parâmetros do módulo. Um texto deixado vazio volta ao texto padrão.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):**
  - `textoEntrega`, `textoDevolucao`, `textoTransporte`, `textoDescarte` (string, até 4000). Aceitam as marcas `{EMPRESA}`, `{ORIGEM}` e `{DESTINO}`.
  - `diasAlertaCa` (int, de 1 a 365, padrão 30).
  - `diasAlertaTroca` (int, de 0 a 90, padrão 7).
  - `bloqueiaSemEstoque` (bool): só `true` liga o bloqueio.
- **Resposta (200):** `{ ok:true, mensagem:"Parâmetros salvos." }`.
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/ppe/params" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "textoEntrega": "Declaro que recebi de {EMPRESA} os materiais abaixo.",
    "textoDevolucao": "",
    "textoTransporte": "",
    "textoDescarte": "",
    "diasAlertaCa": 45,
    "diasAlertaTroca": 10,
    "bloqueiaSemEstoque": true
  }'
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Parâmetros salvos." }
```

### 13.16 `GET /api/ppe/stock`
- **Descrição:** Saldo dos materiais ativos que controlam estoque, mais as últimas 60 transações.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** `almox` (string, opcional): filtra por almoxarifado.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items:[{ id, codigo, descricao, ca, estoque_minimo, tipo, tem_foto, quantidade, por_almox }], transacoes:[{ data, tipo, quantidade, almox, almox_destino, usuario, obs, mov_id, descricao }] }`.
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/ppe/stock?almox=1" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    {
      "id": 3, "codigo": "LUV-001", "descricao": "LUVA DE VAQUETA", "ca": "12345",
      "estoque_minimo": 10, "tipo": "EPI", "tem_foto": true,
      "quantidade": 42, "por_almox": "1: 42 · 2: 8"
    }
  ],
  "transacoes": [
    {
      "data": "2026-10-07T13:20:05.000Z", "tipo": "ENTREGA", "quantidade": -2,
      "almox": "1", "almox_destino": null, "usuario": "admin",
      "obs": null, "mov_id": 41, "descricao": "LUVA DE VAQUETA"
    }
  ]
}
```

### 13.17 `POST /api/ppe/stock/entry`
- **Descrição:** Tem dois modos:
  - **entrada** (padrão): soma as quantidades ao estoque (transação `ENTRADA`). Se `valorUnit` for maior que 0, atualiza o valor unitário do material.
  - **ajuste** (`ajuste:true`): a quantidade informada é a contada, e a diferença vira uma transação `AJUSTE`.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):**
  - `almox` (string);
  - `ajuste` (bool);
  - `obs` (string, até 300);
  - `itens` (array de `{ materialId (int), quantidade (int: maior que 0 na entrada, maior ou igual a 0 no ajuste), valorUnit (número) }`).
- **Resposta (200):** `{ ok:true, mensagem }`. A mensagem é "Entrada de N item(ns) no estoque." ou "Inventário ajustado.".
- **Erros de negócio:**
  - 400 "Escolha o almoxarifado.";
  - 400 "Informe pelo menos um item com quantidade." (entrada);
  - 400 "Informe a quantidade contada de pelo menos um item." (ajuste);
  - 400 "Material não encontrado."

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/ppe/stock/entry" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "almox": "1",
    "obs": "NF 1234 - FABRICANTE EXEMPLO LTDA",
    "itens": [
      { "materialId": 3, "quantidade": 50, "valorUnit": 18.5 },
      { "materialId": 5, "quantidade": 20 }
    ]
  }'
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Entrada de 2 item(ns) no estoque." }
```

Erro (400):

```json
{ "ok": false, "error": "Informe pelo menos um item com quantidade." }
```

### 13.18 `GET /api/ppe/employees`
- **Descrição:** Busca colaboradores ativos (nem excluídos nem desligados) pelo nome (contém) ou pelo crachá (igual). Respeita `req.empresas` e traz no máximo 40.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** `q` (string, até 60): nome ou crachá.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items:[{ pk, nome, cracha, cargo, empresa, tem_face (bool) }] }`.
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/ppe/employees?q=ANA" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "pk": 12, "nome": "ANA EXEMPLO DA SILVA", "cracha": 1001, "cargo": "AUXILIAR DE PRODUÇÃO", "empresa": "EMPRESA EXEMPLO LTDA", "tem_face": true }
  ]
}
```

### 13.19 `GET /api/ppe/employees/:pk`
- **Descrição:** Ficha EPI do colaborador. Traz:
  - o perfil do cargo (materiais previstos);
  - a posse atual (saldo maior que 0 de entregas menos devoluções concluídas);
  - os materiais envolvidos, com a situação do CA;
  - os últimos 40 movimentos;
  - a informação de se tem face cadastrada.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `pk` (int).
- **Query:** nenhum.
- **Corpo (JSON):** nenhum.
- **Resposta (200):**
  - `colaborador:{ pk, nome, cracha, cargo, cargo_id, empresa, empresa_id, temFace }`;
  - `perfil:[{ material_id, quantidade, troca_dias, perfis }]`;
  - `posse:[{ material_id, descricao, ca, tipo, tem_foto, saldo, ultima_entrega, proxima_troca }]`;
  - `materiais:[...os campos de 13.4]`;
  - `historico:[{ id, codigo, tipo, status, criado_em, concluido_em, similaridade, itens }]`.
- **Erros de negócio:** 404 "Colaborador não encontrado." (também quando a empresa dele está fora de `req.empresas`).

**Exemplo**

```bash
curl "http://localhost:3000/api/ppe/employees/12" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "colaborador": {
    "pk": 12, "nome": "ANA EXEMPLO DA SILVA", "cracha": 1001,
    "cargo": "AUXILIAR DE PRODUÇÃO", "cargo_id": 4,
    "empresa": "EMPRESA EXEMPLO LTDA", "empresa_id": 1, "temFace": true
  },
  "perfil": [
    { "material_id": 3, "quantidade": 2, "troca_dias": 90, "perfis": "KIT PRODUÇÃO" }
  ],
  "posse": [
    {
      "material_id": 3, "descricao": "LUVA DE VAQUETA", "ca": "12345", "tipo": "EPI", "tem_foto": true,
      "saldo": 2, "ultima_entrega": "2026-10-07T13:20:05.000Z", "proxima_troca": "2027-01-05"
    }
  ],
  "materiais": [
    {
      "id": 3, "codigo": "LUV-001", "descricao": "LUVA DE VAQUETA", "tipo": "EPI",
      "ca": "12345", "ca_validade": "2028-03-15", "ca_situacao": "VÁLIDO",
      "troca_dias": 90, "estoque": 40, "circulacao": 17,
      "ca_oficial": true, "ca_vencido": false, "ca_dias": 525
    }
  ],
  "historico": [
    {
      "id": 41, "codigo": "ENT-000041", "tipo": "ENTREGA", "status": "CONCLUIDO",
      "criado_em": "2026-10-07T13:15:00.000Z", "concluido_em": "2026-10-07T13:20:05.000Z",
      "similaridade": "78.4", "itens": "2x LUVA DE VAQUETA"
    }
  ]
}
```

(Em `materiais` foram omitidos alguns campos de 13.4 por brevidade.)

Erro (404):

```json
{ "ok": false, "error": "Colaborador não encontrado." }
```

### 13.20 `POST /api/ppe/movements`
- **Descrição:** Cria um movimento `PENDENTE` dos tipos `ENTREGA`, `DEVOLUCAO`, `TRANSPORTE` ou `DESCARTE`, que depois precisa ser concluído com o rosto.
  - O código gerado é `ENT-`, `DEV-`, `TRA-` ou `DES-` seguido do id com 6 dígitos.
  - Item de devolução sem motivo recebe o primeiro motivo ativo do tipo 1 (D01).
  - Item de descarte sem motivo recebe o segundo motivo ativo do tipo 3 (X02).
  - O valor unitário do material é copiado para cada item.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):**
  - `tipo` (string): `ENTREGA`, `DEVOLUCAO`, `TRANSPORTE` ou `DESCARTE`.
  - `pessoa` (int): pk do colaborador. No transporte é o transportador; no descarte, o responsável.
  - `almox` (string): almoxarifado de origem. O padrão é `"1"`.
  - `almoxDestino` (string): obrigatório só no `TRANSPORTE`.
  - `motivoId` (int): motivo geral, opcional.
  - `obs` (string, até 500).
  - `itens` (array de `{ materialId (int), quantidade (int maior que 0), motivoId (int, opcional) }`).
- **Resposta (200):** `{ ok:true, id, mensagem }`. A mensagem é "Requisição criada", "Devolução criada", "Transporte criado" ou "Descarte criado", seguida de ": confirme com o rosto para concluir."
- **Erros de negócio:**
  - 400 "Tipo de movimento inválido.";
  - 400 "Escolha o colaborador." (no transporte: "Escolha o transportador."; no descarte: "Escolha o responsável pelo descarte."). Também ocorre quando a pessoa está fora de `req.empresas`;
  - 400 "Escolha o almoxarifado.";
  - 400 "Escolha o almoxarifado de destino (diferente da origem).";
  - 400 "Almoxarifado de destino inválido.";
  - 400 "Inclua pelo menos um item com quantidade.";
  - 400 "O mesmo material está repetido: some as quantidades numa linha só.";
  - 400 "Material inválido ou inativo na lista."

Exemplo:

```http
POST /api/ppe/movements HTTP/1.1
Authorization: Bearer eyJ...exemplo
Content-Type: application/json

{ "tipo": "ENTREGA", "pessoa": 12, "almox": "1", "motivoId": 2,
  "itens": [ { "materialId": 3, "quantidade": 1 }, { "materialId": 5, "quantidade": 2 } ] }
```

```json
{ "ok": true, "id": 41, "mensagem": "Requisição criada: confirme com o rosto para concluir." }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/ppe/movements" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "tipo": "TRANSPORTE",
    "pessoa": 15,
    "almox": "1",
    "almoxDestino": "2",
    "obs": "Reposição da obra norte",
    "itens": [
      { "materialId": 3, "quantidade": 10 },
      { "materialId": 5, "quantidade": 4 }
    ]
  }'
```

Resposta (200):

```json
{ "ok": true, "id": 42, "mensagem": "Transporte criado: confirme com o rosto para concluir." }
```

Erro (400):

```json
{ "ok": false, "error": "O mesmo material está repetido: some as quantidades numa linha só." }
```

### 13.21 `GET /api/ppe/movements`
- **Descrição:** Lista os movimentos, os mais recentes primeiro, até 500. Filtra por status, tipo, período e nome/crachá/código, e respeita `req.empresas`. O período considera a data de conclusão ou, se não houver, a de criação.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:**
  - `status` (string): `PENDENTE`, `EM_TRANSITO`, `CONCLUIDO` ou `CANCELADO`;
  - `tipo` (string): `ENTREGA`, `DEVOLUCAO`, `TRANSPORTE` ou `DESCARTE`;
  - `de` (YYYY-MM-DD);
  - `ate` (YYYY-MM-DD, inclusive);
  - `q` (string, até 60): nome (contém), crachá (igual) ou código do movimento (ILIKE).
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items:[{ id, codigo, tipo, status, pessoa, nome, cracha, almox, almox_destino, criado_em, criado_por, concluido_em, concluido_por, similaridade, rosto_conferido, itens (texto "Nx descrição, ..."), qtd (int) }] }`.
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/ppe/movements?status=CONCLUIDO&tipo=ENTREGA&de=2026-10-01&ate=2026-10-07&q=ANA" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    {
      "id": 41, "codigo": "ENT-000041", "tipo": "ENTREGA", "status": "CONCLUIDO",
      "pessoa": 12, "nome": "ANA EXEMPLO DA SILVA", "cracha": 1001,
      "almox": "1", "almox_destino": null,
      "criado_em": "2026-10-07T13:15:00.000Z", "criado_por": "admin",
      "concluido_em": "2026-10-07T13:20:05.000Z", "concluido_por": "admin",
      "similaridade": "78.4", "rosto_conferido": true,
      "itens": "2x LUVA DE VAQUETA, 1x ÓCULOS DE PROTEÇÃO", "qtd": 3
    }
  ]
}
```

### 13.22 `GET /api/ppe/movements/:id`
- **Descrição:** Detalhe do movimento com os itens. A foto não vem no JSON; só vem a indicação `tem_foto`.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (int).
- **Query:** nenhum.
- **Corpo (JSON):** nenhum.
- **Resposta (200):**
  - `mov`: todas as colunas de `epi_mov_api` exceto `foto`, mais `nome, cracha, empresa_id, empresa, cnpj, cargo, motivo, almox_nome, destino_nome` e `tem_foto`;
  - `itens:[{ mov_id, material_id, quantidade, ca, ca_validade, valor_unit, motivo_id, proxima_troca, mat_codigo, descricao, mat_tipo, mat_ca, tem_foto, motivo, volta_estoque, troca_dias, ca_oficial, ca_situacao, ca_vencido, ca_dias }]`.
- **Erros de negócio:** 404 "Movimento não encontrado." (também quando a empresa está fora de `req.empresas`).

**Exemplo**

```bash
curl "http://localhost:3000/api/ppe/movements/41" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "mov": {
    "id": 41, "codigo": "ENT-000041", "tipo": "ENTREGA", "status": "CONCLUIDO", "pessoa": 12,
    "almox": "1", "almox_destino": null, "motivo_id": 2, "obs": null,
    "criado_por": "admin", "criado_em": "2026-10-07T13:15:00.000Z",
    "concluido_em": "2026-10-07T13:20:05.000Z", "concluido_por": "admin",
    "similaridade": "78.4", "hash": "3f2a...exemplo", "ip": "127.0.0.1", "geo": "-23.50000, -46.60000",
    "texto_termo": "Declaro que recebi de EMPRESA EXEMPLO LTDA os equipamentos...",
    "chegada_em": null, "chegada_por": null, "cancelado_em": null, "cancelado_por": null, "motivo_cancel": null,
    "foto_item": null, "rosto_conferido": true, "confirmacao": "FACE",
    "nome": "ANA EXEMPLO DA SILVA", "cracha": 1001, "empresa_id": 1, "empresa": "EMPRESA EXEMPLO LTDA",
    "cnpj": "00.000.000/0000-00", "cargo": "AUXILIAR DE PRODUÇÃO", "motivo": "TROCA PERIÓDICA / SUBSTITUIÇÃO",
    "almox_nome": "ALMOXARIFADO CENTRAL", "destino_nome": null, "tem_foto": true
  },
  "itens": [
    {
      "mov_id": 41, "material_id": 3, "quantidade": 2, "ca": "12345", "ca_validade": "2028-03-15",
      "valor_unit": "18.50", "motivo_id": null, "proxima_troca": "2027-01-05T03:00:00.000Z",
      "mat_codigo": "LUV-001", "descricao": "LUVA DE VAQUETA", "mat_tipo": "EPI", "mat_ca": "12345",
      "tem_foto": true, "motivo": null, "volta_estoque": null, "troca_dias": 90,
      "ca_oficial": true, "ca_situacao": "VÁLIDO", "ca_vencido": false, "ca_dias": 525
    }
  ]
}
```

Erro (404):

```json
{ "ok": false, "error": "Movimento não encontrado." }
```

### 13.23 `POST /api/ppe/movements/:id/cancel`
- **Descrição:** Cancela um movimento que ainda está `PENDENTE`.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (int).
- **Query:** nenhum.
- **Corpo (JSON):** `motivo` (string, até 300, opcional).
- **Resposta (200):** `{ ok:true, mensagem:"Movimento cancelado." }`.
- **Erros de negócio:** 409 "Só dá para cancelar um movimento pendente."

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/ppe/movements/42/cancel" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "motivo": "Lançado em duplicidade" }'
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Movimento cancelado." }
```

Erro (409):

```json
{ "ok": false, "error": "Só dá para cancelar um movimento pendente." }
```

### 13.24 `POST /api/ppe/movements/:id/complete`
- **Descrição:** Conclui o movimento.
  - **Chegada de transporte** (`TRANSPORTE` em `EM_TRANSITO`): soma os itens ao almoxarifado de destino (transação `TRANSFERENCIA_ENTRADA`) e passa o movimento a `CONCLUIDO`. Não pede foto.
  - **Demais casos** (`PENDENTE`): pede a foto do momento e o descritor facial, ou a senha do almoxarife do site (`modo:"senha"`). A conferência do rosto **não trava**: se o rosto não conferir, o movimento conclui do mesmo jeito e o termo registra isso. A comparação usa a distância euclidiana com o limite `FACE.LIMITE` (padrão 0,32) e a margem `FACE.MARGEM` (padrão 0,06) contra os outros rostos cadastrados.
  - Efeito no estoque, por tipo:
    - `ENTREGA`: baixa o estoque (transação `ENTREGA`) e calcula a próxima troca pelo perfil do cargo ou pelo material.
    - `DEVOLUCAO`: devolve ao estoque quando o motivo tem `volta_estoque`. Caso contrário, registra uma transação `DESCARTE` com quantidade 0.
    - `DESCARTE`: baixa o estoque.
    - `TRANSPORTE`: baixa a origem (transação `TRANSFERENCIA_SAIDA`) e passa o movimento a `EM_TRANSITO`.
  - Quando `bloqueia_sem_estoque` está ligado, entrega e transporte com saldo insuficiente são recusados.
  - Ao concluir, o movimento guarda o CA e a validade de cada item, o texto do termo, o IP, a geolocalização e o hash SHA-256 (conteúdo + fotos).
- **Quem pode chamar:** site (Bearer). O modo senha só funciona com login do site (não com aparelho).
- **Parâmetros de caminho:** `id` (int).
- **Query:** nenhum.
- **Corpo (JSON):**
  - `foto` (string `data:image/jpeg;base64,...`): obrigatória fora do modo senha, com no mínimo 2000 bytes e no máximo 4 MB.
  - `descritor` (array de 128 números): descritor facial da foto.
  - `fotoItem` (string `data:image/jpeg;base64,...`, opcional, até 4 MB): foto do item.
  - `geo` (objeto `{ lat, lng }`, opcional).
  - `modo` (string): `"senha"` confirma com a senha do usuário do site.
  - `senha` (string): conferida por SHA-256 em `usuarios_api` do schema master.
- **Resposta (200):**
  - Chegada: `{ ok:true, mensagem:"Chegada confirmada em <destino>: estoque atualizado." }`.
  - Demais casos: `{ ok:true, similaridade (número|null), conferido (bool), mensagem }`. A mensagem é uma destas:
    - "Entrega registrada (...). Termo gerado.";
    - "Devolução registrada (...)...";
    - "Descarte registrado (...)...";
    - no transporte: "Retirada registrada (...): materiais em trânsito até <destino>.";
    - o trecho entre parênteses é "rosto conferido: N%", "confirmado com a senha de <usuário>" ou "rosto NÃO conferido — <aviso>".
- **Erros de negócio:**
  - 404 "Movimento não encontrado.";
  - 409 "Este movimento já foi concluído ou cancelado.";
  - 403 "Confirmação por senha só com o login do almoxarifado (usuário do site).";
  - 403 "Senha incorreta.";
  - 400 "Tire a foto da pessoa (câmera) ou confirme com a senha.";
  - 400 "Foto grande demais.";
  - 400 "Foto do item grande demais.";
  - 409 "Sem estoque de <material> no almoxarifado <almox> (faltam N)." (quando `bloqueia_sem_estoque` está ligado);
  - 400 "Material não encontrado."

Exemplo:

```http
POST /api/ppe/movements/41/complete HTTP/1.1
Authorization: Bearer eyJ...exemplo
Content-Type: application/json

{ "foto": "data:image/jpeg;base64,/9j/4AAQ...exemplo", "descritor": [0.01, -0.02, "... 128 números ..."],
  "geo": { "lat": -23.5, "lng": -46.6 } }
```

```json
{ "ok": true, "similaridade": 78.4, "conferido": true,
  "mensagem": "Entrega registrada (rosto conferido: 78.4%). Termo gerado." }
```

**Exemplo**

Confirmação com a senha do almoxarife (login do site):

```bash
curl -X POST "http://localhost:3000/api/ppe/movements/41/complete" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "modo": "senha", "senha": "SuaSenha123" }'
```

Resposta (200):

```json
{
  "ok": true,
  "similaridade": null,
  "conferido": false,
  "mensagem": "Entrega registrada (confirmado com a senha de admin). Termo gerado."
}
```

Chegada de um transporte em trânsito (sem corpo):

```bash
curl -X POST "http://localhost:3000/api/ppe/movements/42/complete" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{}'
```

```json
{ "ok": true, "mensagem": "Chegada confirmada em ALMOXARIFADO OBRA NORTE: estoque atualizado." }
```

Erro (409):

```json
{ "ok": false, "error": "Este movimento já foi concluído ou cancelado." }
```

### 13.25 `GET /api/ppe/movements/:id/term`
- **Descrição:** Gera o termo do movimento em PDF. Os títulos são, conforme o tipo: TERMO DE ENTREGA DE EPI / MATERIAIS, TERMO DE DEVOLUÇÃO..., TERMO DE TRANSPORTE... e TERMO DE DESCARTE.... O documento traz:
  - o texto do termo;
  - a tabela de itens;
  - a foto do cadastro, a foto do momento e, se houver, a foto do item;
  - a situação do rosto, data e hora, quem registrou, a localização e a chegada (no transporte);
  - o código de verificação SHA-256.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (int).
- **Query:** nenhum.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** o PDF, com `Content-Disposition: inline; filename="termo-<codigo>.pdf"`.
- **Content-Type:** `application/pdf`.
- **Erros de negócio:**
  - 404 "Movimento não encontrado.";
  - 409 "O termo sai depois da confirmação com o rosto." (movimento ainda não concluído).

Exemplo:

```http
GET /api/ppe/movements/41/term HTTP/1.1
Authorization: Bearer eyJ...exemplo
```

```http
HTTP/1.1 200 OK
Content-Type: application/pdf
Content-Disposition: inline; filename="termo-ENT-000041.pdf"
```

**Exemplo**

Resposta: arquivo `Content-Type: application/pdf`.

```bash
curl "http://localhost:3000/api/ppe/movements/41/term" \
  -H "Authorization: Bearer $TOKEN" \
  -o termo-ENT-000041.pdf
```

Erro (409):

```json
{ "ok": false, "error": "O termo sai depois da confirmação com o rosto." }
```

### 13.26 `GET /api/ppe/inventory`
- **Descrição:** Lista os materiais ativos que controlam estoque, com o saldo atual no almoxarifado, e o histórico dos últimos 30 inventários dele.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** `almox` (string, padrão `"1"`).
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, almox, itens:[{ id, codigo, descricao, ca, tipo, tem_foto, quantidade }], historico:[{ id, codigo, criado_em, criado_por, obs, itens, divergentes, diferenca }] }`.
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/ppe/inventory?almox=1" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "almox": "1",
  "itens": [
    { "id": 3, "codigo": "LUV-001", "descricao": "LUVA DE VAQUETA", "ca": "12345", "tipo": "EPI", "tem_foto": true, "quantidade": 42 },
    { "id": 5, "codigo": "OCU-002", "descricao": "ÓCULOS DE PROTEÇÃO", "ca": "54321", "tipo": "EPI", "tem_foto": false, "quantidade": 5 }
  ],
  "historico": [
    {
      "id": 7, "codigo": "INV-000007", "criado_em": "2026-10-01T18:00:00.000Z", "criado_por": "admin",
      "obs": "Contagem mensal", "itens": 2, "divergentes": 1, "diferenca": -1
    }
  ]
}
```

### 13.27 `POST /api/ppe/inventory`
- **Descrição:** Registra uma contagem do almoxarifado. Para cada item, grava a quantidade do sistema e a contada e ajusta o estoque pela diferença (transação `INVENTARIO`). O inventário recebe o código `INV-` seguido do id com 6 dígitos e um hash SHA-256.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):**
  - `almox` (string);
  - `obs` (string, até 300);
  - `itens` (array de `{ materialId (int), contado (int maior ou igual a 0) }`).
- **Resposta (200):** `{ ok:true, id, codigo, div (int: itens com diferença), mensagem:"Inventário INV-... concluído: N item(ns) contado(s), ..." }`.
- **Erros de negócio:**
  - 400 "Escolha o almoxarifado.";
  - 400 "Informe a quantidade contada de pelo menos um item.";
  - 400 "Item repetido na contagem.";
  - 400 "Algum item da contagem não controla estoque. Atualize a tela."

Exemplo:

```http
POST /api/ppe/inventory HTTP/1.1
Authorization: Bearer eyJ...exemplo
Content-Type: application/json

{ "almox": "1", "obs": "Contagem mensal",
  "itens": [ { "materialId": 3, "contado": 10 }, { "materialId": 5, "contado": 4 } ] }
```

```json
{ "ok": true, "id": 7, "codigo": "INV-000007", "div": 1,
  "mensagem": "Inventário INV-000007 concluído: 2 item(ns) contado(s), 1 com diferença (estoque ajustado)." }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/ppe/inventory" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "almox": "1",
    "obs": "Contagem mensal",
    "itens": [
      { "materialId": 3, "contado": 42 },
      { "materialId": 5, "contado": 4 }
    ]
  }'
```

Resposta (200):

```json
{
  "ok": true,
  "id": 8,
  "codigo": "INV-000008",
  "div": 1,
  "mensagem": "Inventário INV-000008 concluído: 2 item(ns) contado(s), 1 com diferença (estoque ajustado)."
}
```

Erro (400):

```json
{ "ok": false, "error": "Item repetido na contagem." }
```

### 13.28 `GET /api/ppe/inventory/:id/term`
- **Descrição:** Gera o "TERMO DE INVENTÁRIO DE ESTOQUE" em PDF. Para cada item mostra código, material, CA, quantidade no sistema, quantidade contada e diferença. Traz também os totais, as linhas de assinatura (responsável e conferente) e o hash SHA-256.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (int).
- **Query:** nenhum.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** o PDF, com `Content-Disposition: inline; filename="inventario-<codigo>.pdf"`.
- **Content-Type:** `application/pdf`.
- **Erros de negócio:** 404 "Inventário não encontrado."

Exemplo:

```http
GET /api/ppe/inventory/7/term HTTP/1.1
Authorization: Bearer eyJ...exemplo
```

```http
HTTP/1.1 200 OK
Content-Type: application/pdf
Content-Disposition: inline; filename="inventario-INV-000007.pdf"
```

**Exemplo**

Resposta: arquivo `Content-Type: application/pdf`.

```bash
curl "http://localhost:3000/api/ppe/inventory/8/term" \
  -H "Authorization: Bearer $TOKEN" \
  -o inventario-INV-000008.pdf
```

Erro (404):

```json
{ "ok": false, "error": "Inventário não encontrado." }
```

### 13.29 `GET /api/app/ppe`
- **Descrição:** Tela "Meus EPIs" do app de ponto. O colaborador já confirmou o rosto no app, e o aparelho envia o pk do vínculo escolhido. Devolve:
  - a posse atual e o perfil do cargo;
  - o catálogo resumido dos materiais ativos;
  - as últimas 15 requisições de entrega;
  - a informação de se o colaborador é gestor de materiais.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** `pk` (int): o colaborador.
- **Corpo (JSON):** nenhum.
- **Resposta (200):**
  - `colaborador:{ pk, nome, cargo }`;
  - `gestor` (bool);
  - `posse:[{ material_id, descricao, ca, tipo, tem_foto, saldo, ultima_entrega, proxima_troca }]`;
  - `perfil:[{ material_id, quantidade, troca_dias, perfis }]`;
  - `catalogo:[{ id, codigo, descricao, tipo, ca, ca_validade, ca_vencido, ca_dias, tem_foto, troca_dias }]`;
  - `requisicoes:[{ id, codigo, status, criado_em, concluido_em, itens }]`.
- **Erros de negócio:** 404 "Colaborador não encontrado."

**Exemplo**

```bash
curl "http://localhost:3000/api/app/ppe?pk=12" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "colaborador": { "pk": 12, "nome": "ANA EXEMPLO DA SILVA", "cargo": "AUXILIAR DE PRODUÇÃO" },
  "gestor": false,
  "posse": [
    { "material_id": 3, "descricao": "LUVA DE SEGURANÇA NITRÍLICA", "ca": "12345", "tipo": "EPI", "tem_foto": true,
      "saldo": 2, "ultima_entrega": "2026-08-10T13:22:05.000Z", "proxima_troca": "2026-11-08" }
  ],
  "perfil": [
    { "material_id": 3, "quantidade": 2, "troca_dias": 90, "perfis": "PRODUÇÃO" }
  ],
  "catalogo": [
    { "id": 3, "codigo": "LUV-001", "descricao": "LUVA DE SEGURANÇA NITRÍLICA", "tipo": "EPI", "ca": "12345",
      "ca_validade": "2028-03-15", "ca_vencido": false, "ca_dias": 525, "tem_foto": true, "troca_dias": 90 }
  ],
  "requisicoes": [
    { "id": 57, "codigo": "REQ-000057", "status": "PENDENTE", "criado_em": "2026-10-06T11:40:00.000Z",
      "concluido_em": null, "itens": "2x LUVA DE SEGURANÇA NITRÍLICA" }
  ]
}
```

Erro (404):

```json
{ "ok": false, "error": "Colaborador não encontrado." }
```

### 13.30 `GET /api/app/ppe/photo/:id`
- **Descrição:** Devolve a foto de um material **ativo**, para exibição no app.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer).
- **Parâmetros de caminho:** `id` (int).
- **Query:** nenhum.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** os bytes da imagem, com `Cache-Control: private, max-age=3600`.
- **Content-Type:** o `foto_tipo` gravado. Se não houver, `image/jpeg`.
- **Erros de negócio:** 404 com corpo vazio quando não há foto ou o material está inativo.

**Exemplo**

Resposta: arquivo `Content-Type: image/jpeg` (ou o `foto_tipo` gravado: `image/png`, `image/webp`). Sem foto ou material inativo: 404 com corpo vazio.

```bash
curl "http://localhost:3000/api/app/ppe/photo/3" \
  -H "Authorization: Device $TOKEN_APARELHO" \
  -o material-3.jpg
```

### 13.31 `POST /api/app/ppe/request`
- **Descrição:** Requisição de entrega feita pelo app. Detalhes:
  - Fica `PENDENTE` no almoxarifado `"1"`, com o código `REQ-` seguido do id com 6 dígitos.
  - O motivo é o segundo motivo ativo do tipo 0 (TROCA PERIÓDICA / SUBSTITUIÇÃO).
  - `criado_por` é gravado como `app:<usuário>`.
  - Só é aceita se o próprio `pk` for gestor de materiais (o código chama `gestorDe` com `gestor = pk`).
  - Cada item aceita no máximo 99 unidades.
  - O colaborador pode ter no máximo 5 entregas pendentes.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer). Em ambos os casos o `pk` precisa ser gestor.
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):**
  - `pk` (int);
  - `itens` (array de `{ materialId (int), quantidade (int de 1 a 99) }`);
  - `obs` (string, até 300; o padrão é "Pedido pelo app").
- **Resposta (200):** `{ ok:true, id, mensagem:"Requisição enviada. Retire no almoxarifado: a entrega é confirmada com a sua foto." }`.
- **Erros de negócio:**
  - 404 "Colaborador não encontrado.";
  - 403 "Só gestor de materiais usa o almoxarifado pelo app (marque em Cadastros > Pessoas).";
  - 400 "Escolha pelo menos um item.";
  - 400 "Item repetido na lista.";
  - 400 "Algum item não está mais disponível. Atualize a tela.";
  - 409 "Você já tem 5 requisições aguardando entrega. Aguarde o almoxarifado."

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/app/ppe/request" \
  -H "Authorization: Device $TOKEN_APARELHO" \
  -H "Content-Type: application/json" \
  -d '{
    "pk": 9,
    "itens": [
      { "materialId": 3, "quantidade": 2 },
      { "materialId": 5, "quantidade": 1 }
    ],
    "obs": "Troca por desgaste"
  }'
```

Resposta (200):

```json
{
  "ok": true,
  "id": 58,
  "mensagem": "Requisição enviada. Retire no almoxarifado: a entrega é confirmada com a sua foto."
}
```

Erro (403):

```json
{ "ok": false, "error": "Só gestor de materiais usa o almoxarifado pelo app (marque em Cadastros > Pessoas)." }
```

Erro (409):

```json
{ "ok": false, "error": "Você já tem 5 requisições aguardando entrega. Aguarde o almoxarifado." }
```

### 13.32 `GET /api/ppe/managers/:pk`
- **Descrição:** Diz se o colaborador é gestor de materiais.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `pk` (int).
- **Query:** nenhum.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, gestor (bool) }`.
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/ppe/managers/9" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true, "gestor": true }
```

### 13.33 `POST /api/ppe/managers/:pk`
- **Descrição:** Marca o colaborador como gestor de materiais (`gestor:true`) ou retira a marcação (qualquer outro valor). A marcação grava quem marcou (`por`) e desde quando (`desde`).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `pk` (int).
- **Query:** nenhum.
- **Corpo (JSON):** `gestor` (bool).
- **Resposta (200):** `{ ok:true, gestor (bool), mensagem }`. A mensagem é "Agora é gestor de materiais: faz requisições e entregas pelo app." ou "Não é mais gestor de materiais.".
- **Erros de negócio:** 404 "Colaborador não encontrado."

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/ppe/managers/9" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "gestor": true }'
```

Resposta (200):

```json
{
  "ok": true,
  "gestor": true,
  "mensagem": "Agora é gestor de materiais: faz requisições e entregas pelo app."
}
```

Erro (404):

```json
{ "ok": false, "error": "Colaborador não encontrado." }
```

### 13.34 `GET /api/ppe/managers`
- **Descrição:** Lista os gestores de materiais.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items:[{ pk, nome, cracha, desde, por }] }`.
- **Erros de negócio:** apenas o 500 genérico.

> **Rotas do modo gestor (13.35 a 13.51).** Todas passam por `viaGestor`:
> - exigem `gestor` (pk de um gestor) em `query.gestor` ou `body.gestor`;
> - o usuário registrado vira `gestor <NOME>`;
> - todas respondem igual à rota do site indicada;
> - todas podem retornar 403 "Só gestor de materiais usa o almoxarifado pelo app (marque em Cadastros > Pessoas).";
> - todas casam com a regex de `ROTAS_DISPOSITIVO`, então funcionam com `Device` (e também com `Bearer`).

**Exemplo**

```bash
curl "http://localhost:3000/api/ppe/managers" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "pk": 9, "nome": "JOÃO EXEMPLO SOUZA", "cracha": 1009, "desde": "2026-09-01T12:00:00.000Z", "por": "admin" }
  ]
}
```

### 13.35 `GET /api/app/ppe/manager/pending`
- **Descrição:** Lista as entregas pendentes. Executa `GET /api/ppe/movements` forçando `status=PENDENTE` e `tipo=ENTREGA`.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** nenhum.
- **Query:** `gestor` (int); `de`, `ate`, `q` como em 13.21.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** igual a 13.21.
- **Erros de negócio:** 403 de gestor.

**Exemplo**

```bash
curl "http://localhost:3000/api/app/ppe/manager/pending?gestor=9" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "id": 58, "codigo": "REQ-000058", "tipo": "ENTREGA", "status": "PENDENTE", "pessoa": 12,
      "nome": "ANA EXEMPLO DA SILVA", "cracha": 1012, "almox": "1", "almox_destino": null,
      "criado_em": "2026-10-07T10:15:00.000Z", "criado_por": "app:device:CELULAR PORTARIA",
      "concluido_em": null, "concluido_por": null, "similaridade": null, "rosto_conferido": null,
      "itens": "2x LUVA DE SEGURANÇA NITRÍLICA", "qtd": 2 }
  ]
}
```

Erro (403):

```json
{ "ok": false, "error": "Só gestor de materiais usa o almoxarifado pelo app (marque em Cadastros > Pessoas)." }
```

### 13.36 `GET /api/app/ppe/manager/employees`
- **Descrição:** Busca colaboradores, igual a 13.18.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** nenhum.
- **Query:** `gestor` (int); `q` (string).
- **Corpo (JSON):** nenhum.
- **Resposta (200):** igual a 13.18.
- **Erros de negócio:** 403 de gestor.

**Exemplo**

```bash
curl "http://localhost:3000/api/app/ppe/manager/employees?gestor=9&q=ANA" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "pk": 12, "nome": "ANA EXEMPLO DA SILVA", "cracha": 1012, "cargo": "AUXILIAR DE PRODUÇÃO",
      "empresa": "EMPRESA EXEMPLO LTDA", "tem_face": true }
  ]
}
```

### 13.37 `GET /api/app/ppe/manager/employees/:pk`
- **Descrição:** Ficha EPI do colaborador, igual a 13.19.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** `pk` (int).
- **Query:** `gestor` (int).
- **Corpo (JSON):** nenhum.
- **Resposta (200):** igual a 13.19.
- **Erros de negócio:** 403 de gestor; 404 "Colaborador não encontrado."

**Exemplo**

```bash
curl "http://localhost:3000/api/app/ppe/manager/employees/12?gestor=9" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "colaborador": { "pk": 12, "nome": "ANA EXEMPLO DA SILVA", "cracha": 1012, "cargo": "AUXILIAR DE PRODUÇÃO",
    "cargo_id": 4, "empresa": "EMPRESA EXEMPLO LTDA", "empresa_id": 1, "temFace": true },
  "perfil": [ { "material_id": 3, "quantidade": 2, "troca_dias": 90, "perfis": "PRODUÇÃO" } ],
  "posse": [
    { "material_id": 3, "descricao": "LUVA DE SEGURANÇA NITRÍLICA", "ca": "12345", "tipo": "EPI", "tem_foto": true,
      "saldo": 2, "ultima_entrega": "2026-08-10T13:22:05.000Z", "proxima_troca": "2026-11-08" }
  ],
  "materiais": [
    { "id": 3, "codigo": "LUV-001", "descricao": "LUVA DE SEGURANÇA NITRÍLICA", "tipo": "EPI", "ca": "12345",
      "ca_validade": "2028-03-15", "ca_situacao": "VÁLIDO", "ca_fabricante": "FABRICANTE EXEMPLO LTDA",
      "ca_equipamento": "LUVA", "troca_dias": 90, "valor_unit": "12.50", "estoque_minimo": 10, "max_requisicao": 4,
      "controla_estoque": true, "ativo": true, "tem_foto": true, "foto_origem": "consultaca",
      "estoque": 40, "circulacao": 18, "ca_oficial": true, "ca_vencido": false, "ca_dias": 525 }
  ],
  "historico": [
    { "id": 41, "codigo": "ENT-000041", "tipo": "ENTREGA", "status": "CONCLUIDO", "criado_em": "2026-08-10T13:00:00.000Z",
      "concluido_em": "2026-08-10T13:22:05.000Z", "similaridade": "78.4", "itens": "2x LUVA DE SEGURANÇA NITRÍLICA" }
  ]
}
```

Erro (404):

```json
{ "ok": false, "error": "Colaborador não encontrado." }
```

### 13.38 `GET /api/app/ppe/manager/materials`
- **Descrição:** Lista os materiais, igual a 13.4, mas sempre só os ativos (o parâmetro `todos` é removido).
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** nenhum.
- **Query:** `gestor` (int).
- **Corpo (JSON):** nenhum.
- **Resposta (200):** igual a 13.4.
- **Erros de negócio:** 403 de gestor.

**Exemplo**

```bash
curl "http://localhost:3000/api/app/ppe/manager/materials?gestor=9" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "id": 3, "codigo": "LUV-001", "descricao": "LUVA DE SEGURANÇA NITRÍLICA", "tipo": "EPI", "ca": "12345",
      "ca_validade": "2028-03-15", "ca_situacao": "VÁLIDO", "ca_fabricante": "FABRICANTE EXEMPLO LTDA",
      "ca_equipamento": "LUVA", "troca_dias": 90, "valor_unit": "12.50", "estoque_minimo": 10, "max_requisicao": 4,
      "controla_estoque": true, "ativo": true, "tem_foto": true, "foto_origem": "consultaca",
      "estoque": 40, "circulacao": 18, "ca_oficial": true, "ca_vencido": false, "ca_dias": 525 }
  ]
}
```

### 13.39 `POST /api/app/ppe/manager/movements`
- **Descrição:** Cria um movimento pelo app, executando `POST /api/ppe/movements`:
  - com `tipo:"DESCARTE"`, o responsável (`pessoa`) passa a ser o próprio gestor;
  - com qualquer outro valor, o tipo é forçado para `ENTREGA`.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):** `gestor` (int), mais os campos de 13.20 (`tipo`, `pessoa`, `almox`, `motivoId`, `obs`, `itens`). `almoxDestino` não se aplica.
- **Resposta (200):** igual a 13.20.
- **Erros de negócio:** 403 de gestor e os erros de 13.20.

Exemplo:

```http
POST /api/app/ppe/manager/movements HTTP/1.1
Authorization: Device dvc_...exemplo
Content-Type: application/json

{ "gestor": 9, "pessoa": 12, "almox": "1", "itens": [ { "materialId": 3, "quantidade": 1 } ] }
```

```json
{ "ok": true, "id": 42, "mensagem": "Requisição criada: confirme com o rosto para concluir." }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/app/ppe/manager/movements" \
  -H "Authorization: Device $TOKEN_APARELHO" \
  -H "Content-Type: application/json" \
  -d '{
    "gestor": 9,
    "pessoa": 12,
    "almox": "1",
    "obs": "Entrega pelo app",
    "itens": [ { "materialId": 3, "quantidade": 1 } ]
  }'
```

Resposta (200):

```json
{ "ok": true, "id": 42, "mensagem": "Requisição criada: confirme com o rosto para concluir." }
```

Com `"tipo": "DESCARTE"` (o responsável passa a ser o gestor) a mensagem é "Descarte criado: confirme com o rosto para concluir.".

Erro (400):

```json
{ "ok": false, "error": "Inclua pelo menos um item com quantidade." }
```

### 13.40 `GET /api/app/ppe/manager/support`
- **Descrição:** Dados de apoio, igual a 13.13.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** nenhum.
- **Query:** `gestor` (int).
- **Corpo (JSON):** nenhum.
- **Resposta (200):** igual a 13.13.
- **Erros de negócio:** 403 de gestor.

**Exemplo**

```bash
curl "http://localhost:3000/api/app/ppe/manager/support?gestor=9" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "almox": [ { "codigo": "1", "descricao": "ALMOXARIFADO CENTRAL", "ativo": true } ],
  "motivos": [
    { "id": 1, "codigo": "E01", "descricao": "ADMISSÃO", "tipo": 0, "volta_estoque": true, "ativo": true },
    { "id": 12, "codigo": "X01", "descricao": "CA VENCIDO", "tipo": 3, "volta_estoque": false, "ativo": true }
  ],
  "param": {
    "id": true,
    "texto_entrega": "Declaro que recebi de {EMPRESA} os equipamentos e materiais relacionados abaixo...",
    "texto_devolucao": "Declaro que devolvi a {EMPRESA} os equipamentos e materiais relacionados abaixo...",
    "texto_transporte": "Declaro que retirei de {ORIGEM} os materiais relacionados abaixo...",
    "dias_alerta_ca": 30,
    "dias_alerta_troca": 7,
    "bloqueia_sem_estoque": false,
    "texto_descarte": null
  },
  "caepi": { "cas": 95000, "atualizado_em": "2026-10-07T03:10:00.000Z" }
}
```

### 13.41 `GET /api/app/ppe/manager/inventory`
- **Descrição:** Itens para contagem e histórico, igual a 13.26.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** nenhum.
- **Query:** `gestor` (int); `almox` (string, padrão `"1"`).
- **Corpo (JSON):** nenhum.
- **Resposta (200):** igual a 13.26.
- **Erros de negócio:** 403 de gestor.

**Exemplo**

```bash
curl "http://localhost:3000/api/app/ppe/manager/inventory?gestor=9&almox=1" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "almox": "1",
  "itens": [
    { "id": 3, "codigo": "LUV-001", "descricao": "LUVA DE SEGURANÇA NITRÍLICA", "ca": "12345", "tipo": "EPI",
      "tem_foto": true, "quantidade": 40 }
  ],
  "historico": [
    { "id": 7, "codigo": "INV-000007", "criado_em": "2026-09-30T18:00:00.000Z", "criado_por": "gestor JOÃO EXEMPLO SOUZA",
      "obs": "Contagem mensal", "itens": 2, "divergentes": 1, "diferenca": -2 }
  ]
}
```

### 13.42 `GET /api/app/ppe/manager/panel`
- **Descrição:** Painel, igual a 13.52.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** nenhum.
- **Query:** `gestor` (int).
- **Corpo (JSON):** nenhum.
- **Resposta (200):** igual a 13.52.
- **Erros de negócio:** 403 de gestor.

**Exemplo**

```bash
curl "http://localhost:3000/api/app/ppe/manager/panel?gestor=9" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200): mesma forma de 13.52 (abreviada):

```json
{
  "ok": true,
  "param": { "diasAlertaCa": 30, "diasAlertaTroca": 7 },
  "totais": { "materiais": 25, "comCa": 18, "caVencido": 1, "caVencendo": 2, "estoque": 410, "circulacao": 132,
    "estoqueBaixo": 3, "trocaVencida": 4, "trocaProxima": 6, "posseCaVencido": 1, "pendentes": 5, "emTransito": 0 },
  "caVencido": [], "caVencendo": [], "estoqueBaixo": [],
  "posse": [], "posseCaVencido": [],
  "mensal": [ { "mes": "2026-10", "tipo": "ENTREGA", "qtd": 37 } ],
  "caepi": { "cas": 95000, "atualizado_em": "2026-10-07T03:10:00.000Z" }
}
```

### 13.43 `GET /api/app/ppe/manager/movements`
- **Descrição:** Lista e apura movimentos, igual a 13.21, com todos os filtros.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** nenhum.
- **Query:** `gestor` (int); `status`, `tipo`, `de`, `ate`, `q` como em 13.21.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** igual a 13.21.
- **Erros de negócio:** 403 de gestor.

**Exemplo**

```bash
curl "http://localhost:3000/api/app/ppe/manager/movements?gestor=9&status=CONCLUIDO&tipo=ENTREGA&de=2026-10-01&ate=2026-10-07" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "id": 41, "codigo": "ENT-000041", "tipo": "ENTREGA", "status": "CONCLUIDO", "pessoa": 12,
      "nome": "ANA EXEMPLO DA SILVA", "cracha": 1012, "almox": "1", "almox_destino": null,
      "criado_em": "2026-10-02T13:00:00.000Z", "criado_por": "gestor JOÃO EXEMPLO SOUZA",
      "concluido_em": "2026-10-02T13:05:10.000Z", "concluido_por": "gestor JOÃO EXEMPLO SOUZA",
      "similaridade": "78.4", "rosto_conferido": true, "itens": "1x LUVA DE SEGURANÇA NITRÍLICA", "qtd": 1 }
  ]
}
```

### 13.44 `GET /api/app/ppe/manager/movements/:id/term`
- **Descrição:** Termo do movimento em PDF, igual a 13.25.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** `id` (int).
- **Query:** `gestor` (int).
- **Corpo (JSON):** nenhum.
- **Resposta (200):** o PDF.
- **Content-Type:** `application/pdf`.
- **Erros de negócio:** 403 de gestor e os erros de 13.25.

**Exemplo**

Resposta: arquivo `Content-Type: application/pdf` (`Content-Disposition: inline; filename="termo-ENT-000041.pdf"`).

```bash
curl "http://localhost:3000/api/app/ppe/manager/movements/41/term?gestor=9" \
  -H "Authorization: Device $TOKEN_APARELHO" \
  -o termo-ENT-000041.pdf
```

Erro (409):

```json
{ "ok": false, "error": "O termo sai depois da confirmação com o rosto." }
```

### 13.45 `GET /api/app/ppe/manager/inventory/:id/term`
- **Descrição:** Termo de inventário em PDF, igual a 13.28.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** `id` (int).
- **Query:** `gestor` (int).
- **Corpo (JSON):** nenhum.
- **Resposta (200):** o PDF.
- **Content-Type:** `application/pdf`.
- **Erros de negócio:** 403 de gestor; 404 "Inventário não encontrado."

**Exemplo**

Resposta: arquivo `Content-Type: application/pdf` (`Content-Disposition: inline; filename="inventario-INV-000007.pdf"`).

```bash
curl "http://localhost:3000/api/app/ppe/manager/inventory/7/term?gestor=9" \
  -H "Authorization: Device $TOKEN_APARELHO" \
  -o inventario-INV-000007.pdf
```

Erro (404):

```json
{ "ok": false, "error": "Inventário não encontrado." }
```

### 13.46 `GET /api/app/ppe/manager/ca/:ca`
- **Descrição:** Consulta de CA, igual a 13.1. Pelo aparelho, o `ca` precisa ser só dígitos, por causa da regex `ca/\d+`.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** `ca` (string numérica).
- **Query:** `gestor` (int).
- **Corpo (JSON):** nenhum.
- **Resposta (200):** igual a 13.1.
- **Erros de negócio:** 403 de gestor e o 404 de 13.1.

**Exemplo**

```bash
curl "http://localhost:3000/api/app/ppe/manager/ca/12345?gestor=9" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{
  "ok": true,
  "ca": {
    "ca": "12345", "validade": "2028-03-15", "situacao": "VÁLIDO", "fabricante": "FABRICANTE EXEMPLO LTDA",
    "equipamento": "LUVA", "descricao": "LUVA DE SEGURANÇA CONFECCIONADA EM BORRACHA NITRÍLICA...", "marca": "EXEMPLO",
    "referencia": "LN-01", "cor": "VERDE", "aprovado_para": "PROTEÇÃO DAS MÃOS CONTRA AGENTES QUÍMICOS...",
    "norma": "EN 374", "natureza": "Nacional"
  },
  "consultaca": "https://consultaca.com/12345"
}
```

Erro (404):

```json
{ "ok": false, "error": "CA não encontrado na base oficial do Ministério do Trabalho. Confira o número (ou atualize a base de CA)." }
```

### 13.47 `POST /api/app/ppe/manager/materials`
- **Descrição:** Cadastra um material, igual a 13.7.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):** `gestor` (int), mais os campos de 13.7.
- **Resposta (200):** igual a 13.7.
- **Erros de negócio:** 403 de gestor e os erros de 13.7.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/app/ppe/manager/materials" \
  -H "Authorization: Device $TOKEN_APARELHO" \
  -H "Content-Type: application/json" \
  -d '{
    "gestor": 9,
    "codigo": "LUV-001",
    "descricao": "Luva de segurança nitrílica",
    "tipo": "EPI",
    "ca": "12345",
    "trocaDias": 90,
    "valorUnit": 12.5,
    "estoqueMinimo": 10,
    "maxRequisicao": 4,
    "controlaEstoque": true,
    "ativo": true
  }'
```

Resposta (200):

```json
{ "ok": true, "id": 3, "mensagem": "Material cadastrado." }
```

Erro (409):

```json
{ "ok": false, "error": "Já existe um material com o código LUV-001." }
```

### 13.48 `PUT /api/app/ppe/manager/materials/:id`
- **Descrição:** Altera um material, igual a 13.8.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** `id` (int).
- **Query:** nenhum.
- **Corpo (JSON):** `gestor` (int), mais os campos de 13.7.
- **Resposta (200):** igual a 13.8.
- **Erros de negócio:** 403 de gestor e os erros de 13.8.

**Exemplo**

```bash
curl -X PUT "http://localhost:3000/api/app/ppe/manager/materials/3" \
  -H "Authorization: Device $TOKEN_APARELHO" \
  -H "Content-Type: application/json" \
  -d '{
    "gestor": 9,
    "codigo": "LUV-001",
    "descricao": "Luva de segurança nitrílica",
    "tipo": "EPI",
    "ca": "12345",
    "trocaDias": 60,
    "valorUnit": 13.9,
    "estoqueMinimo": 15
  }'
```

Resposta (200):

```json
{ "ok": true, "id": 3, "mensagem": "Material atualizado." }
```

Erro (400):

```json
{ "ok": false, "error": "O CA 12345 não está na base oficial do Ministério do Trabalho. Confira o número ou marque \"CA fora da base oficial\"." }
```

### 13.49 `POST /api/app/ppe/manager/materials/:id/photo`
- **Descrição:** Grava a foto do material, igual a 13.9.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** `id` (int).
- **Query:** nenhum.
- **Corpo (JSON):** `gestor` (int), mais `url`, `dataUrl` e `camera` como em 13.9.
- **Resposta (200):** igual a 13.9.
- **Erros de negócio:** 403 de gestor e os erros de 13.9.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/app/ppe/manager/materials/3/photo" \
  -H "Authorization: Device $TOKEN_APARELHO" \
  -H "Content-Type: application/json" \
  -d '{
    "gestor": 9,
    "dataUrl": "data:image/jpeg;base64,/9j/4AAQ...exemplo",
    "camera": true
  }'
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Foto do material salva.", "origem": "camera" }
```

Erro (400):

```json
{ "ok": false, "error": "Imagem vazia ou grande demais (máx. 4 MB)." }
```

### 13.50 `POST /api/app/ppe/manager/inventory`
- **Descrição:** Registra um inventário, igual a 13.27. O responsável fica gravado como `gestor <NOME>`.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):** `gestor` (int), mais `almox`, `obs` e `itens` como em 13.27.
- **Resposta (200):** igual a 13.27.
- **Erros de negócio:** 403 de gestor e os erros de 13.27.

Exemplo:

```http
POST /api/app/ppe/manager/inventory HTTP/1.1
Authorization: Device dvc_...exemplo
Content-Type: application/json

{ "gestor": 9, "almox": "1", "itens": [ { "materialId": 3, "contado": 8 } ] }
```

```json
{ "ok": true, "id": 8, "codigo": "INV-000008", "div": 0,
  "mensagem": "Inventário INV-000008 concluído: 1 item(ns) contado(s), nenhuma diferença." }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/app/ppe/manager/inventory" \
  -H "Authorization: Device $TOKEN_APARELHO" \
  -H "Content-Type: application/json" \
  -d '{
    "gestor": 9,
    "almox": "1",
    "obs": "Contagem semanal",
    "itens": [
      { "materialId": 3, "contado": 38 },
      { "materialId": 5, "contado": 12 }
    ]
  }'
```

Resposta (200):

```json
{
  "ok": true,
  "id": 8,
  "codigo": "INV-000008",
  "div": 1,
  "mensagem": "Inventário INV-000008 concluído: 2 item(ns) contado(s), 1 com diferença (estoque ajustado)."
}
```

Erro (400):

```json
{ "ok": false, "error": "Item repetido na contagem." }
```

### 13.51 `POST /api/app/ppe/manager/movements/:id/complete`
- **Descrição:** Conclui um movimento pelo app, igual a 13.24, mas **somente pelo rosto**: os campos `modo` e `senha` são removidos do corpo. Também confirma a chegada de transporte. O usuário que conclui fica gravado como `gestor <NOME>`.
- **Quem pode chamar:** dispositivo (Device) e site (Bearer), sempre com gestor.
- **Parâmetros de caminho:** `id` (int).
- **Query:** nenhum.
- **Corpo (JSON):** `gestor` (int), mais `foto`, `descritor`, `fotoItem` e `geo` como em 13.24.
- **Resposta (200):** igual a 13.24.
- **Erros de negócio:** 403 de gestor e os erros de 13.24 (exceto os do modo senha).

Exemplo:

```http
POST /api/app/ppe/manager/movements/42/complete HTTP/1.1
Authorization: Device dvc_...exemplo
Content-Type: application/json

{ "gestor": 9, "foto": "data:image/jpeg;base64,/9j/4AAQ...exemplo", "descritor": [0.01, -0.02, "... 128 números ..."] }
```

```json
{ "ok": true, "similaridade": null, "conferido": false,
  "mensagem": "Entrega registrada (rosto NÃO conferido — colaborador sem face cadastrada). Termo gerado." }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/app/ppe/manager/movements/42/complete" \
  -H "Authorization: Device $TOKEN_APARELHO" \
  -H "Content-Type: application/json" \
  -d '{
    "gestor": 9,
    "foto": "data:image/jpeg;base64,/9j/4AAQ...exemplo",
    "descritor": [0.0123, -0.0456, 0.0789],
    "fotoItem": "data:image/jpeg;base64,/9j/4AAQ...exemplo",
    "geo": { "lat": -23.55052, "lng": -46.63331 }
  }'
```

(`descritor` real tem 128 números.)

Resposta (200):

```json
{
  "ok": true,
  "similaridade": 81.2,
  "conferido": true,
  "mensagem": "Entrega registrada (rosto conferido: 81.2%). Termo gerado."
}
```

Erro (400):

```json
{ "ok": false, "error": "Tire a foto da pessoa (câmera) ou confirme com a senha." }
```

Erro (409):

```json
{ "ok": false, "error": "Este movimento já foi concluído ou cancelado." }
```

### 13.52 `GET /api/ppe/panel`
- **Descrição:** Painel do módulo. Mostra:
  - CAs vencidos e CAs vencendo dentro de `dias_alerta_ca`;
  - materiais com estoque abaixo do mínimo;
  - quem está com o quê (posse), respeitando `req.empresas`;
  - trocas vencidas e trocas próximas (dentro de `dias_alerta_troca`);
  - posse com CA vencido;
  - movimentos pendentes e em trânsito;
  - entregas e devoluções por mês (mês atual e os 5 anteriores);
  - status da base CAEPI.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhum.
- **Corpo (JSON):** nenhum.
- **Resposta (200):**
  - `param:{ diasAlertaCa, diasAlertaTroca }`;
  - `totais:{ materiais, comCa, caVencido, caVencendo, estoque, circulacao, estoqueBaixo, trocaVencida, trocaProxima, posseCaVencido, pendentes, emTransito }`;
  - `caVencido`, `caVencendo`, `estoqueBaixo`: listas de materiais com os campos de 13.4;
  - `posse:[{ pessoa, nome, cracha, cargo, material_id, descricao, ca, saldo, ultima_entrega, proxima_troca }]`;
  - `posseCaVencido`: mesma forma de `posse`;
  - `mensal:[{ mes "YYYY-MM", tipo, qtd }]`;
  - `caepi:{ cas, atualizado_em }|null`.
- **Erros de negócio:** apenas o 500 genérico.

**Exemplo**

```bash
curl "http://localhost:3000/api/ppe/panel" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "param": { "diasAlertaCa": 30, "diasAlertaTroca": 7 },
  "totais": { "materiais": 25, "comCa": 18, "caVencido": 1, "caVencendo": 2, "estoque": 410, "circulacao": 132,
    "estoqueBaixo": 3, "trocaVencida": 4, "trocaProxima": 6, "posseCaVencido": 1, "pendentes": 5, "emTransito": 0 },
  "caVencido": [
    { "id": 8, "codigo": "MSC-002", "descricao": "MÁSCARA PFF2", "tipo": "EPI", "ca": "12345",
      "ca_validade": "2026-09-30", "ca_situacao": "VENCIDO", "ca_fabricante": "FABRICANTE EXEMPLO LTDA",
      "ca_equipamento": "RESPIRADOR", "troca_dias": 7, "valor_unit": "4.90", "estoque_minimo": 50, "max_requisicao": 10,
      "controla_estoque": true, "ativo": true, "tem_foto": false, "foto_origem": null,
      "estoque": 30, "circulacao": 12, "ca_oficial": true, "ca_vencido": true, "ca_dias": -7 }
  ],
  "caVencendo": [],
  "estoqueBaixo": [],
  "posse": [
    { "pessoa": 12, "nome": "ANA EXEMPLO DA SILVA", "cracha": 1012, "cargo": "AUXILIAR DE PRODUÇÃO",
      "material_id": 8, "descricao": "MÁSCARA PFF2", "ca": "12345", "saldo": 2,
      "ultima_entrega": "2026-09-25T12:00:00.000Z", "proxima_troca": "2026-10-02" }
  ],
  "posseCaVencido": [],
  "mensal": [
    { "mes": "2026-09", "tipo": "DEVOLUCAO", "qtd": 4 },
    { "mes": "2026-09", "tipo": "ENTREGA", "qtd": 51 }
  ],
  "caepi": { "cas": 95000, "atualizado_em": "2026-10-07T03:10:00.000Z" }
}
```

### 13.54 `POST /api/ppe/movements/terms` — baixar termos em lote
- **Descrição:** gera os termos (PDF) de vários movimentos concluídos de uma vez: `formato: "zip"` (padrão) devolve um ZIP com um PDF por termo (`<código>-<nome>.pdf`); `formato: "pdf"` devolve um PDF único com todos na ordem. Movimentos sem termo (pendentes/cancelados) ou de empresas fora do escopo do usuário são ignorados.
- **Quem pode chamar:** site (Bearer).
- **Corpo:** `ids` (array de int, até 300), `formato` (`"zip"` | `"pdf"`).
- **Resposta:** `application/zip` ou `application/pdf` (download, `termos-epi-AAAA-MM-DD`).
- **Erros:** 400 `Marque pelo menos um movimento concluído.` · 400 `No máximo 300 termos por vez: filtre um período menor.` · 400 `Nenhum dos marcados tem termo (só movimentos concluídos geram termo).`
- **Filtros da lista (`GET /api/ppe/movements`):** `q` (nome, crachá ou código), `de` e `ate` (AAAA-MM-DD, pela data de conclusão ou criação), `tipo`, `status`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/ppe/movements/terms" -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"ids":[21,27,29],"formato":"zip"}' -o termos-epi.zip
```
### 13.53 Tabelas do banco usadas

Tabelas de cada base, criadas pelo módulo:
- `epi_almox_api`
- `epi_material_api`
- `epi_perfil_api`
- `epi_perfil_material_api`
- `epi_perfil_cargo_api`
- `epi_estoque_api`
- `epi_motivo_api`
- `epi_mov_api`
- `epi_mov_item_api`
- `epi_transacao_api`
- `epi_param_api`
- `epi_gestor_api`
- `epi_inventario_api`
- `epi_inventario_item_api`

Tabelas de cada base, já existentes no cadastro:
- `hs_tb_01170` (pessoas)
- `hs_tb_01160` (cargos)
- `hs_tb_01050` (empresas)
- `hs_tb_01175` (documentos/CPF)
- `faces`

Schema master:
- `epi_caepi_api`
- `usuarios_api`

Temporária:
- `epi_caepi_tmp` (tabela temporária da atualização CAEPI, apagada no COMMIT)

### 13.54 Jobs automáticos

- **Atualização automática da base CAEPI** (`autoCaepi`):
  - Roda **60 segundos depois que o módulo é carregado** (`setTimeout(autoCaepi, 60e3)`) e depois **a cada 6 horas** (`setInterval(autoCaepi, 6 * 3600e3)`).
  - A cada execução consulta o status da base. Só baixa e regrava se a base estiver vazia ou se a última atualização tiver mais de **20 horas**.
  - O download usa `curl` (limite de 300 s) e busca o ZIP oficial do CAEPI do Ministério do Trabalho por FTP público. O `.txt` é lido linha a linha, os dados vão para uma tabela temporária em lotes de 3000, e então `epi_caepi_api` é truncada e regravada numa única transação.
  - Se vierem menos de 1000 CAs, a base anterior é mantida.
  - Os erros vão só para o log (`[epi] base CAEPI: ...`).
  - Nunca roda mais de uma atualização ao mesmo tempo: a variável `caepiJob` é reaproveitada. Por isso, a atualização manual (`POST /api/ppe/ca-registry/update`) responde que já está atualizando quando há uma em curso.

---

### 13.53 `GET /api/app/ppe/manager/offline` — pacote para o app trabalhar sem internet
- **Descrição:** devolve tudo o que o almoxarifado do gestor precisa para funcionar **offline**: materiais (com estoque e CA), pessoas ativas (com cargo), itens de cada cargo (perfis), quem está com o quê (posse e próxima troca), requisições pendentes, estoque por almoxarifado, almoxarifados e motivos.
- **Quem pode chamar:** aparelho (`Authorization: Device`), com `?gestor=<pk>` de um gestor de materiais.
- **Operações feitas sem internet:** as rotas `POST /api/app/ppe/manager/movements`, `POST /api/app/ppe/manager/movements/:id/complete` e `POST /api/app/ppe/manager/inventory` aceitam também:
  - `offlineId` (texto do aparelho): reenviar a mesma operação **não duplica** — a resposta traz `"repetido": true`;
  - `quando` (ISO 8601): a hora real em que aconteceu no aparelho (aceita até 30 dias para trás, nunca no futuro). O termo mostra "Registrado sem internet" e quando foi enviado.

**Exemplo**

```bash
curl -H "Authorization: Device $TOKEN_APARELHO" "http://localhost:3000/api/app/ppe/manager/offline?gestor=4"
```

```json
{ "ok": true, "geradoEm": "2026-10-07T17:20:00.000Z",
  "materiais": [{ "id": 1, "codigo": "0001", "descricao": "BOTINA DE SEGURANÇA", "ca": "53646", "ca_vencido": false, "estoque": 21, "controla_estoque": true }],
  "pessoas": [{ "pk": 1, "nome": "ANA EXEMPLO DA SILVA", "cracha": "1001", "cargo": "BALCONISTA", "cargo_id": 2, "tem_face": false }],
  "perfis": [{ "cargo_id": 2, "material_id": 1, "quantidade": 1, "troca_dias": 180 }],
  "posse": [{ "pessoa": 1, "material_id": 1, "saldo": 1, "proxima_troca": "2027-03-11" }],
  "pendentes": [{ "id": 10, "codigo": "ENT-000010", "pessoa": 10, "nome": "JOÃO EXEMPLO PEREIRA", "itens": "2x RESPIRADOR PFF2" }],
  "estoque": [{ "almox": "1", "material_id": 1, "quantidade": 21 }],
  "apoio": { "almox": [{ "codigo": "1", "descricao": "ALMOXARIFADO CENTRAL", "ativo": true }], "motivos": [] } }
```

Reenvio de uma entrega feita sem internet:

```bash
curl -X POST "http://localhost:3000/api/app/ppe/manager/movements" -H "Authorization: Device $TOKEN_APARELHO" -H "Content-Type: application/json" \
  -d '{"gestor":4,"tipo":"ENTREGA","pessoa":1,"almox":"1","itens":[{"materialId":1,"quantidade":1}],"offlineId":"off-1a2b3c4d-mg9x1","quando":"2026-10-07T14:05:00.000Z"}'
```

```json
{ "ok": true, "id": 14, "repetido": true, "mensagem": "Movimento já recebido." }
```
### 13.55 `GET /api/ppe/report/:tipo` — relatórios para baixar (Excel ou PDF com fotos)
- **Descrição:** gera o relatório de uma tela do EPI. `tipo`: `painel` (indicadores, validade dos CAs, trocas, quem está com o quê, abaixo do mínimo), `estoque` (saldo por material e últimas movimentações) ou `movimentos` (lista de movimentos). Usa os mesmos dados e o mesmo escopo de empresas das telas.
- **Quem pode chamar:** site (Bearer).
- **Query:** `formato` (`xlsx` padrão | `pdf`); em `estoque`: `almox`; em `movimentos`: `q`, `de`, `ate` (AAAA-MM-DD), `tipo`, `status`.
- **Resposta:** `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet` (uma aba por seção) ou `application/pdf` (paisagem, com a foto de cada item na linha), como download `epi-<tipo>-AAAA-MM-DD`.

**Exemplo**

```bash
curl -H "Authorization: Bearer $TOKEN" "http://localhost:3000/api/ppe/report/movimentos?formato=pdf&tipo=ENTREGA&de=2026-09-01&ate=2026-09-30" -o movimentos.pdf
```
### 13.56 Maya (assistente) — `GET /api/ai/status` e `POST /api/ai/chat`
- **Descrição:** chat da assistente Maya (roda neste servidor, sem serviço externo). `POST /api/ai/chat` recebe `{ mensagens: [{ role: "user"|"assistant", content }], tela }` e devolve `{ ok, resposta, acoes }`. Desde 29/10/2026 a Maya fica **restrita ao manual, aos mapas de telas e aos tutoriais** (ferramentas `buscar_manual` e `abrir_tela`): não consulta nem altera dados. Com `IA_DADOS=1` ela volta a consultar a própria API **com o token de quem chamou** (mesmas permissões e empresas), removendo CPF, PIS, senhas, tokens, fotos e rostos.
- **`acoes`:** `{ tipo: "navegar", tela }` (o site abre a tela) ou `{ tipo: "confirmar", descricao, metodo, rota, corpo }` — **nada é gravado pelo servidor**: o site mostra o cartão e só chama `metodo rota` com o `corpo` se o usuário clicar em Confirmar. Limpeza, usuários, aparelhos, bases, fechamento e exclusões não podem ser propostos.
- **Quem pode chamar:** site (Bearer). O token do aparelho não tem acesso.
- **Configuração (.env, opcional):** `OLLAMA_URL`, `IA_MODELO`, `IA_GPU=1`.

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/ai/chat" -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"tela":"epi-movs","mensagens":[{"role":"user","content":"Cancele a requisição pendente da Carla Exemplo"}]}'
```

```json
{ "ok": true, "resposta": "Preparei isso para você: confira os dados no cartão abaixo e clique em Confirmar para gravar.",
  "acoes": [{ "tipo": "confirmar", "descricao": "Cancelar ENT-000025 (entrega de CARLA EXEMPLO LIMA). Nada é apagado.", "metodo": "POST", "rota": "/api/ppe/movements/25/cancel", "corpo": { "motivo": "Cancelado pela Maya, a pedido do usuário" } }] }
```
## 14. Arquivos fiscais (routes/fiscal.js)

Geração dos arquivos fiscais da Portaria MTP 671/2021 e configuração do REP-P, sempre na base (tenant) do usuário logado. Rotas para usuário do site (`Authorization: Bearer <token>`); não estão liberadas para aparelhos. O middleware de escopo recusa (`403`) `empresa` fora das empresas liberadas ao usuário.

- **AEJ:** gerado pela rotina original do banco (`prc_aej_arquivo`, executada numa transação que é sempre desfeita). Com filtro de colaboradores, mantém só os registros 03/05/06/07 dos vínculos escolhidos e recalcula o trailer `99`.
- **AFD do REP-P** (app + navegador, leiaute 004): sai da ARP do estabelecimento (módulo `routes/afd-repp.js`) exatamente como foi gravado no momento da batida (registros tipo 2, 5 e 7, NSR único por CNPJ/CPF, hash SHA-256 encadeado). Contém o banco inteiro do estabelecimento (NSR 1 até o último). Série interna `RP` + CNPJ/CPF.
- **AFD de REP físico (REP-C, série de 17 dígitos) e séries antigas `WEB`/`APK`:** reconstruído a partir das marcações importadas no período (tipo 3 com CRC-16 para REP-C; tipo 7 com hash encadeado para as séries antigas).
- A assinatura digital fica num arquivo `.p7s` separado (a última linha do AFD é o texto `ASSINATURA_DIGITAL_EM_ARQUIVO_P7S`). Os arquivos devem ser conferidos no Validador do MTE antes da entrega.

**Os arquivos não são enviados como download:** as rotas respondem JSON com o nome sugerido (`nome`) e o texto (`conteudo`, linhas separadas por CRLF); o site monta o arquivo `.txt`.

Erros: `ErroValidacao` → `400` com a mensagem; demais → `500` com 'Erro ao gerar o arquivo: ' + mensagem.

### 14.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| GET | `/api/fiscal/reps` | Lista os REPs/séries com marcações (REP-P por estabelecimento, REP-C e séries antigas) e a configuração do REP-P |
| GET | `/api/fiscal/config` | Lê a configuração do REP-P da base (INPI, CPF do responsável, local) |
| POST | `/api/fiscal/config` | Grava a configuração do REP-P da base |
| POST | `/api/fiscal/aej` | Gera o AEJ de uma empresa no período |
| POST | `/api/fiscal/afd` | Gera o AFD de um REP (REP-P do estabelecimento, REP-C ou série antiga) |

### 14.1 `GET /api/fiscal/reps`
- **Descrição:** lista as opções de REP para gerar o AFD. Efeitos colaterais: garante a existência das tabelas da ARP (`afd_repp_api`, `afd_config_api`, gatilho de imutabilidade) e migra **uma vez** as batidas antigas `WEB`/`APK` para a ARP de cada estabelecimento que ainda não tem batidas novas.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma (a base vem da sessão).
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items, config }`
  - `items[]` do tipo REP-P (uma por empresa com CNPJ de 14 ou CPF de 11 dígitos): `serie` (`RP` + documento), `tipo:'repp'`, `empresa` (id), `nome`, `marcacoes` (registros tipo 7), `registros` (total na ARP), `nsr` (último NSR), `primeira`, `ultima` (datas `AAAA-MM-DD` ou '').
  - `items[]` das demais séries de `hs_tb_01311` (exceto `RP...`, `WEB` e `APK`): `serie`, `fabricante`, `modelo`, `marcacoes`, `primeira`, `ultima`, `tipo` (`'repc'` se a série tem 17 dígitos, senão `'antigo'`).
  - `config`: `{ inpi, cpf, local }` (pode vir vazio `{}`).
- **Erros de negócio:** `500` 'Erro ao gerar o arquivo: ...'.

**Exemplo**

```bash
curl "http://localhost:3000/api/fiscal/reps" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "serie": "RP00000000000000", "tipo": "repp", "empresa": 1, "nome": "EMPRESA EXEMPLO LTDA", "marcacoes": 110, "registros": 120, "nsr": 120, "primeira": "2026-09-01", "ultima": "2026-10-06" },
    { "serie": "00000000000000001", "fabricante": "FABRICANTE EXEMPLO", "modelo": "MODELO X", "marcacoes": 845, "primeira": "2026-01-02", "ultima": "2026-08-31", "tipo": "repc" }
  ],
  "config": { "inpi": "00000000000000000", "cpf": "00000000000", "local": "CIDADE EXEMPLO" }
}
```

### 14.2 `GET /api/fiscal/config`
- **Descrição:** configuração do REP-P da base (registro único).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, inpi, cpf, local }` — número de registro do programa no INPI, CPF do responsável e local; campos ausentes se ainda não configurado.
- **Erros de negócio:** `500` 'Erro ao gerar o arquivo: ...'.

**Exemplo**

```bash
curl "http://localhost:3000/api/fiscal/config" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true, "inpi": "00000000000000000", "cpf": "00000000000", "local": "CIDADE EXEMPLO" }
```

### 14.3 `POST /api/fiscal/config`
- **Descrição:** grava (insere ou atualiza) a configuração do REP-P da base, registrando data e login de quem alterou.
- **Quem pode chamar:** site (Bearer) — apenas usuário **sem restrição de empresa** (`req.empresas` nulo).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `inpi` (string) — nº de registro no INPI; só dígitos são mantidos, até 17.
  - `cpf` (string) — CPF do responsável; só dígitos; vazio ou 11 dígitos.
  - `local` (string) — local da prestação de serviço (até 100 caracteres).
- **Resposta (200):** `{ ok:true, inpi, cpf, local }` (configuração gravada).
- **Erros de negócio:**
  - `400` 'Somente administrador (sem restrição de empresa) altera a configuração do REP-P.'
  - `400` 'CPF do responsável deve ter 11 dígitos.'
  - `500` 'Erro ao gerar o arquivo: ...'

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/fiscal/config" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "inpi": "00000000000000000", "cpf": "000.000.000-00", "local": "CIDADE EXEMPLO" }'
```

Resposta (200):

```json
{ "ok": true, "inpi": "00000000000000000", "cpf": "00000000000", "local": "CIDADE EXEMPLO" }
```

Erro (400):

```json
{ "ok": false, "error": "CPF do responsável deve ter 11 dígitos." }
```

### 14.4 `POST /api/fiscal/aej`
- **Descrição:** gera o AEJ (Arquivo Eletrônico de Jornada) de uma empresa no período, pela rotina `prc_aej_arquivo`. Opcionalmente filtra colaboradores.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `empresa` (int, obrigatório) — id da empresa.
  - `ini`, `fim` (string `AAAA-MM-DD`, obrigatórios) — período.
  - `pessoas` (int[], opcional) — ids dos vínculos a manter; vazio = todos.
- **Resposta (200):** `{ ok:true, nome, conteudo, avisos, registros }`
  - `nome`: `AEJ_<CNPJ ou CPF>_<AAAAMMDD inicial>_<AAAAMMDD final>.txt`;
  - `conteudo`: texto do arquivo (linhas separadas por CRLF);
  - `avisos[]`: ex. '<n> vínculo(s) estão sem CPF no cadastro (registro 03). O validador do MTE exige CPF: complete o cadastro dessas pessoas.' e 'Nenhuma marcação no período para os filtros escolhidos.';
  - `registros`: quantidade de linhas.
- **Erros de negócio:**
  - `400` 'Informe a data inicial e a final.'
  - `400` 'A data inicial não pode ser maior que a final.'
  - `400` 'Escolha a empresa.'
  - `400` 'Erro na geração do AEJ: <mensagem da rotina>'
  - `403` empresa fora do escopo do usuário (middleware).
  - `500` 'Erro ao gerar o arquivo: ...'

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/fiscal/aej" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "empresa": 1, "ini": "2026-09-01", "fim": "2026-09-30", "pessoas": [101, 102] }'
```

Resposta (200):

```json
{
  "ok": true,
  "nome": "AEJ_00000000000000_20260901_20260930.txt",
  "conteudo": "01|...\r\n02|...\r\n03|101|00000000000|...\r\n...\r\n99|1|1|2|0|40|0|0|1|",
  "avisos": [],
  "registros": 48
}
```

Erro (400):

```json
{ "ok": false, "error": "A data inicial não pode ser maior que a final." }
```

### 14.5 `POST /api/fiscal/afd`
- **Descrição:** gera o AFD (Arquivo Fonte de Dados) de um REP.
  - **Série `RP<documento>` (REP-P do estabelecimento):** devolve todo o conteúdo da ARP do estabelecimento (sem filtro de período), com cabeçalho e trailer. Se a ARP ainda estiver vazia, migra antes as batidas antigas. A série deve ser a da empresa informada.
  - **Outras séries (REP-C ou antigas `WEB`/`APK`):** reconstrói o AFD com as marcações da série no período que pertencem a colaboradores da empresa (identificados por CPF, PIS ou vínculo da marcação importada).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `serie` (string, obrigatório) — série do REP (de `GET /api/fiscal/reps`).
  - `empresa` (int, obrigatório) — id da empresa.
  - `ini`, `fim` (string `AAAA-MM-DD`) — obrigatórios, exceto para série `RP...`.
  - `inpi` (string, opcional) — usado só no cabeçalho do arquivo reconstruído das séries antigas.
- **Resposta (200) — REP-P:** `{ ok:true, nome, conteudo, avisos, registros, marcacoes, nsrIni, nsrFim }`
  - `nome`: `AFD<INPI ou 0><CNPJ/CPF>REP_P.txt`;
  - `avisos[]` possíveis: 'Lacuna de NSR entre X e Y.', 'Número de registro do REP-P no INPI não configurado: ...', 'CPF do responsável não configurado: ...', 'Nenhum registro do REP-P deste estabelecimento.', 'A sequência não começa no NSR 1.';
  - `registros` (total de linhas da ARP), `marcacoes` (tipo 7), `nsrIni`/`nsrFim` (faixa de NSR).
- **Resposta (200) — REP-C / série antiga:** `{ ok:true, nome, conteudo, avisos, registros, ignoradas }`
  - `nome`: `AFD<série>_<AAAAMMDD>_<AAAAMMDD>.txt` para REP-C ou `AFDREPP_<AAAAMMDD>_<AAAAMMDD>.txt` para série antiga;
  - `ignoradas`: marcações de colaboradores de outra empresa;
  - `avisos[]` possíveis: batidas sem CPF/PIS/vínculo que não entram no AFD; marcações fora por colaborador sem CPF; 'Nenhuma marcação desse REP para colaboradores desta empresa no período.'; aviso de INPI ausente (série antiga sem `inpi`); e o aviso fixo de arquivo reconstruído (REP-C: o oficial é o do relógio; série antiga: usar o REP-P do estabelecimento).
- **Erros de negócio:**
  - `400` 'Informe a data inicial e a final.' / 'A data inicial não pode ser maior que a final.' (exceto REP-P)
  - `400` 'Escolha o REP (relógio) ou o ponto web.'
  - `400` 'Escolha a empresa.'
  - `400` 'A empresa está sem CNPJ/CPF no cadastro.'
  - `400` 'Este REP-P é de outro estabelecimento: escolha a empresa dona do CNPJ/CPF.'
  - `403` empresa fora do escopo do usuário (middleware).
  - `500` 'Erro ao gerar o arquivo: ...'

Exemplo:

```json
POST /api/fiscal/afd   (Authorization: Bearer eyJ...exemplo)
{ "serie": "RP00000000000000", "empresa": 1 }

200 { "ok": true, "nome": "AFD000000000000000REP_P.txt", "conteudo": "000000000100000000000000...\r\n...",
      "avisos": ["Número de registro do REP-P no INPI não configurado: ..."], "registros": 120, "marcacoes": 110, "nsrIni": 1, "nsrFim": 120 }
```

**Exemplo** (REP-P do estabelecimento — sem período)

```bash
curl -X POST "http://localhost:3000/api/fiscal/afd" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "serie": "RP00000000000000", "empresa": 1 }'
```

Resposta (200):

```json
{
  "ok": true,
  "nome": "AFD000000000000000REP_P.txt",
  "conteudo": "000000000100000000000000...\r\n...\r\nASSINATURA_DIGITAL_EM_ARQUIVO_P7S\r\n",
  "avisos": ["Número de registro do REP-P no INPI não configurado: o cabeçalho e o nome do arquivo saíram com zeros. Configure na tela do AFD."],
  "registros": 120,
  "marcacoes": 110,
  "nsrIni": 1,
  "nsrFim": 120
}
```

REP-C (série de 17 dígitos), com período:

```bash
curl -X POST "http://localhost:3000/api/fiscal/afd" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "serie": "00000000000000001", "empresa": 1, "ini": "2026-08-01", "fim": "2026-08-31" }'
```

Resposta (200):

```json
{
  "ok": true,
  "nome": "AFD00000000000000001_20260801_20260831.txt",
  "conteudo": "000000000110000000000000...\r\n...\r\n",
  "avisos": ["Relógio físico (REP-C): o AFD oficial é o gravado no próprio relógio. Este arquivo é reconstruído a partir das marcações importadas."],
  "registros": 310,
  "ignoradas": 4
}
```

Erro (400):

```json
{ "ok": false, "error": "Este REP-P é de outro estabelecimento: escolha a empresa dona do CNPJ/CPF." }
```

### 14.6 Tabelas do banco usadas
`hs_tb_01050`, `hs_tb_01170`, `hs_tb_01175`, `hs_tb_01310`, `hs_tb_01311`, `afd_repp_api`, `afd_config_api` (as duas últimas criadas automaticamente se não existirem). Rotina do banco: `prc_aej_arquivo`.

### 14.7 Jobs automáticos
Nenhum. (A migração das batidas antigas para a ARP acontece sob demanda, ao chamar `GET /api/fiscal/reps` ou ao gerar o AFD de um REP-P vazio.)

---

## 15. Dashboard (routes/dashboard.js)

Painéis gerenciais **somente leitura**, montados a partir dos eventos já calculados do ponto. A rota devolve os dados brutos agregados (por colaborador e evento, e série diária) e a classificação de cada evento; o navegador monta os gráficos. Valores em R$ são **estimativa**: salário ÷ base de horas do mês (padrão 220 h) × horas × fator do evento (fator 0 vale 1). O salário não é enviado ao navegador, apenas o valor estimado.

Classificação dos eventos (campo `classe`), pela natureza do evento e, na falta dela, pelo nome:
- natureza `DE` → `extra`; `NN` → `noturno`; `DN` → `normal`; `DC` → `credito`; `FA` ou `DP` → `negativo`;
- sem natureza: nome com "HORA EXTRA" → `extra`; "NOTURN" → `noturno`; falta/atraso/saída/débito → `negativo`; flag de atestado ou nome de afastamento/maternidade/atestado/doença/acidente/licença → `afastamento`; "FÉRIAS" → `ferias`; "CRÉDITO" → `credito`; demais → `outro`.

Campo `ausencia` (agrupamento de débitos pelo nome): `Faltas`, `Atrasos na refeição`, `Atrasos`, `Saídas antecipadas` ou `Outros débitos`.

### 15.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| GET | `/api/dashboard/data` | Dados agregados de eventos calculados no período para os painéis |

### 15.1 `GET /api/dashboard/data`
- **Descrição:** retorna, para o período informado, a lista de eventos classificados, os totais por colaborador × evento (minutos, dias e valor estimado) e a série diária. Usuário restrito só recebe dados de colaboradores das empresas liberadas (`req.empresas`).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum
- **Query:**
  - `ini` (data `AAAA-MM-DD`, obrigatório) — data inicial.
  - `fim` (data `AAAA-MM-DD`, obrigatório) — data final (inclusiva).
- **Corpo (JSON):** nenhum
- **Resposta (200):** `{ ok:true, ini, fim, eventos, totais, dias }`
  - `eventos[]` — `{ id, descricao, natureza, fator, atestado, classe, ausencia }` (todos os eventos cadastrados).
  - `totais[]` — `{ p, e, m, d, v }`: `p` = id do colaborador, `e` = id do evento, `m` = total em minutos, `d` = quantidade de dias distintos, `v` = valor estimado em R$ (2 casas).
  - `dias[]` — série diária compacta, cada item `[dia ('AAAA-MM-DD'), idColaborador, idEvento, minutos]`.
- **Erros de negócio:**
  - 400 `Informe a data inicial e a final.`
  - 400 `A data inicial não pode ser maior que a final.`
  - 400 `Escolha um período de até 13 meses.` (mais de 400 dias)
  - 500 `Erro ao montar o painel: <mensagem técnica>`

Exemplo de resposta (resumida):
```json
{ "ok": true, "ini": "2026-01-01", "fim": "2026-01-31",
  "eventos": [{ "id": 10, "descricao": "HORA EXTRA 50%", "natureza": "DE", "fator": 1.5, "atestado": false, "classe": "extra", "ausencia": "Outros débitos" }],
  "totais": [{ "p": 1, "e": 10, "m": 120, "d": 2, "v": 30.5 }],
  "dias": [["2026-01-05", 1, 10, 60]] }
```

**Exemplo**

```bash
curl "http://localhost:3000/api/dashboard/data?ini=2026-09-01&fim=2026-09-30" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "ini": "2026-09-01",
  "fim": "2026-09-30",
  "eventos": [
    { "id": 10, "descricao": "HORA EXTRA 50%", "natureza": "DE", "fator": 1.5, "atestado": false, "classe": "extra", "ausencia": "Outros débitos" },
    { "id": 20, "descricao": "FALTA", "natureza": "FA", "fator": 0, "atestado": false, "classe": "negativo", "ausencia": "Faltas" }
  ],
  "totais": [{ "p": 101, "e": 10, "m": 120, "d": 2, "v": 30.5 }],
  "dias": [["2026-09-05", 101, 10, 60]]
}
```

Erro (400):

```json
{ "ok": false, "error": "Escolha um período de até 13 meses." }
```

### 15.2 Tabelas do banco usadas
- `hs_tb_01100`
- `hs_tb_01170`
- `hs_tb_01320`
- `hs_tb_01340`

### 15.3 Jobs automáticos
Nenhum.

---

## 16. Tratamento coletivo (routes/coletivo.js)

Lista, de uma só vez, as inconsistências de ponto de vários colaboradores num período, para tratamento em massa. Este arquivo só **consulta**: as ações (sugestão de inclusão, abono, troca de atividade, lançamento) são feitas pelo navegador chamando, colaborador a colaborador, os mesmos endpoints do tratamento individual (`/api/timesheet/...`).

Tipos de inconsistência:
- `fm` — **F.M.** (falta de marcação): dia com marcação do tipo `F` ou com número ímpar de batidas válidas.
- `falta`, `atraso`, `saida` — eventos calculados no dia cujo nome indica, respectivamente, falta, atraso ou saída antecipada.

### 16.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| POST | `/api/timesheet/collective/pending` | Lista inconsistências (F.M., faltas, atrasos, saídas antecipadas) de vários colaboradores no período |

### 16.1 `POST /api/timesheet/collective/pending`
- **Descrição:** busca os colaboradores ativos (não excluídos e não desligados) conforme os filtros e devolve suas inconsistências no período, ordenadas por nome, data e tipo. Usuário restrito só vê colaboradores das empresas liberadas (`req.empresas`); o middleware de escopo também retorna 403 se `body.empresa` estiver fora delas.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum
- **Query:** nenhuma
- **Corpo (JSON):**
  - `ini` (data `AAAA-MM-DD`, obrigatório) — data inicial.
  - `fim` (data `AAAA-MM-DD`, obrigatório) — data final (inclusiva).
  - `empresa` (inteiro, opcional) — id da empresa.
  - `departamento` (inteiro, opcional) — id do departamento.
  - `cargo` (inteiro, opcional) — id do cargo.
  - `tipos` (objeto, opcional) — `{ fm, falta, atraso, saida }`; cada tipo é incluído a menos que venha explicitamente `false`.
  - `minimoAtraso` (inteiro, opcional) — minutos mínimos para listar atraso/saída antecipada (não se aplica a falta). Padrão 0.
- **Resposta (200):** `{ ok:true, itens:[ ... ] }` (lista vazia se nenhum colaborador atender aos filtros). Cada item:
  - `pk` — id do colaborador; `nome`; `cracha` — número do crachá; `departamento` (descrição ou ''); `empresa` (id).
  - `data` (`AAAA-MM-DD`), `tipo` (`'fm'|'falta'|'atraso'|'saida'`), `detalhe` (texto, ex.: `"Batidas: 08:00 12:00 13:00"`, `"Sem batidas"` ou `"<evento>: HH:MM"`).
  - Para `fm`: `atividade` — código de atividade do dia (quando houver).
  - Para `falta`/`atraso`/`saida`: `evento` (id do evento) e `minutos`.
- **Erros de negócio:**
  - 400 `Informe a data inicial e a final.`
  - 400 `A data inicial não pode ser maior que a final.`
  - 400 `Use um período de até 62 dias.`
  - 500 `Erro ao buscar as inconsistências: <mensagem técnica>`

Exemplo de corpo e resposta:
```json
{ "ini": "2026-01-01", "fim": "2026-01-31", "empresa": 1, "tipos": { "fm": true, "saida": false }, "minimoAtraso": 10 }
```
```json
{ "ok": true, "itens": [{ "pk": 1, "data": "2026-01-05", "tipo": "fm", "detalhe": "Batidas: 08:00 12:00 13:00", "atividade": null, "nome": "FULANO DE TAL", "cracha": 123, "departamento": "ADMINISTRATIVO", "empresa": 1 }] }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/timesheet/collective/pending" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "ini": "2026-09-01", "fim": "2026-09-30", "empresa": 1, "tipos": { "fm": true, "falta": true, "atraso": true, "saida": false }, "minimoAtraso": 10 }'
```

Resposta (200):

```json
{
  "ok": true,
  "itens": [
    { "pk": 101, "data": "2026-09-05", "tipo": "fm", "detalhe": "Batidas: 08:00 12:00 13:00", "atividade": null, "nome": "ANA EXEMPLO DA SILVA", "cracha": 123, "departamento": "ADMINISTRATIVO", "empresa": 1 },
    { "pk": 102, "data": "2026-09-08", "tipo": "atraso", "detalhe": "ATRASO: 00:25", "evento": 30, "minutos": 25, "nome": "JOÃO EXEMPLO SOUZA", "cracha": 124, "departamento": "", "empresa": 1 }
  ]
}
```

Erro (400):

```json
{ "ok": false, "error": "Use um período de até 62 dias." }
```

### 16.2 Tabelas do banco usadas
- `hs_tb_01060`
- `hs_tb_01100`
- `hs_tb_01170`
- `hs_tb_01310`
- `hs_tb_01320`

### 16.3 Jobs automáticos
Nenhum.

---

## 17. Calendários de feriados (routes/calendarios.js)

Cadastro de calendários de feriados (`hs_tb_01130`) e seus feriados (`hs_tb_01131`) na base (tenant) do usuário logado. Rotas para usuário do site (`Authorization: Bearer <token>`); não estão liberadas para aparelhos. O arquivo não faz checagem extra de perfil: qualquer usuário autenticado do site pode chamar.

Sugestões de feriados:
- **Nacionais fixos** (repetem todo ano) e **móveis** calculados pela Páscoa (Sexta-feira Santa; Carnaval opcional, como ponto facultativo). Corpus Christi não entra (onde for feriado municipal, deve ser cadastrado na cidade).
- **Estaduais** por UF e **municipais** por cidade vêm da tabela `cad_feriados_base`, criada automaticamente na base com uma carga inicial. Feriados municipais novos marcados como `municipal` podem ser gravados nela para as próximas empresas da mesma cidade.

Regras de gravação: feriado móvel (descrição com Sexta-feira Santa, Paixão, Carnaval, Corpus, Páscoa ou Cinzas) nunca pode ser "repete todo ano"; feriados que repetem são guardados com o ano 2000; a descrição é abreviada (Nossa Senhora → N.S., Aniversário → ANIV., etc.) e cortada em 21 caracteres; linhas duplicadas (mesmo dia/mês para os que repetem, mesma data para os demais) são ignoradas. Ao salvar, a lista enviada **substitui** a lista inteira do calendário.

Erros: validação → `400` com a mensagem; demais → `500` com 'Erro: ' + mensagem.

### 17.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| GET | `/api/registrations/calendars` | Lista os calendários com a quantidade de feriados e de pessoas |
| GET | `/api/registrations/calendars/cities` | Busca cidades pelo nome (para sugerir feriados) |
| GET | `/api/registrations/calendars/suggestions` | Sugestões de feriados (nacionais, móveis, estaduais e municipais) |
| GET | `/api/registrations/calendars/:id` | Um calendário com seus feriados |
| POST | `/api/registrations/calendars` | Cria um calendário com a lista de feriados |
| PUT | `/api/registrations/calendars/:id` | Altera o nome e substitui a lista de feriados de um calendário |

### 17.1 `GET /api/registrations/calendars`
- **Descrição:** todos os calendários da base, ordenados pelo código.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items }` — `items[]`: `id`, `codigo`, `descricao`, `feriados` (int, quantidade), `pessoas` (int, colaboradores ativos — não excluídos nem desligados — que usam o calendário).
- **Erros de negócio:** `500` 'Erro: ...'.

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/calendars" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [{ "id": 7, "codigo": 7, "descricao": "CIDADE EXEMPLO - SP", "feriados": 14, "pessoas": 35 }]
}
```

### 17.2 `GET /api/registrations/calendars/cities`
- **Descrição:** busca cidades do cadastro pelo nome (comparação sem acento e sem diferenciar maiúsculas).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** `q` (string) — trecho do nome; com menos de 2 caracteres a lista volta vazia.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items }` — até 30 itens: `id`, `nome`, `uf`.
- **Erros de negócio:** `500` 'Erro: ...'.

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/calendars/cities?q=exemplo" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true, "items": [{ "id": 123, "nome": "CIDADE EXEMPLO", "uf": "SP" }] }
```

### 17.3 `GET /api/registrations/calendars/suggestions`
- **Descrição:** lista de feriados sugeridos para montar um calendário, para o ano atual e os dois seguintes. Garante a existência (e a carga inicial) da tabela `cad_feriados_base`.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:**
  - `cidade` (int, opcional) — id da cidade; inclui os feriados estaduais da UF e os municipais da cidade.
  - `carnaval` (string, opcional) — `'1'` inclui segunda e terça de Carnaval.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, cidade, anos, items }`
  - `cidade`: `{ id, nome, uf }` ou `null`;
  - `anos`: `[ano atual, +1, +2]`;
  - `items[]`: `data` (`AAAA-MM-DD`; ano `2000` nos que repetem), `repete` (boolean), `descricao`, `origem` ('Nacional', 'Nacional (móvel)', 'Estadual (UF)' ou 'Municipal (cidade)').
- **Erros de negócio:** `400` 'Escolha a cidade.' (id de cidade inexistente); `500` 'Erro: ...'.

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/calendars/suggestions?cidade=123&carnaval=1" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "cidade": { "id": 123, "nome": "CIDADE EXEMPLO", "uf": "SP" },
  "anos": [2026, 2027, 2028],
  "items": [
    { "data": "2000-01-01", "repete": true, "descricao": "CONFRAT. UNIVERSAL", "origem": "Nacional" },
    { "data": "2026-04-03", "repete": false, "descricao": "SEXTA-FEIRA SANTA", "origem": "Nacional (móvel)" },
    { "data": "2000-07-09", "repete": true, "descricao": "REV. CONSTITUC. 1932", "origem": "Estadual (SP)" }
  ]
}
```

Erro (400):

```json
{ "ok": false, "error": "Escolha a cidade." }
```

### 17.4 `GET /api/registrations/calendars/:id`
- **Descrição:** um calendário e seus feriados (primeiro os que repetem, ordenados por mês/dia; depois os de data única).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (int, só dígitos) — id do calendário.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, calendario, feriados }`
  - `calendario`: `{ id, codigo, descricao }`;
  - `feriados[]`: `data` (`AAAA-MM-DD`), `repete` (boolean), `tipo` ('F' = feriado), `descricao`, `movel` (boolean, calculado pela descrição).
- **Erros de negócio:** `400` 'Calendário não encontrado.'; `500` 'Erro: ...'.

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/calendars/7" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "calendario": { "id": 7, "codigo": 7, "descricao": "CIDADE EXEMPLO - SP" },
  "feriados": [
    { "data": "2000-01-01", "repete": true, "tipo": "F", "descricao": "CONFRAT. UNIVERSAL", "movel": false },
    { "data": "2026-04-03", "repete": false, "tipo": "F", "descricao": "SEXTA-FEIRA SANTA", "movel": true }
  ]
}
```

Erro (400):

```json
{ "ok": false, "error": "Calendário não encontrado." }
```

### 17.5 `POST /api/registrations/calendars`
- **Descrição:** cria um calendário (código = maior código + 1) e grava sua lista de feriados, numa transação. Se `cidade` for informada, os feriados marcados como `municipal` e `repete` (que não coincidam com nacionais ou estaduais da UF) são guardados em `cad_feriados_base` para a cidade.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `descricao` (string, obrigatório) — nome do calendário (maiúsculas, até 50 caracteres).
  - `feriados` (array) — itens `{ data (AAAA-MM-DD), descricao (string), repete (boolean), municipal (boolean) }`.
  - `cidade` (int, opcional) — id da cidade, para guardar os feriados municipais.
- **Resposta (200):** `{ ok:true, id, codigo, mensagem }` — `mensagem`: 'Calendário criado com N feriado(s).' + (se houver) ' N feriado(s) municipal(is) guardado(s) na base da cidade.'
- **Erros de negócio:**
  - `400` 'Informe o nome do calendário (ex.: <CIDADE> - <UF>).' (o texto real traz o nome de uma cidade como exemplo)
  - `400` 'Linha N: data inválida.'
  - `400` 'Linha N: informe a descrição do feriado.'
  - `400` '"<descrição>" é feriado móvel (a data muda todo ano, pela Páscoa): não pode ser "repete todo ano". Cadastre a data de cada ano.'
  - `400` 'Escolha a cidade.' (cidade informada inexistente)
  - `500` 'Erro: ...'

Exemplo:

```json
POST /api/registrations/calendars   (Authorization: Bearer eyJ...exemplo)
{ "descricao": "CIDADE EXEMPLO - SP", "cidade": 123,
  "feriados": [ { "data": "2026-01-01", "descricao": "CONFRAT. UNIVERSAL", "repete": true },
                { "data": "2026-04-03", "descricao": "SEXTA-FEIRA SANTA", "repete": false },
                { "data": "2026-06-10", "descricao": "ANIV. DA CIDADE", "repete": true, "municipal": true } ] }

200 { "ok": true, "id": 7, "codigo": 7, "mensagem": "Calendário criado com 3 feriado(s). 1 feriado(s) municipal(is) guardado(s) na base da cidade." }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/registrations/calendars" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "descricao": "CIDADE EXEMPLO - SP", "cidade": 123, "feriados": [
        { "data": "2026-01-01", "descricao": "CONFRAT. UNIVERSAL", "repete": true },
        { "data": "2026-04-03", "descricao": "SEXTA-FEIRA SANTA", "repete": false },
        { "data": "2026-06-10", "descricao": "ANIV. DA CIDADE", "repete": true, "municipal": true } ] }'
```

Resposta (200):

```json
{ "ok": true, "id": 7, "codigo": 7, "mensagem": "Calendário criado com 3 feriado(s). 1 feriado(s) municipal(is) guardado(s) na base da cidade." }
```

Erro (400):

```json
{ "ok": false, "error": "\"SEXTA-FEIRA SANTA\" é feriado móvel (a data muda todo ano, pela Páscoa): não pode ser \"repete todo ano\". Cadastre a data de cada ano." }
```

### 17.6 `PUT /api/registrations/calendars/:id`
- **Descrição:** altera o nome do calendário e substitui toda a lista de feriados, numa transação; grava os municipais na base da cidade (como no `POST`) e registra a alteração no log do sistema. Os períodos já calculados não mudam sozinhos: é preciso recalcular.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (int, só dígitos) — id do calendário.
- **Query:** nenhuma.
- **Corpo (JSON):** igual ao do `POST` (`descricao`, `feriados`, `cidade`).
- **Resposta (200):** `{ ok:true, id, mensagem }` — `mensagem`: 'Calendário salvo com N feriado(s). Recalcule os períodos abertos para aplicar.' + (se houver) ' N feriado(s) municipal(is) guardado(s) na base da cidade.'
- **Erros de negócio:**
  - `400` 'Informe o nome do calendário.'
  - `400` 'Calendário não encontrado.'
  - `400` 'Linha N: data inválida.' / 'Linha N: informe a descrição do feriado.' / mensagem de feriado móvel (ver 17.5)
  - `400` 'Escolha a cidade.'
  - `500` 'Erro: ...'

**Exemplo**

```bash
curl -X PUT "http://localhost:3000/api/registrations/calendars/7" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "descricao": "CIDADE EXEMPLO - SP", "feriados": [
        { "data": "2026-01-01", "descricao": "CONFRAT. UNIVERSAL", "repete": true },
        { "data": "2027-03-26", "descricao": "SEXTA-FEIRA SANTA", "repete": false } ] }'
```

Resposta (200):

```json
{ "ok": true, "id": 7, "mensagem": "Calendário salvo com 2 feriado(s). Recalcule os períodos abertos para aplicar." }
```

Erro (400):

```json
{ "ok": false, "error": "Linha 2: data inválida." }
```

### 17.7 Tabelas do banco usadas
`hs_tb_01130`, `hs_tb_01131`, `hs_tb_01170`, `hs_tb_01020`, `hs_tb_01981`, `cad_feriados_base` (criada automaticamente se não existir).

### 17.8 Jobs automáticos
Nenhum.

---

## 18. Locais (routes/locais.js)

Módulo do relatório **Relatórios > Locais de registro**: mostra onde cada colaborador bateu o ponto (GPS enviado pelo app e gravado em `loc_batidas_api` pela sincronização de pontos) e onde assinou documentos (`doc_assinaturas_api.ds_geo`). Também mantém a **cerca virtual** do colaborador (centro + raio em metros, no cadastro de pessoas). Um ponto é considerado **fora da cerca** quando `distância ao centro − precisão do GPS > raio` (distância calculada por haversine). Só a cerca **ativa** é usada nas avaliações.

Regras comuns:
- Período (`de`/`ate`, formato `AAAA-MM-DD`): se ausente ou inválido, `de` = 1º dia do mês atual e `ate` = hoje; se `de > ate`, os dois são trocados.
- Usuário restrito (`req.empresas`) só vê colaboradores das suas empresas.
- Erros: `{ ok:false, error }` com o status da validação ou 500 com `e.message`.
- A tabela `cerca_pessoas_api` é criada automaticamente (`CREATE TABLE IF NOT EXISTS`) na primeira chamada de cada base. Se `loc_batidas_api` ou `doc_assinaturas_api` não existirem na base, os dados de local/assinatura vêm vazios em vez de dar erro.

### 18.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| GET | `/api/persons/:pk/geofence` | Lê a cerca virtual do colaborador e o último local registrado |
| POST | `/api/persons/:pk/geofence` | Cria/altera a cerca virtual do colaborador |
| DELETE | `/api/persons/:pk/geofence` | Desativa a cerca virtual do colaborador |
| GET | `/api/locations/filters` | Listas de empresas e departamentos para os filtros do relatório |
| GET | `/api/locations/employees` | Colaboradores com pontos no período (total, com local, fora da cerca) |
| GET | `/api/locations/person/:pk` | Todos os pontos e assinaturas do colaborador no período, com avaliação da cerca |
| GET | `/api/locations/inconsistencies.csv` | Planilha CSV dos pontos fora da cerca no filtro |

### 18.1 `GET /api/persons/:pk/geofence`
- **Descrição:** retorna a cerca virtual cadastrada para o colaborador (ativa ou não) e o último local GPS registrado por ele (mais recente em `loc_batidas_api`), útil para centralizar o mapa.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `pk` (inteiro) — id do colaborador (`hs_tb_01170`).
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, cerca, ultimo }`
  - `cerca`: `{ lat, lng, raio, nome, ativo }` ou `null` se nunca cadastrada.
  - `ultimo`: `{ lat, lng, precisao (m, arredondada ou null), dt }` ou `null`.
- **Erros de negócio:** 404 `Colaborador não encontrado.`; 403 `Sem acesso a este colaborador.`

**Exemplo**

```bash
curl "http://localhost:3000/api/persons/101/geofence" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "cerca": { "lat": -23.5, "lng": -46.6, "raio": 200, "nome": "SEDE", "ativo": true },
  "ultimo": { "lat": -23.5004, "lng": -46.6002, "precisao": 12, "dt": "2026-10-06T11:02:00.000Z" }
}
```

Erro (404):

```json
{ "ok": false, "error": "Colaborador não encontrado." }
```

### 18.2 `POST /api/persons/:pk/geofence`
- **Descrição:** cria ou substitui (upsert por colaborador) a cerca virtual. Grava data da alteração e o login do usuário que alterou.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `pk` (inteiro) — id do colaborador.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `lat` (número) — latitude do centro (−90 a 90).
  - `lng` (número) — longitude do centro (−180 a 180).
  - `raio` (número) — raio em metros, arredondado; entre 20 e 50000.
  - `nome` (texto, opcional) — nome/rótulo do local (até 80 caracteres).
  - `ativo` (booleano, opcional) — padrão `true`; só fica inativa se enviado `false`.
- **Resposta (200):** `{ ok:true, cerca:{ lat, lng, raio, nome, ativo }, mensagem:'Cerca virtual salva.' }`
- **Erros de negócio:** 400 `Marque o centro da cerca no mapa.`; 400 `Raio entre 20 m e 50 km.`; 404 `Colaborador não encontrado.`; 403 `Sem acesso a este colaborador.`

Exemplo:
```http
POST /api/persons/123/geofence
Authorization: Bearer eyJ...exemplo
Content-Type: application/json

{ "lat": -23.55052, "lng": -46.633308, "raio": 200, "nome": "Sede", "ativo": true }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/persons/101/geofence" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "lat": -23.5000, "lng": -46.6000, "raio": 200, "nome": "SEDE", "ativo": true }'
```

Resposta (200):

```json
{
  "ok": true,
  "cerca": { "lat": -23.5, "lng": -46.6, "raio": 200, "nome": "SEDE", "ativo": true },
  "mensagem": "Cerca virtual salva."
}
```

Erro (400):

```json
{ "ok": false, "error": "Raio entre 20 m e 50 km." }
```

### 18.3 `DELETE /api/persons/:pk/geofence`
- **Descrição:** desativa a cerca (`ck_ativo = false`), sem apagar o registro; grava data e login de quem alterou. Se não houver cerca, nada é alterado e a resposta continua sendo sucesso.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `pk` (inteiro) — id do colaborador.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true }`
- **Erros de negócio:** 404 `Colaborador não encontrado.`; 403 `Sem acesso a este colaborador.`

**Exemplo**

```bash
curl -X DELETE "http://localhost:3000/api/persons/101/geofence" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true }
```

Erro (403):

```json
{ "ok": false, "error": "Sem acesso a este colaborador." }
```

### 18.4 `GET /api/locations/filters`
- **Descrição:** fornece as opções dos filtros do relatório.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, empresas:[{ id, nome }], departamentos:[{ id, nome }] }` — empresas limitadas ao escopo do usuário (todas se irrestrito); departamentos sem filtro de escopo; ambos ordenados por nome.
- **Erros de negócio:** nenhum específico (500 em falha).

**Exemplo**

```bash
curl "http://localhost:3000/api/locations/filters" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "empresas": [{ "id": 1, "nome": "EMPRESA EXEMPLO LTDA" }],
  "departamentos": [{ "id": 3, "nome": "ADMINISTRATIVO" }]
}
```

### 18.5 `GET /api/locations/employees`
- **Descrição:** lista os colaboradores que têm pontos (não excluídos) no período, com contagem total de pontos, quantos têm local GPS e quantos caíram fora da cerca ativa. Ordenada por mais pontos fora, depois por quem tem local, depois por nome. Limite de 1000 linhas.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:**
  - `q` (texto) — se só dígitos, busca crachá **ou** Folha exatos; senão, trecho do nome (sem diferenciar acentos/maiúsculas).
  - `empresa` (inteiro) — id da empresa.
  - `departamento` (inteiro) — id do departamento.
  - `de`, `ate` (data `AAAA-MM-DD`) — período (padrão: mês atual até hoje).
  - `fora` (`'1'`) — só colaboradores com ao menos um ponto fora da cerca.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, de, ate, items:[...] }`, cada item com `pk`, `nome`, `cracha`, `folha`, `empresa`, `departamento`, `pontos`, `com_local`, `fora`, `ultimo` (data/hora do último ponto), `tem_cerca` (cerca ativa).
- **Erros de negócio:** nenhum específico (403 do middleware de escopo se `empresa` estiver fora do escopo; 500 em falha).

**Exemplo**

```bash
curl "http://localhost:3000/api/locations/employees?empresa=1&de=2026-09-01&ate=2026-09-30&fora=1" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "de": "2026-09-01",
  "ate": "2026-09-30",
  "items": [
    { "pk": 101, "nome": "ANA EXEMPLO DA SILVA", "cracha": 123, "folha": 4567, "empresa": "EMPRESA EXEMPLO LTDA", "departamento": "ADMINISTRATIVO",
      "pontos": 84, "com_local": 80, "fora": 3, "ultimo": "2026-09-30T20:01:00.000Z", "tem_cerca": true }
  ]
}
```

### 18.6 `GET /api/locations/person/:pk`
- **Descrição:** detalhe de um colaborador no período: todos os pontos (com ou sem local) e as assinaturas de documentos com local, cada um avaliado contra a cerca ativa (distância e se está fora).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `pk` (inteiro) — id do colaborador.
- **Query:** `de`, `ate` (data `AAAA-MM-DD`) — período (padrão: mês atual até hoje).
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, de, ate, pessoa, cerca, pontos, assinaturas }`
  - `pessoa`: `{ pk, nome, cracha, folha, empresa, departamento }`.
  - `cerca`: `{ lat, lng, raio, nome, ativo }` somente se ativa; senão `null`.
  - `pontos[]`: `{ dt, tipo, relogio, lat, lng, precisao, dist?, fora? }` — `dist` (m) e `fora` (booleano) só quando há cerca ativa e local no ponto. O local é associado ao ponto pelo mesmo minuto da marcação.
  - `assinaturas[]`: `{ dt, titulo, lat?, lng?, precisao?, dist?, fora? }` — somente assinaturas com status `assinado` no período; coordenadas extraídas do texto de geolocalização gravado.
- **Erros de negócio:** 404 `Colaborador não encontrado.`; 403 `Sem acesso a este colaborador.`

**Exemplo**

```bash
curl "http://localhost:3000/api/locations/person/101?de=2026-09-01&ate=2026-09-30" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "de": "2026-09-01",
  "ate": "2026-09-30",
  "pessoa": { "pk": 101, "nome": "ANA EXEMPLO DA SILVA", "cracha": 123, "folha": 4567, "empresa": "EMPRESA EXEMPLO LTDA", "departamento": "ADMINISTRATIVO" },
  "cerca": { "lat": -23.5, "lng": -46.6, "raio": 200, "nome": "SEDE", "ativo": true },
  "pontos": [
    { "dt": "2026-09-01T11:00:00.000Z", "tipo": "O", "relogio": "RP00000000000000", "lat": -23.5003, "lng": -46.6001, "precisao": 10, "dist": 35, "fora": false },
    { "dt": "2026-09-01T15:00:00.000Z", "tipo": "O", "relogio": "00000000000000001", "lat": null, "lng": null, "precisao": null }
  ],
  "assinaturas": [
    { "dt": "2026-09-10T13:20:00.000Z", "titulo": "TERMO EXEMPLO", "lat": -23.51, "lng": -46.61, "precisao": 15, "dist": 1420, "fora": true }
  ]
}
```

Erro (404):

```json
{ "ok": false, "error": "Colaborador não encontrado." }
```

### 18.7 `GET /api/locations/inconsistencies.csv`
- **Descrição:** gera a planilha das inconsistências de local: uma linha por ponto fora da cerca ativa, para os colaboradores do mesmo filtro de `/api/locations/employees` (forçando `fora=1`). Separador `;`, quebras de linha CRLF, UTF-8 com BOM (abre direto no Excel).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** mesmos de `/api/locations/employees` (`q`, `empresa`, `departamento`, `de`, `ate`); `fora` é ignorado (sempre `1`).
- **Corpo (JSON):** nenhum.
- **Resposta (200):** arquivo CSV com colunas: Colaborador, Crachá, Folha, Empresa, Departamento, Data (dd/mm/aaaa), Hora (hh:mm), Inconsistência (`Ponto fora da cerca virtual`), Distância do centro (m), Raio da cerca (m), Precisão do GPS (m), Latitude, Longitude, Mapa (link do Google Maps). Cabeçalhos extras: `Content-Disposition: attachment; filename="inconsistencias_local_AAAAMMDD_AAAAMMDD.csv"` e `X-Linhas` (quantidade de linhas de dados).
- **Content-Type:** `text/csv; charset=utf-8`
- **Erros de negócio:** nenhum específico (erros retornam JSON `{ ok:false, error }`, 500 em falha).

**Exemplo**

```bash
curl "http://localhost:3000/api/locations/inconsistencies.csv?empresa=1&de=2026-09-01&ate=2026-09-30" \
  -H "Authorization: Bearer $TOKEN" \
  -o inconsistencias_local_20260901_20260930.csv
```

Resposta: arquivo `Content-Type: text/csv; charset=utf-8` (separador `;`, UTF-8 com BOM; cabeçalho `X-Linhas` com a quantidade de linhas).

### 18.8 Tabelas do banco usadas
- `cerca_pessoas_api` (criada automaticamente)
- `loc_batidas_api`
- `hs_tb_01170`
- `hs_tb_01050`
- `hs_tb_01060`
- `hs_tb_01310`
- `doc_assinaturas_api`
- `doc_documentos_api`

### 18.9 Jobs automáticos
Nenhum.

---

## 19. Eventos (routes/eventos.js)

Cadastro de **eventos** de cálculo (`hs_tb_01100`) com:
- **natureza** para indicadores/dashboard (`hs_tb_01340`), em categorias com sinal positivo (provento) ou negativo (desconto);
- **vínculo com o evento de resumo/folha** (`hs_tb_01101`, ligado via `hs_tb_01102`), que define se gera resumo e se vai para a folha.

Também lista/cria/altera os eventos de resumo/folha. As tabelas são globais da base (não há filtro por empresa neste módulo). Gravações de evento e de resumo rodam em transação.

Categorias de natureza (`categoria`):

| Código | Nome | Sinal |
|---|---|---|
| `DN` | Horas normais | + |
| `NN` | Horas noturnas / adicional noturno | + |
| `DE` | Horas extras | + |
| `DC` | Créditos (banco de horas / compensação) | + |
| `FA` | Faltas e atrasos | − |
| `DP` | Débitos (banco de horas / compensação) | − |

Tratamento de erros comum: validação → 400 `{ ok:false, error:'mensagem' }`; violação de chave única → 409 `Já existe um evento com esse código.`; demais → 500 `Erro: <e.message>`.

### 19.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| GET | `/api/registrations/event-registrations` | Lista os eventos ativos com natureza e resumo/folha |
| GET | `/api/registrations/event-registrations/:id` | Lê um evento para edição |
| GET | `/api/registrations/summaries` | Lista os eventos de resumo/folha ativos |
| POST | `/api/registrations/summaries` | Cria ou altera um evento de resumo/folha |
| POST | `/api/registrations/event-registrations` | Cria um evento |
| PUT | `/api/registrations/event-registrations/:id` | Altera um evento |
| DELETE | `/api/registrations/event-registrations/:id` | Exclui (logicamente) um evento |

### 19.1 `GET /api/registrations/event-registrations`
- **Descrição:** lista os eventos não excluídos, ordenados por código, com a natureza e o evento de resumo/folha vinculado (somente resumo não excluído).
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, categorias, items }`
  - `categorias`: objeto das categorias (`{ DN:{ nome, sinal }, ... }`).
  - `items[]`: `id`, `codigo`, `descricao`, `fator` (número), `categoria`, `sinal` (`'+'`, `'-'` ou `null`), `resumo_codigo`, `resumo` (descrição), `folha` (booleano), `gera_resumo` (booleano).
- **Erros de negócio:** nenhum específico.

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/event-registrations" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "categorias": {
    "DN": { "nome": "Horas normais", "sinal": "+" },
    "DE": { "nome": "Horas extras", "sinal": "+" },
    "FA": { "nome": "Faltas e atrasos", "sinal": "-" }
  },
  "items": [
    { "id": 45, "codigo": 150, "descricao": "HORA EXTRA 60%", "fator": 1.6, "categoria": "DE", "resumo_codigo": 12, "resumo": "HORAS EXTRAS 60%", "folha": true, "gera_resumo": true, "sinal": "+" }
  ]
}
```

(`categorias` traz as seis categorias; abreviado acima.)

### 19.2 `GET /api/registrations/event-registrations/:id`
- **Descrição:** retorna os dados de um evento para o formulário de edição.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro) — id do evento.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, evento }` com `id`, `codigo`, `descricao`, `fator`, `dsrHorista`, `dsrMensalista`, `dsrEstagiario`, `dsrProfessor`, `espelho`, `espelhoTexto`, `web`, `monetario`, `atestado` (booleanos, exceto textos/números), `categoria` (código ou `''`), `resumoId` (id do resumo/folha ou `null`).
- **Erros de negócio:** 400 `Evento não encontrado.`

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/event-registrations/45" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "evento": {
    "id": 45, "codigo": 150, "descricao": "HORA EXTRA 60%", "fator": 1.6,
    "dsrHorista": true, "dsrMensalista": false, "dsrEstagiario": false, "dsrProfessor": false,
    "espelho": true, "espelhoTexto": "HE 60%", "web": true, "monetario": false, "atestado": false,
    "categoria": "DE", "resumoId": 12
  }
}
```

Erro (400):

```json
{ "ok": false, "error": "Evento não encontrado." }
```

### 19.3 `GET /api/registrations/summaries`
- **Descrição:** lista os eventos de resumo/folha não excluídos, ordenados por código.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items:[{ id, codigo, descricao, gera_resumo, folha }] }`
- **Erros de negócio:** nenhum específico.

**Exemplo**

```bash
curl "http://localhost:3000/api/registrations/summaries" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true, "items": [{ "id": 12, "codigo": 12, "descricao": "HORAS EXTRAS 60%", "gera_resumo": true, "folha": true }] }
```

### 19.4 `POST /api/registrations/summaries`
- **Descrição:** cria (sem `id`) ou altera (com `id`) um evento de resumo/folha. Na criação, as demais regras (contagem de horas/dias por categoria de funcionário) recebem os valores padrão do sistema.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `id` (inteiro, opcional) — se informado, altera esse resumo.
  - `codigo` (inteiro) — código (≥ 1).
  - `descricao` (texto) — descrição (até 60 caracteres).
  - `geraResumo` (booleano) — gera resumo.
  - `folha` (booleano) — vai para a folha.
- **Resposta (200):** `{ ok:true, id, mensagem:'Evento de resumo/folha salvo.' }`
- **Erros de negócio:** 400 `Informe o código do evento de resumo/folha.`; 400 `Informe a descrição do evento de resumo/folha.`; 400 `Já existe um evento de resumo com o código <codigo>.`

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/registrations/summaries" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "codigo": 12, "descricao": "HORAS EXTRAS 60%", "geraResumo": true, "folha": true }'
```

Resposta (200):

```json
{ "ok": true, "id": 12, "mensagem": "Evento de resumo/folha salvo." }
```

Erro (400):

```json
{ "ok": false, "error": "Já existe um evento de resumo com o código 12." }
```

### 19.5 `POST /api/registrations/event-registrations`
- **Descrição:** cria um evento, grava a natureza (categoria) e o vínculo com o evento de resumo/folha.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** nenhum.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `codigo` (inteiro) — código do evento (≥ 1, único entre os não excluídos).
  - `descricao` (texto) — até 100 caracteres.
  - `fator` (número ou texto com vírgula) — 0 a 99; vazio/ausente = 0 (ex.: `1,60` para hora extra 60%).
  - `dsrHorista`, `dsrMensalista`, `dsrEstagiario`, `dsrProfessor` (booleanos) — reflexo no DSR por categoria de funcionário.
  - `espelho` (booleano) — exibe no espelho de ponto.
  - `espelhoTexto` (texto) — texto exibido no espelho (até 30 caracteres; obrigatório se `espelho`).
  - `web` (booleano) — habilitado na web.
  - `monetario` (booleano) — verba monetária.
  - `atestado` (booleano) — evento de atestado.
  - `categoria` (texto, opcional) — natureza: `DN`, `NN`, `DE`, `DC`, `FA` ou `DP`; vazio remove a natureza.
  - `resumoId` (inteiro, opcional) — id do evento de resumo/folha; vazio remove o vínculo.
- **Resposta (200):** `{ ok:true, id, mensagem:'Evento cadastrado com sucesso.' }`
- **Erros de negócio:** 400 `Informe o código do evento.`; 400 `Informe a descrição do evento.`; 400 `Fator inválido (ex.: 1,60 para hora extra 60%).`; 400 `Natureza inválida.`; 400 `Informe o texto que aparece no espelho (ou desmarque a opção).`; 400 `Já existe outro evento com o código <codigo>.`; 400 `Evento de resumo/folha não encontrado.`; 409 `Já existe um evento com esse código.`

Exemplo:
```http
POST /api/registrations/event-registrations
Authorization: Bearer eyJ...exemplo
Content-Type: application/json

{ "codigo": 150, "descricao": "HORA EXTRA 60%", "fator": "1,60", "categoria": "DE", "resumoId": 12, "espelho": true, "espelhoTexto": "HE 60%" }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/registrations/event-registrations" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "codigo": 150, "descricao": "HORA EXTRA 60%", "fator": "1,60", "dsrHorista": true, "espelho": true, "espelhoTexto": "HE 60%", "web": true, "categoria": "DE", "resumoId": 12 }'
```

Resposta (200):

```json
{ "ok": true, "id": 45, "mensagem": "Evento cadastrado com sucesso." }
```

Erro (400):

```json
{ "ok": false, "error": "Fator inválido (ex.: 1,60 para hora extra 60%)." }
```

### 19.6 `PUT /api/registrations/event-registrations/:id`
- **Descrição:** altera um evento existente e regrava natureza e vínculo de resumo/folha (mesma validação da criação). O vínculo com o resumo só é refeito se `resumoId` mudar.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro) — id do evento.
- **Query:** nenhuma.
- **Corpo (JSON):** mesmos campos de `POST /api/registrations/event-registrations`.
- **Resposta (200):** `{ ok:true, id, mensagem:'Evento atualizado com sucesso.' }`
- **Erros de negócio:** os mesmos da criação (19.5).

**Exemplo**

```bash
curl -X PUT "http://localhost:3000/api/registrations/event-registrations/45" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "codigo": 150, "descricao": "HORA EXTRA 60%", "fator": "1,60", "dsrHorista": true, "espelho": true, "espelhoTexto": "HE 60%", "web": true, "categoria": "DE", "resumoId": 12 }'
```

Resposta (200):

```json
{ "ok": true, "id": 45, "mensagem": "Evento atualizado com sucesso." }
```

Erro (400):

```json
{ "ok": false, "error": "Já existe outro evento com o código 150." }
```

### 19.7 `DELETE /api/registrations/event-registrations/:id`
- **Descrição:** exclusão lógica (`ch_excl_01100 = true`). Antes, bloqueia se o evento estiver em uso em algum parâmetro de cálculo não excluído (qualquer coluna de chave do parâmetro) ou em tabela de hora extra. Valores já calculados permanecem no histórico.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro) — id do evento.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, mensagem:'Evento excluído. Os valores já calculados continuam no histórico.' }`
- **Erros de negócio:** 400 `Evento usado no parâmetro <código do parâmetro>. Troque o evento no parâmetro antes de excluir.`; 400 `Evento usado em tabela de hora extra. Remova-o da tabela antes de excluir.`

**Exemplo**

```bash
curl -X DELETE "http://localhost:3000/api/registrations/event-registrations/45" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true, "mensagem": "Evento excluído. Os valores já calculados continuam no histórico." }
```

Erro (400):

```json
{ "ok": false, "error": "Evento usado em tabela de hora extra. Remova-o da tabela antes de excluir." }
```

### 19.8 Tabelas do banco usadas
- `hs_tb_01100`
- `hs_tb_01340`
- `hs_tb_01101`
- `hs_tb_01102`
- `hs_tb_01120`
- `hs_tb_01191`
- `information_schema.columns` (consulta de metadados)

### 19.9 Jobs automáticos
Nenhum.

---

## 20. Mensagens (routes/mensagens.js)

Mensagens para o colaborador exibidas no **app de ponto**, escritas no cadastro de pessoas do site. No app, a mensagem aparece **antes** da contagem da confirmação do ponto. Dois modos:
- `sempre`: aparece toda vez que o colaborador for bater o ponto, dentro da validade (início/fim);
- `uma_vez`: aparece até ele dar OK (ou a janela fechar sozinha após a duração, o que conta como vista).

A tabela `msg_pessoas_api` é criada automaticamente em cada base na primeira chamada. Excluir apenas desativa (o histórico de exibição é mantido). Erros: `{ ok:false, error }`; validações retornam 400 e falhas inesperadas 500 com `e.message`.

### 20.0 Índice

| Método | Rota | Para que serve |
|---|---|---|
| GET | `/api/persons/:pk/messages` | Lista as mensagens do colaborador (site) |
| POST | `/api/persons/:pk/messages` | Cria uma mensagem para o colaborador (site) |
| DELETE | `/api/persons/messages/:id` | Desativa uma mensagem (site) |
| GET | `/api/app/messages` | Mensagens vigentes a exibir no app para o colaborador (aparelho) |
| POST | `/api/app/messages/:id/read` | Registra que o colaborador viu a mensagem (aparelho) |

### 20.1 `GET /api/persons/:pk/messages`
- **Descrição:** lista até 100 mensagens do colaborador, ativas primeiro e mais recentes antes.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `pk` (inteiro) — id do colaborador.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items:[...] }`, cada item com `id`, `texto`, `modo`, `inicio`, `fim` (`AAAA-MM-DD` ou `null`), `ativo`, `criado`, `por` (login de quem criou), `lida` (data/hora da última leitura), `exibicoes`, `duracao` (segundos).
- **Erros de negócio:** 404 `Colaborador não encontrado.`; 403 `Sem acesso a este colaborador.`

**Exemplo**

```bash
curl "http://localhost:3000/api/persons/101/messages" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{
  "ok": true,
  "items": [
    { "id": 9, "texto": "ANA EXEMPLO DA SILVA, compareça ao RH até sexta.", "modo": "uma_vez", "inicio": "2026-10-01", "fim": "2026-10-10",
      "ativo": true, "criado": "2026-10-01T12:00:00.000Z", "por": "usuario.exemplo", "lida": null, "exibicoes": 0, "duracao": 15 }
  ]
}
```

### 20.2 `POST /api/persons/:pk/messages`
- **Descrição:** cria uma mensagem para o colaborador, registrando o login de quem criou.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `pk` (inteiro) — id do colaborador.
- **Query:** nenhuma.
- **Corpo (JSON):**
  - `texto` (texto) — obrigatório, até 600 caracteres.
  - `modo` (texto) — `'uma_vez'` ou `'sempre'` (qualquer outro valor vira `'sempre'`).
  - `inicio` (data `AAAA-MM-DD`, opcional) — início da validade; formato inválido é ignorado.
  - `fim` (data `AAAA-MM-DD`, opcional) — fim da validade; formato inválido é ignorado.
  - `duracao` (inteiro, opcional) — segundos que a janela fica aberta no app; 3 a 120, padrão 10.
- **Resposta (200):** `{ ok:true, item, mensagem:'Mensagem salva: aparece no app antes da confirmação do ponto.' }` (`item` no mesmo formato de 20.1).
- **Erros de negócio:** 400 `Escreva a mensagem.`; 400 `A data inicial não pode ser maior que a final.`; 404 `Colaborador não encontrado.`; 403 `Sem acesso a este colaborador.`

Exemplo:
```http
POST /api/persons/123/messages
Authorization: Bearer eyJ...exemplo
Content-Type: application/json

{ "texto": "FULANO DE TAL, compareça ao RH até sexta.", "modo": "uma_vez", "inicio": "2026-10-01", "fim": "2026-10-10", "duracao": 15 }
```

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/persons/101/messages" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{ "texto": "ANA EXEMPLO DA SILVA, compareça ao RH até sexta.", "modo": "uma_vez", "inicio": "2026-10-01", "fim": "2026-10-10", "duracao": 15 }'
```

Resposta (200):

```json
{
  "ok": true,
  "item": { "id": 9, "texto": "ANA EXEMPLO DA SILVA, compareça ao RH até sexta.", "modo": "uma_vez", "inicio": "2026-10-01", "fim": "2026-10-10",
            "ativo": true, "criado": "2026-10-01T12:00:00.000Z", "por": "usuario.exemplo", "lida": null, "exibicoes": 0, "duracao": 15 },
  "mensagem": "Mensagem salva: aparece no app antes da confirmação do ponto."
}
```

Erro (400):

```json
{ "ok": false, "error": "Escreva a mensagem." }
```

### 20.3 `DELETE /api/persons/messages/:id`
- **Descrição:** desativa a mensagem (`ck_ativo = false`); não apaga o registro.
- **Quem pode chamar:** site (Bearer).
- **Parâmetros de caminho:** `id` (inteiro) — id da mensagem.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true }`
- **Erros de negócio:** 404 `Mensagem não encontrada.`; 404 `Colaborador não encontrado.`; 403 `Sem acesso a este colaborador.`

**Exemplo**

```bash
curl -X DELETE "http://localhost:3000/api/persons/messages/9" \
  -H "Authorization: Bearer $TOKEN"
```

Resposta (200):

```json
{ "ok": true }
```

Erro (404):

```json
{ "ok": false, "error": "Mensagem não encontrada." }
```

### 20.4 `GET /api/app/messages`
- **Descrição:** retorna as mensagens a exibir agora para o colaborador: ativas, dentro da validade (data atual entre início e fim, quando informados) e, no modo `uma_vez`, ainda não lidas. Inclui também as mensagens dos outros vínculos do mesmo CPF quando o cadastro está marcado como duplo vínculo. Ordenadas pela data de criação.
- **Quem pode chamar:** dispositivo (Device) — rota liberada para o token do aparelho.
- **Parâmetros de caminho:** nenhum.
- **Query:** `pk` (inteiro) — id do colaborador (obrigatório).
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true, items:[{ id, texto, modo, duracao }] }` (`duracao` em segundos, padrão 10).
- **Erros de negócio:** 400 `pk obrigatório.`

Exemplo:
```http
GET /api/app/messages?pk=123
Authorization: Device dvc_...exemplo
```

**Exemplo**

```bash
curl "http://localhost:3000/api/app/messages?pk=101" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{ "ok": true, "items": [{ "id": 9, "texto": "ANA EXEMPLO DA SILVA, compareça ao RH até sexta.", "modo": "uma_vez", "duracao": 15 }] }
```

Erro (400):

```json
{ "ok": false, "error": "pk obrigatório." }
```

### 20.5 `POST /api/app/messages/:id/read`
- **Descrição:** registra que o colaborador viu a mensagem (deu OK ou a janela fechou sozinha): soma 1 em `exibicoes` e grava a data de leitura — no modo `uma_vez` mantém a primeira leitura (o que a tira da lista do app); no modo `sempre` atualiza para agora. Não valida a existência da mensagem (id inexistente também retorna sucesso).
- **Quem pode chamar:** dispositivo (Device) — rota liberada para o token do aparelho.
- **Parâmetros de caminho:** `id` (inteiro) — id da mensagem.
- **Query:** nenhuma.
- **Corpo (JSON):** nenhum.
- **Resposta (200):** `{ ok:true }`
- **Erros de negócio:** nenhum específico (500 em falha).

**Exemplo**

```bash
curl -X POST "http://localhost:3000/api/app/messages/9/read" \
  -H "Authorization: Device $TOKEN_APARELHO"
```

Resposta (200):

```json
{ "ok": true }
```

### 20.6 Tabelas do banco usadas
- `msg_pessoas_api` (criada automaticamente)
- `hs_tb_01170`
- `hs_tb_01175`

### 20.7 Jobs automáticos
Nenhum.

---

## Apêndice A — Tabelas do banco por módulo

Somente os nomes, conforme as consultas SQL de cada arquivo. "Master" = schema master (`project_erp_new`); as demais ficam no schema da base do cliente. Tabelas com sufixo `_api` são próprias desta API (várias são criadas automaticamente na primeira chamada).

| Módulo | Tabelas |
|---|---|
| server.js (núcleo) | Master: `usuarios_api`, `sessoes_api`, `dispositivos_api`, `usuarios_empresas_api`, `tenants_api`, `faces_grants_api`. Cliente: `hs_tb_01010`, `hs_tb_01011`, `hs_tb_01020`, `hs_tb_01050`, `hs_tb_01060`, `hs_tb_01080`, `hs_tb_01090`, `hs_tb_01120`, `hs_tb_01130`, `hs_tb_01140`, `hs_tb_01150`, `hs_tb_01160`, `hs_tb_01170`, `hs_tb_01171`, `hs_tb_01175`, `hs_tb_01180`, `hs_tb_01310`, `hs_tb_01311`, `hs_tb_01321`, `hs_tb_01400`, `hs_tb_01900`, `faces`, `loc_batidas_api` |
| batida.js / afd-repp.js (gravação da batida, sem rotas) | `hs_tb_01050`, `hs_tb_01170`, `hs_tb_01175`, `hs_tb_01310`, `hs_tb_01311`, `afd_repp_api`, `afd_config_api` |
| escopo.js (middleware) | `hs_tb_01050`, `hs_tb_01170`, `hs_tb_01310` |
| bases.js | Master: `usuarios_api`, `dispositivos_api`, `tenants_api`, `sessoes_api`, `usuarios_empresas_api`. Cliente/modelo: `hs_tb_01050`, `hs_tb_01060`, `hs_tb_01130`, `hs_tb_01140`, `hs_tb_01150`, `hs_tb_01170`, `hs_tb_01175`, `hs_tb_01311`, `empresa_calendario`, `faces` (e cópia das tabelas do schema modelo) |
| importacao.js | `hs_tb_01050`, `hs_tb_01060`, `hs_tb_01120`, `hs_tb_01140`, `hs_tb_01150`, `hs_tb_01160`, `hs_tb_01170`, `hs_tb_01175` (origem: banco do sistema anterior, somente leitura) |
| cadastros.js | `hs_tb_01020`, `hs_tb_01050`, `hs_tb_01100`, `hs_tb_01102`, `hs_tb_01120`, `hs_tb_01121`, `hs_tb_01140`, `hs_tb_01170`, `hs_tb_01190`, `hs_tb_01191`, `hs_tb_01340` |
| pessoas-extra.js | `hs_tb_01050`, `hs_tb_01080`, `hs_tb_01090`, `hs_tb_01140`, `hs_tb_01170`, `hs_tb_01171`, `hs_tb_01180`, `hs_tb_01330`, `hs_tb_01331`, `hs_tb_01981`, `dt_hist_horario_fun` |
| tratamento.js | `hs_tb_01050`, `hs_tb_01100`, `hs_tb_01120`, `hs_tb_01140`, `hs_tb_01170`, `hs_tb_01180`, `hs_tb_01310`, `hs_tb_01315`, `hs_tb_01320`, `hs_tb_01321`, `hs_tb_01322`, `hs_tb_01323`, `hs_tb_01381`, `hs_tb_01382`, `hs_tb_01383`, `hs_tb_01981`, `loc_batidas_api` |
| relatorios.js | `hs_tb_01050`, `hs_tb_01060`, `hs_tb_01100`, `hs_tb_01160`, `hs_tb_01170` (+ tabelas da grade do tratamento e funções de relatório do banco) |
| documentos.js | `doc_documentos_api`, `doc_assinaturas_api`, `hs_tb_01050`, `hs_tb_01060`, `hs_tb_01160`, `hs_tb_01170`, `hs_tb_01175`, `faces` |
| fechamento.js | `hs_tb_01050`, `hs_tb_01100`, `hs_tb_01121`, `hs_tb_01170`, `hs_tb_01171`, `hs_tb_01322`, `hs_tb_01323`, `hs_tb_01900`, `hs_tb_01981` (+ `doc_documentos_api` / `doc_assinaturas_api` via documentos.js) |
| rotinas.js | `hs_tb_01050`, `hs_tb_01060`, `hs_tb_01100`, `hs_tb_01170`, `hs_tb_01171`, `hs_tb_01175`, `hs_tb_01180`, `hs_tb_01310`, `hs_tb_01311`, `hs_tb_01320`, `hs_tb_01321`, `hs_tb_01322`, `hs_tb_01323`, `hs_tb_01370`, `hs_tb_01371`, `hs_tb_01372`, `hs_tb_01900`, `hs_tb_01981`, `hs_tb_01982`, `loc_batidas_api` |
| epi.js | Cliente: `epi_almox_api`, `epi_material_api`, `epi_perfil_api`, `epi_perfil_material_api`, `epi_perfil_cargo_api`, `epi_estoque_api`, `epi_motivo_api`, `epi_mov_api`, `epi_mov_item_api`, `epi_transacao_api`, `epi_param_api`, `epi_gestor_api`, `epi_inventario_api`, `epi_inventario_item_api`, `hs_tb_01050`, `hs_tb_01160`, `hs_tb_01170`, `hs_tb_01175`, `faces`. Master: `epi_caepi_api`, `usuarios_api` (temporária: `epi_caepi_tmp`) |
| fiscal.js | `hs_tb_01050`, `hs_tb_01170`, `hs_tb_01175`, `hs_tb_01310`, `hs_tb_01311`, `afd_repp_api`, `afd_config_api` |
| dashboard.js | `hs_tb_01100`, `hs_tb_01170`, `hs_tb_01320`, `hs_tb_01340` |
| coletivo.js | `hs_tb_01060`, `hs_tb_01100`, `hs_tb_01170`, `hs_tb_01310`, `hs_tb_01320` |
| calendarios.js | `hs_tb_01020`, `hs_tb_01130`, `hs_tb_01131`, `hs_tb_01170`, `hs_tb_01981`, `cad_feriados_base` |
| locais.js | `cerca_pessoas_api`, `loc_batidas_api`, `hs_tb_01050`, `hs_tb_01060`, `hs_tb_01170`, `hs_tb_01310`, `doc_documentos_api`, `doc_assinaturas_api` |
| eventos.js | `hs_tb_01100`, `hs_tb_01101`, `hs_tb_01102`, `hs_tb_01120`, `hs_tb_01191`, `hs_tb_01340` |
| mensagens.js | `msg_pessoas_api`, `hs_tb_01170`, `hs_tb_01175` |

Rotinas (procedures/funções) do banco chamadas pela API: `calculo_001`, `calculo_002`, `calculo_005`, `calculo_006`, `calculo_008`, `calculo_010`, `apontamento_calculo`, `retorna_programacao_abono`, `salva_programacao_abonos`, `exclui_programacao_abono`, `prc_aej_arquivo`, `dt_retorna_banco_horas_sintetico`, `relatorio_espelho_ponto_retorna_funcionarios`, `relatorio_espelho_ponto_retorna_resumo`, `relatorio_espelho_ponto_retorna_justificativas`, `relatorio_espelho_ponto_retorna_bancohoras`, `relatorio_fechamento`, `relatorio_001`, `relatorio_totalizador_valores` (detalhes nos capítulos de cada módulo).

## Apêndice B — Jobs automáticos

| Job | Onde | Periodicidade | O que faz |
|---|---|---|---|
| Limpeza de sessões (`limparSessoes`) | server.js | 5 s após subir e depois a cada 60 min (`CLEANUP_MS`) | Apaga de `sessoes_api` as sessões com refresh vencido e as inativas sem uso há mais de 7 dias |
| Atualização da base CAEPI (`autoCaepi`) | routes/epi.js | 60 s após carregar o módulo e depois a cada 6 h; só baixa de fato se a base estiver vazia ou a última atualização tiver **mais de 20 h** | Baixa o arquivo oficial de CAs (Ministério do Trabalho), carrega numa tabela temporária e regrava `epi_caepi_api` numa transação; mantém a base anterior se vierem menos de 1000 CAs; nunca roda duas atualizações ao mesmo tempo |
| Preparação na subida (`garantirTabelas`) | server.js | Uma vez, ao iniciar | Cria as tabelas do schema master que faltarem e garante o usuário `admin` como master |

Processos em segundo plano **disparados por rotas** (não agendados; estado guardado em memória, consultado por rotas de "job"):

- Criação de base nova — `routes/bases.js` (capítulo 4).
- Fechamento e fechamento automático (este disparado no login, no máximo 1 vez a cada 4 h por base) — `routes/fechamento.js` (capítulo 11).
- Recálculo, importação de AFD e limpeza — `routes/rotinas.js`, consultados em `GET /api/routines/job/:id`, no máximo um job por base (capítulo 12).

