# Contrato: Fiscal (Portaria MTP 671/2021 — REPs, AEJ, AFD, ARP do REP-P, comprovante)

Módulo migrado na ml-7 etapa 2 (ADR-004), no formato de [calendars.md](calendars.md). Código:
`controllers/FiscalController`, `services/fiscal/` (`FiscalService`, `ArpRecordService`, `ReceiptService`,
`SignatureService`), `dao/fiscal/` (`FiscalDAO`, `ArpDAO`), `dtos/fiscal/*`, `model/AfdLayout` (formatação do AFD,
CRC-16/KERMIT, SHA-256 latin1). `services/fiscal/ArpService` ficou **só** com `registerClock(Db, ...)` para o
`RoutinesService` ainda não migrado (importação de AFD); a versão nova é `ArpRecordService.registerClock(...)`.

## Regras gerais

- Papéis: `ROLE_FISCAL_READ` (listas e geração de arquivos) e `ROLE_FISCAL_WRITE` (salvar configuração), que todo usuário
  do painel tem (como o `AdminGuard.API` de antes). Aparelho não alcança (403 `DEVICE_ROUTE_FORBIDDEN`).
- Empresa no corpo (`empresa` → `companyId`) conferida contra as empresas do usuário: 403 `COMPANY_FORBIDDEN` (antes o
  `Auth.scope` respondia 403 igual).
- Regras de negócio que eram **400** (`FiscalService.ValidationError`) agora são **422** `BUSINESS_RULE` com a mesma
  mensagem; erro inesperado era 500 "Erro ao gerar o arquivo: <detalhe>", agora 500 "Erro no servidor." (detalhe só no log).
- Arquivos assinados (CAdES destacado `.p7s`) quando o certificado ICP-Brasil está configurado (`CERT_PFX`,
  `CERT_PFX_PASSWORD_FILE`); sem ele o primeiro aviso diz que saiu sem assinatura (igual).

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/fiscal/reps` | igual | `ROLE_FISCAL_READ` |
| GET | `/api/fiscal/certificate` | igual | `ROLE_FISCAL_READ` |
| GET | `/api/fiscal/config` | igual | `ROLE_FISCAL_READ` |
| POST | `/api/fiscal/config` | igual | `ROLE_FISCAL_WRITE` |
| POST | `/api/fiscal/aej` | igual | `ROLE_FISCAL_READ` |
| POST | `/api/fiscal/afd` | igual | `ROLE_FISCAL_READ` |

Total de rotas inalterado (6). `reps` e `afd` continuam migrando uma vez as batidas antigas WEB/APK para a ARP do
estabelecimento (escrita, como antes).

## Campos

### GET reps

| Antes | Agora |
|---|---|
| `{ ok, items, config }` | `{ items, config }` |
| `items[].serie` | `serial` |
| `items[].tipo`: `repp` \| `repc` \| `rep1510` \| `antigo` | `type`: `repp` \| `repc` \| `rep1510` \| **`legacy`** |
| `empresa`, `nome` (REP-P) | `companyId`, `name` |
| `marcacoes`, `registros`, `nsr`, `primeira`, `ultima` | `punches`, `records`, `nsr`, `first`, `last` |
| `fabricante`, `modelo`, `tipoConfirmado` (relógio físico) | `manufacturer`, `model`, `typeConfirmed` |

### GET certificate

`{ ok, certificado:{configurado, titular, validade, vencido} }` → `{ configured, holder, validUntil, expired }`.

### GET/POST config

| Antes | Agora | Validação |
|---|---|---|
| `{ ok, inpi, cpf, local }` | `{ inpi, responsibleCpf, location }` | |
| corpo `inpi` | `inpi` | só dígitos, até 17 |
| corpo `cpf` | `responsibleCpf` | 11 dígitos ou vazio (422 "CPF do responsável deve ter 11 dígitos.") |
| corpo `local` | `location` | até 100 |
| usuário restrito a empresas: 400 | **422** "Somente administrador (sem restrição de empresa) altera a configuração do REP-P." | |

Quem salvou: o login real da sessão (`ds_alterado_por`).

### POST aej / afd (corpo)

| Antes | Agora |
|---|---|
| `ini`, `fim` (`aaaa-mm-dd`) | `start`, `end` (formato inválido: 400 `INVALID_JSON`; faltando: 422 "Informe a data inicial e a final.") |
| `empresa` | `companyId` (inexistente: 422 "Escolha a empresa.") |
| `pessoas[]` (AEJ) | `employeeIds[]` |
| `serie` (AFD; `RP` + documento = REP-P inteiro, sem período) | `serial` |
| `inpi` (AFD de série antiga) | `inpi` |

### POST aej / afd (resposta)

| Antes | Agora |
|---|---|
| `{ ok, nome, conteudo, avisos, registros, ... }` | `{ fileName, content, warnings, records, punches, firstNsr, lastNsr, ignored, fileBase64, signature, signatureFileName }` |
| `marcacoes`, `nsrIni`, `nsrFim` (AFD do REP-P) | `punches`, `firstNsr`, `lastNsr` |
| `ignoradas` (AFD reconstruído) | `ignored` |
| `arquivoBase64` (AFD em ISO-8859-1) | `fileBase64` (null no AEJ, que é salvo em UTF-8) |
| `assinatura`, `nomeAssinatura` | `signature`, `signatureFileName` |

### Comprovante

Itens do comprovante (art. 79), na resposta da batida (`receipt`), do sync do app (`receipts`) e de `GET /api/app/receipt`
(`data`), ver [clocking.md](clocking.md):

| Antes | Agora |
|---|---|
| `titulo`, `serie`, `nsr` | `title`, `serial`, `nsr` |
| `empregador.{nome,doc,cno}` | `employer.{name,doc,cno}` |
| `local` | `location` |
| `trabalhador.{nome,cpf}` | `worker.{name,doc}` (CPF formatado em `doc`; `cno` null) |
| `marcacao`, `gravacao` (`dd/mm/aaaa hh:mm:ss`) | `punchTime`, `recordedAt` |
| `inpi`, `hash`, `assinado` | `inpi`, `hash`, `signed` |

## Banco (sem mudança)

`afd_repp_api` (sem UPDATE/DELETE), `afd_config_api`, `reps_api`, `hs_tb_01311`, `hs_tb_01310`, `hs_tb_01050`,
`hs_tb_01170`, `hs_tb_01175` e a rotina `prc_aej_arquivo` (chamada numa transação sempre desfeita: cria tabelas
temporárias).

## O que muda para quem consome

- Painel: Configurações → AFD/AEJ (lista de REPs, certificado, configuração, geração) na etapa 3.
- `tools/teste`: `casos/02` e `07` no contrato novo; `ambiente.js` continua chamando `/api/fiscal/reps` (rota igual).
