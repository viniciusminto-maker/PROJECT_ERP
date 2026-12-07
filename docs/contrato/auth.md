# Contrato: Autenticação, MFA e saúde (grupo ACESSO, ml-7 etapa 2)

Módulo no padrão novo (ADR-004). As regras gerais (formato de erro, 400/401/403/404/409/422/500, autenticação por
`Bearer`/cookie/`Device`) estão em [calendars.md](calendars.md#regras-gerais-do-contrato-novo-valem-para-todo-módulo-migrado).

Código: `controllers/AuthController`, `controllers/HealthController`, `services/auth/{AuthService,MfaService,
PasswordService,SessionService,LoginAttemptsService}`, `services/health/{HealthService,HealthProblems}`,
`dao/auth/{SessionsDAO,TenantDirectoryDAO,LoginAttemptsDAO,ScopeDAO}`, `dao/users/UsersDAO`,
`dao/security/PasswordHistoryDAO`, `dtos/auth/*`, `security/{SecurityConfiguration,SessionAuthenticationFilter,
ClientRequest,SessionCookie}`.

## Segurança (o que mudou por baixo)

- Sessões, aparelhos e credencial do almoxarifado são lidos pelo `SessionService` (jOOQ, mesmas tabelas `sessoes_api`,
  `dispositivos_api`, `almox_cred_api`, `usuarios_api`, `usuarios_empresas_api`): **nenhum token muda**, ninguém precisa
  entrar de novo nem parear o aparelho.
- Rotas públicas (sem credencial; o filtro nem lê token): `POST /api/auth/login`, `/refresh`, `/logout`, `GET /api/health`,
  `/api/version` (`@Secured(ROLE_ANONYMOUS)`).
- Sessão com **MFA pendente** (master sem autenticador com `MFA_MASTER=1`) recebe só `ROLE_AUTH_MFA_PENDING`: alcança
  `GET /api/auth/me`, `GET /api/auth/mfa`, `POST /api/auth/mfa/start`, `/mfa/activate`; o resto responde
  **403 `MFA_REQUIRED`** (mesma mensagem de antes).
- Sessão com **senha vencida/provisória** recebe só `ROLE_AUTH_PASSWORD_PENDING`: além das de cima, `POST
  /api/auth/changePassword`; o resto responde **403 `PASSWORD_EXPIRED`** (mesma mensagem).
- Aparelho (`Device`) só alcança `GET /api/auth/me` e as rotas de aparelho; a credencial do almoxarifado (`X-Almox`) agora é
  **só** `ROLE_WAREHOUSE` (não é mais "aparelho" para as rotas de aparelho, como já era no `authMW`).
- O bloqueio de login (5 por IP+usuário, 30 por IP, 10 por usuário, 15 min) continua em `login_attempts_api`.
- O `Auth.authMW` ficou só para as rotas legadas dos outros grupos, lendo as sessões pelo mesmo `SessionService`; os
  caminhos livres de MFA/senha (`MFA_FREE_PATHS`/`PASSWORD_FREE_PATHS`) saíram (todas as rotas `/api/auth` são novas).

Papéis: `ROLE_ANONYMOUS` (públicas), `ROLE_USER` (usuário do painel), `ROLE_MASTER`, `ROLE_DEVICE`,
`ROLE_AUTH_MFA_PENDING`, `ROLE_AUTH_PASSWORD_PENDING` (`utils/Roles`).

## Rotas

| Método | Rota antiga | Rota nova | Papel | Status novo |
|---|---|---|---|---|
| POST | `/api/auth/login` | igual | público | 200 |
| POST | `/api/auth/refresh` | igual | público | 200 |
| POST | `/api/auth/logout` | igual | público | **204** (era 200 `{ok:true}`) |
| GET | `/api/auth/me` | igual | usuário, aparelho, sessões pendentes | 200 |
| POST | `/api/auth/tenant` | **`/api/auth/switchTenant`** | `ROLE_MASTER` | 200 |
| POST | `/api/auth/password` | **`/api/auth/changePassword`** | usuário, senha pendente | 200 |
| GET | `/api/auth/mfa` | igual | usuário, sessões pendentes | 200 |
| POST | `/api/auth/mfa/start` | igual | usuário, sessões pendentes | 200 |
| POST | `/api/auth/mfa/activate` | igual | usuário, sessões pendentes | 200 |
| POST | `/api/auth/mfa/disable` | igual | `ROLE_USER` | 200 |
| GET | `/api/health` | igual | público | 200 / 500 |
| GET | `/api/version` | igual | público | 200 |

`POST /api/users/:id/mfa-disable` (o master desliga o MFA de outro) foi para [users.md](users.md).

## Cabeçalho do painel

| Antes | Agora |
|---|---|
| `X-Cliente: painel` (login/refresh com cookies HttpOnly) | **`X-Client: panel`** |
| cookies `projecterp_s`, `projecterp_r`, `projecterp_csrf` e o `X-CSRF` | iguais |

## Campos

### POST login (corpo)

| Antes | Agora | Validação |
|---|---|---|
| `usuario` | `username` | obrigatório (400 `CREDENTIALS_REQUIRED` "usuário e senha obrigatórios") |
| `senha` | `password` | obrigatório (idem) |
| `codigo` | `code` | com o MFA ligado |
| `tenantHint` | `tenantHint` | só o master troca de base pelo login |

### POST login / POST switchTenant (resposta)

| Antes | Agora |
|---|---|
| `{ ok, token, refreshToken, expiraEm, tenant, nomeEmpresa, usuario, master, senhaVencida }` | `{ token, refreshToken, expiresIn, tenant, companyName, username, master, passwordExpired }` |
| painel: sem `token`/`refreshToken` (vão nos cookies) | igual (os dois campos ficam ausentes) |
| `expiraEm` (ms) | `expiresIn` (ms) |

Erros do login:

| Antes | Agora |
|---|---|
| 400 "usuário e senha obrigatórios" | 400 `CREDENTIALS_REQUIRED` (mesma mensagem) |
| 429 "Muitas tentativas erradas. Tente de novo em N minuto(s)." | 429 `TOO_MANY_ATTEMPTS` (mesma) |
| 401 "usuário ou senha inválidos" | 401 `INVALID_CREDENTIALS` (mesma) |
| 401 `{ mfa: true, error: "Digite o código de 6 dígitos..." }` | 401 `MFA_CODE_REQUIRED` (mesma mensagem) |
| 401 `{ mfa: true, error: "Código do autenticador inválido." }` | 401 `MFA_CODE_INVALID` (mesma) |
| 500 "base do usuário não está configurada: X" | 500 `INTERNAL_ERROR` "Erro no servidor." (o detalhe vai para o log) |

### POST refresh

| Antes | Agora |
|---|---|
| corpo `{ refreshToken }` (vazio = cookie `projecterp_r`) | igual |
| `{ ok, token, refreshToken, expiraEm }` | `{ token, refreshToken, expiresIn }` (cookie: sem os tokens) |
| 400 "refreshToken obrigatório" | 400 `REFRESH_TOKEN_REQUIRED` |
| 401 "refresh inválido" (cookie: apaga os cookies) | 401 `REFRESH_INVALID` (igual, apaga os cookies) |

### GET me

| Antes | Agora |
|---|---|
| `tenant`, `nomeEmpresa`, `usuario` | `tenant`, `companyName`, `username` |
| `device`, `master`, `senhaVencida` | `device`, `master`, `passwordExpired` |
| `dispositivo` (nome do aparelho) | `deviceName` |
| `empresas` (null = todas) | `companyIds` (null = todas) |
| `gerirUsuarios` | `manageUsers` |
| `basePublica` (aparelho) | `publicBaseUrl` (aparelho; null quando não há https) |
| `bases` `[{id,label}]` (master) | `tenants` `[{id,label}]` (master; ausente para os outros) |

### POST switchTenant (corpo)

| Antes | Agora |
|---|---|
| `tenant` | `tenant` |
| 403 "Somente o usuário master pode trocar de base." | 403 `FORBIDDEN` "Sem permissão para esta operação." (papel) |
| 400 "Base não encontrada." | **404** `NOT_FOUND` (mesma mensagem) |

### POST changePassword

| Antes | Agora | Erros |
|---|---|---|
| `atual` | `currentPassword` | 422 "Senha atual incorreta." (conta no bloqueio `senha:`) |
| `nova` | `newPassword` | 422 regra da senha / "A nova senha é igual à atual." / senha padrão / "Essa senha já foi usada..." |
| `{ ok, mensagem }` | `{ message }` | 409 `PASSWORD_CHANGED` (alterada em outro lugar), 429 `TOO_MANY_ATTEMPTS` |

### MFA

| Rota | Antes | Agora |
|---|---|---|
| GET mfa | `{ ok, ativo, obrigatorio }` | `{ enabled, required }` |
| POST mfa/start | corpo `senha` → `{ ok, segredo, uri }` | `password` → `{ secret, uri }` |
| POST mfa/activate | corpo `codigo` → `{ ok, mensagem }` | `code` → `{ message }` |
| POST mfa/disable | corpo `senha`, `codigo` → `{ ok, mensagem }` | `password`, `code` → `{ message }` |
| erros | 400 (já ligado, senha incorreta, "Comece o cadastro de novo.", código inválido, "não está ligado") | **422** `BUSINESS_RULE` (mesmas mensagens) |
| | 403 "O autenticador é obrigatório para o usuário master." | 403 `MFA_MANDATORY` (mesma) |
| | 401 "sessão expirada" (usuário sumiu) | 401 `SESSION_EXPIRED` |
| | aparelho: 403 "Somente pelo login do site." | aparelho: 403 `DEVICE_ROUTE_FORBIDDEN` |

### Saúde

| Rota | Antes | Agora |
|---|---|---|
| GET health | `{ ok: true, t, degradado? }` / 500 `{ ok:false, error:"banco indisponível" }` | `{ status: "ok", timestamp, degraded }` / 500 `DATABASE_UNAVAILABLE` "banco indisponível" |
| GET version | `{ ok, api: "1.0.0", ts }` | `{ api: "1.0.0", timestamp }` |

## Banco

Sem mudança de tabela. `sessoes_api`, `usuarios_api`, `usuarios_empresas_api`, `dispositivos_api`, `almox_cred_api`,
`senhas_hist_api`, `login_attempts_api` (master) por jOOQ.

## O que muda para quem consome

- Painel (etapa 3): `web/src/service/api.ts`, `hooks/useSession.tsx`, `model/user.ts`, `components/account/Account.tsx`,
  `components/home/Home.tsx` (login, refresh, me, troca de base, troca de senha, MFA, `X-Client: panel`).
- App (etapa 3): `mobile/api/panel.ts`, `context/AppContext.tsx`, `context/appActions.ts`, `hooks/useAppSync.ts`
  (`/api/auth/me` do aparelho: `deviceName`, `companyIds`, `publicBaseUrl`; login de administrador: `username`/`password`).
- Servidor: o vigia (`projecterp-alerta.sh`) lê `degraded` em vez de `degradado`.
- `tools/teste`: casos 01, 02, 06, 13, 15, 16, 17 e o `ambiente.js` no contrato novo; `tools/teste-senhas.js` também.
