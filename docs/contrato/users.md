# Contrato: Usuários, aparelhos e credencial do almoxarifado (grupo ACESSO, ml-7 etapa 2)

Regras gerais do contrato novo: [calendars.md](calendars.md#regras-gerais-do-contrato-novo-valem-para-todo-módulo-migrado).

Código: `controllers/UsersController`, `controllers/DevicesController` (as rotas `/api/devices` saíram do antigo
`UsersController`), `services/users/{UsersService,DevicesService,ApiAddressService}`, `services/auth/{MfaService,
PasswordService}`, `dao/users/{UsersDAO,DevicesDAO}`, `dao/security/PasswordHistoryDAO`, `dtos/users/*`, `dtos/devices/*`.

## Quem pode (igual a antes, agora por papel + regra no service)

- `ROLE_USERS_MANAGE` (master ou "gerir usuários"): listar, criar, alterar, senha provisória, desativar e reativar
  usuários; cadastrar, desativar, reativar e mostrar o QR de aparelho (revisão A1).
- `ROLE_DEVICES_READ` (todo usuário do painel): listar aparelhos.
- `ROLE_MASTER`: desligar o MFA de outro usuário.
- `ROLE_WAREHOUSE_CREDENTIAL_ISSUE` (todo usuário do painel; aparelho não): credencial do almoxarifado.
- No service (IDOR): quem não é master só mexe na própria base, nunca em administrador nem em outro gerente; o restrito a
  empresas só em gente/aparelho das empresas dele e só libera empresas que acessa. Alterar base, master ou empresas encerra
  as sessões do usuário alterado.
- Sem o papel: 403 `FORBIDDEN` "Sem permissão para esta operação." (antes: 403 com "Seu usuário não tem a permissão de
  gerir usuários..." / "Somente o usuário master pode fazer isso."). Aparelho: 403 `DEVICE_ROUTE_FORBIDDEN`.

## Rotas

| Método | Rota antiga | Rota nova | Papel | Status novo |
|---|---|---|---|---|
| GET | `/api/users` | igual | `ROLE_USERS_MANAGE` | 200 |
| POST | `/api/users` | igual | `ROLE_USERS_MANAGE` | **201** |
| PUT | `/api/users/:id` | `/api/users/{id}` | `ROLE_USERS_MANAGE` | 200 |
| POST | `/api/users/:id/new-password` | **`/api/users/{id}/newPassword`** | `ROLE_USERS_MANAGE` | 200 |
| DELETE | `/api/users/:id` | `/api/users/{id}` | `ROLE_USERS_MANAGE` | **204** |
| POST | `/api/users/:id/reactivate` | `/api/users/{id}/reactivate` | `ROLE_USERS_MANAGE` | 200 |
| POST | `/api/users/:id/mfa-disable` | **`/api/users/{id}/disableMfa`** | `ROLE_MASTER` | 200 |
| POST | `/api/app/warehouse/credential` | igual | `ROLE_WAREHOUSE_CREDENTIAL_ISSUE` | 200 |
| GET | `/api/devices` | igual | `ROLE_DEVICES_READ` | 200 |
| POST | `/api/devices` | igual | `ROLE_USERS_MANAGE` | **201** |
| DELETE | `/api/devices/:id` | `/api/devices/{id}` | `ROLE_USERS_MANAGE` | **204** |
| POST | `/api/devices/:id/reactivate` | `/api/devices/{id}/reactivate` | `ROLE_USERS_MANAGE` | 200 |
| POST | `/api/devices/:id/qr` | `/api/devices/{id}/qr` | `ROLE_USERS_MANAGE` | 200 |

## Campos

### GET /api/users

| Antes | Agora |
|---|---|
| `{ ok, items, bases, admin }` | `{ items, tenants, admin }` |
| `items[].PK_ID_USUARIO` | `items[].id` |
| `DS_LOGIN`, `DS_TENANT` | `login`, `tenant` |
| `CK_ATIVO`, `MASTER`, `GERIR` | `active`, `master`, `manageUsers` |
| `DT_CRIACAO`, `DT_ULTIMO_LOGIN` | `createdAt`, `lastLoginAt` (`aaaa-mm-ddThh:mm:ss`) |
| `EMPRESAS` | `companyIds` (empresas liberadas na base do usuário; vazio = todas) |
| `bases[].{id,label}` | `tenants[].{id,label}` |

### POST /api/users (corpo e resposta)

| Antes | Agora | Validação |
|---|---|---|
| `login` | `login` | 3 a 100: minúsculas, números, `.`, `-`, `_` (422); repetido: **409** `LOGIN_TAKEN` "Esse login já existe." |
| `tenant` | `tenant` | só o master escolhe; inexistente: 422 "Escolha a base do usuário." |
| `senha` | `password` | vazio = gerada (12); digitada segue a regra (422 `PasswordPolicy.RULE`) e não pode ser a padrão (422) |
| `master` | `master` | só o master (403 `ADMIN_ONLY`) |
| `gerirUsuarios` | `manageUsers` | só o master |
| `empresas` | `companyIds` | restrito: só as dele e ao menos uma (403 `COMPANY_REQUIRED` / `COMPANY_FORBIDDEN`) |
| `{ ok, id, login, senha, digitada, empresas }` | `{ id, login, password, typed, companyCount }` (`password` só quando gerada) | |

### PUT /api/users/{id}

| Antes | Agora |
|---|---|
| `tenant`, `master`, `gerirUsuarios`, `empresas` | `tenant`, `master`, `manageUsers`, `companyIds` (null = mantém tenant/master/manageUsers) |
| `{ ok, mensagem }` | `{ message }` (mesmos textos) |
| 404 "Usuário não encontrado." | 404 `NOT_FOUND` (igual) |
| 400 "Base inválida." / "O usuário admin é o master..." | **422** (mesmas mensagens) |
| 403 "Usuário de outra base." / administrador / gerente / "Usuário de empresa fora do seu acesso." | 403 `OTHER_TENANT` / `ADMIN_ONLY` / `COMPANY_FORBIDDEN` (mesmas mensagens) |

### POST /api/users/{id}/newPassword

| Antes | Agora |
|---|---|
| `senha`, `minhaSenha` | `password`, `myPassword` |
| `{ ok, senha, digitada }` | `{ password, typed }` (`password` só quando gerada pelo master) |
| 403 confirmação ("Confirme com a SUA senha..." / "Sua senha não confere.") | 403 `REAUTH_REQUIRED` / `REAUTH_FAILED` |
| 429 bloqueio da reautenticação | 429 `TOO_MANY_ATTEMPTS` |
| 400 "Digite a senha provisória do usuário..." / regra da senha | **422** (mesmas mensagens) |
| 404 "não encontrado" | 404 `NOT_FOUND` |

### DELETE /api/users/{id} e POST reactivate

| Antes | Agora |
|---|---|
| DELETE `{ ok: true }` | **204** sem corpo |
| 400 "O usuário admin (master) não pode ser desativado." / "Você não pode desativar o próprio usuário." | **422** (mesmas) |
| reactivate `{ ok, mensagem }` | `{ message }` |

### POST /api/users/{id}/disableMfa

`{ ok, mensagem }` → `{ message }`; 404 "Usuário não encontrado." igual; as sessões do usuário são encerradas.

### POST /api/app/warehouse/credential

| Antes | Agora |
|---|---|
| corpo `device` (token do aparelho) | `deviceToken` |
| `{ ok, cred, expira }` | `{ credential, expiresAt }` (30 dias) |
| 400 "Aparelho não reconhecido nesta base." | **422** (mesma) |
| aparelho: 403 "Entre com o login do site." | 403 `DEVICE_ROUTE_FORBIDDEN` |

### GET /api/devices

| Antes | Agora |
|---|---|
| `{ ok, items }` | array |
| `PK_ID_DISPOSITIVO`, `DS_NOME`, `DS_TENANT`, `DS_LOCAL` | `id`, `name`, `tenant`, `location` |
| `CK_ATIVO`, `DT_CRIACAO`, `DT_ULTIMO_USO` | `active`, `createdAt`, `lastUsedAt` |
| `EMPRESAS` (null = todas) | `companyIds` (vazio = todas) |

### POST /api/devices

| Antes | Agora | Validação |
|---|---|---|
| `nome` | `name` | obrigatório (422 "nome obrigatório"), até 100 |
| `tenant` | `tenant` | só o master escolhe; inválido 422 "base inválida" |
| `local` | `location` | até 100 |
| `empresas` | `companyIds` | restrito: vazio = as dele; fora = 403 `COMPANY_FORBIDDEN` "Empresa fora do seu acesso." |
| `{ ok, id, nome, tenant, local, qr }` | `{ id, name, tenant, location, qr }` | |
| `qr = { v, base, deviceToken }` | **igual** (é o conteúdo do QR que os aparelhos já leem) | |

### DELETE / reactivate / qr de aparelho

| Antes | Agora |
|---|---|
| DELETE `{ ok:true }` | **204** |
| reactivate `{ ok, mensagem }` | `{ message }`; base fora do ar: **422** (mesma mensagem) |
| qr `{ ok, qr }` | `{ qr }`; sem token cifrado: 409 `QR_UNAVAILABLE` (mesma mensagem) |
| fora do alcance: 404 "não encontrado" | 404 `NOT_FOUND` (igual) |

## Banco

Sem mudança: `usuarios_api`, `usuarios_empresas_api`, `senhas_hist_api`, `sessoes_api`, `dispositivos_api`,
`almox_cred_api` (master), por jOOQ (`UsersDAO`, `DevicesDAO`, `PasswordHistoryDAO`, `SessionsDAO`). O cadastro e a
alteração de usuário rodam numa transação só do master (`@Transactional(masterTransactionManager)`), sem o `BEGIN`/`COMMIT`
em texto.

## O que muda para quem consome

- Painel (etapa 3): `web/src/components/users/useUsers.ts`, `users/NewPassword.tsx`, `devices/Devices.tsx`,
  `tenants/NewUser.tsx`, `persons/PersonManagers.tsx` (MFA de outro usuário).
- App (etapa 3): `mobile/api/panel.ts` (credencial do almoxarifado: `deviceToken` → `credential`, `expiresAt`).
- Planilhas (Configurações → Planilhas, aba "usuarios"): já lê o contrato novo (`SpreadsheetsController`).
- `tools/teste`: casos 06, 13, 16 e 17 no contrato novo.
