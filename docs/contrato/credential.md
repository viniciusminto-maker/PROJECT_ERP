# Contrato: Credencial do colaborador (grupo ACESSO, ml-7 etapa 2)

Regras gerais do contrato novo: [calendars.md](calendars.md#regras-gerais-do-contrato-novo-valem-para-todo-módulo-migrado).

Código: `controllers/CredentialController`, `services/credential/CredentialService`, `dao/credential/FacesDAO`,
`dtos/credential/*`.

Só o aparelho pareado (`ROLE_DEVICE`; a credencial do almoxarifado e o painel não): 403 `FORBIDDEN` para usuário do painel
(antes: "Só o aparelho de ponto pede a credencial do colaborador."). A rota está em `SecurityConfiguration.DEVICE_ROUTES`.
O escopo por empresa do aparelho (antes no `Auth.scope`) é conferido no service: colaborador de outra empresa = 403
`COMPANY_FORBIDDEN` "Seu usuário não tem acesso a este colaborador (é de outra empresa).".

A credencial em si (formato, HMAC, 10 minutos, presa ao aparelho, à base e aos vínculos) e o cabeçalho `X-Colaborador`
**não mudam**.

## Rota

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| POST | `/api/app/credential` | igual | `ROLE_DEVICE` |

## Campos

| Antes | Agora | Validação |
|---|---|---|
| `pk` | `employeeId` | inteiro; ausente/0: 403 `CREDENTIAL_REJECTED` "Colaborador não informado." |
| `pessoas` | `linkedEmployeeIds` | outros vínculos da mesma pessoa (mesmo CPF), até 20 |
| `descritor` (128 números) | `faceDescriptor` | outro tamanho: 403 "Leitura do rosto inválida." |
| `{ ok, credencial, expira, pks }` | `{ credential, expiresAt, employeeIds }` (`expiresAt` em ms) | |
| 403 (rosto não confere, sem rosto cadastrado) | 403 `CREDENTIAL_REJECTED` (mesmas mensagens) | |
| 500 com a mensagem interna | 500 `INTERNAL_ERROR` "Erro no servidor." | |

## Banco

`faces` (descritores) e `hs_tb_01175`/`hs_tb_01170` (vínculos pelo CPF: os 11 últimos dígitos, CPF falso com todos os dígitos
iguais não liga ninguém, vínculo desligado/excluído fica de fora) por jOOQ; a comparação do CPF é em Java (`CpfUtils`).

## O que muda para quem consome

- App (etapa 3): `mobile/hooks/useAppSync.ts`/`context/appActions.ts` (pedido da credencial depois do reconhecimento).
- `tools/teste`: `rodar.js` (ajudante `colaborador`) e o caso 18 no contrato novo.
