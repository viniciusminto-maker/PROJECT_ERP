# Contrato: Importação do Saturno (cadastro)

Módulo migrado na ml-7 etapa 2 (ADR-004), no formato de [calendars.md](calendars.md) (as regras gerais do contrato
novo valem aqui: sucesso com o DTO direto, erros `{ status, message, code, errors|details }`).

Código: `controllers/ImportController`, `services/imports/ImportService` e `RegistrationImporter`,
`dao/imports/SaturnoDAO` (SQL Server) e `ImportDAO` (base de destino, jOOQ), `dtos/imports/*`.

## O que mudou por dentro

- **O Saturno é lido em Java** com o driver oficial `com.microsoft.sqlserver:mssql-jdbc` (versão do parent do Spring
  Boot). O `importacao/saturno.py` **não é mais chamado por estas rotas** (nem o Python, nem o `ProcessRunner.runSaturno`,
  que foi apagado). O `.py` continua no repositório só porque a criação de base com importação completa
  (`POST /api/admin/tenants` com `origem`, passo `exportar`, módulo de bases) ainda o usa até aquele módulo ser migrado.
- Mesmas regras de conexão do `.py`: sempre cifrada; certificado próprio aceito só na mesma máquina (`localhost`,
  `127.0.0.1`, `::1`, `(local)`, `.`); outra máquina exige certificado válido ou o certificado fixado em `SATURNO_CERT`
  (`encrypt=strict` + `serverCertificate`); `ApplicationIntent=ReadOnly`; login que pode gravar ou é sysadmin é
  recusado. Cada valor vai por um *setter* do driver (nada de montar string de conexão com o que veio do pedido).
- O jOOQ da edição aberta não tem dialeto SQL Server: as poucas consultas fixas e sem parâmetro do lado do Saturno
  (`sys.databases`, `sys.tables`, permissões e os `SELECT *` das tabelas do cadastro) ficam **só** no `SaturnoDAO`.
  A base de destino é toda em jOOQ (`ImportDAO`).
- A base de destino é **escolhida pelo master** (não é a da sessão): o `ImportDAO` abre um contexto jOOQ no pool e no
  schema daquela base (só bases cadastradas em `tenants_api`/fixas) e roda a importação **numa transação só** desse pool:
  simular faz tudo e desfaz; erro não deixa nada gravado (igual a antes).
- `importRegistration` (antes um método de ~235 linhas com um `Inserter` interno) virou passos com nome:
  validar padrões → ler a estrutura da base → empresas → departamentos/centros/cargos → horários → funcionários
  (e documentos) → contar. Sem `Js`/`Map` na borda.

### Configuração (variáveis de ambiente)

| Variável | Antes | Agora |
|---|---|---|
| `SATURNO_SERVER` | lida pelo Python (padrão `localhost`) | `projecterp.integrations.saturno-server` (padrão `localhost`); o servidor da tela tem precedência |
| `SATURNO_USER` / `SATURNO_PASSWORD` | Python (Linux) | iguais (`ApiProperties.integrations`); sem usuário = autenticação integrada do Windows |
| `SATURNO_CERT` | Python (ODBC 18) | igual (arquivo `.cer`/`.pem`) |
| `SATURNO_PERMITIR_ESCRITA=1` | Python | `SATURNO_ALLOW_WRITE=1` (o nome antigo continua aceito como apelido) — só teste local |
| `SATURNO_DRIVER`, `PYTHON` | escolha do ODBC/Python | não se aplicam mais a estas rotas |

## Regras gerais

Só o usuário **master** (`ROLE_MASTER`) e só na **porta de administração** (`ADMIN_PORT`, como antes: na porta normal
a rota responde 404). Aparelho não alcança (403 `DEVICE_ROUTE_FORBIDDEN`).

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/admin/import/sources?servidor=` | `/api/admin/import/sources?server=` | `ROLE_MASTER` |
| GET | `/api/admin/import/:base/defaults` | `/api/admin/import/{tenant}/defaults` | `ROLE_MASTER` |
| POST | `/api/admin/import/registration` | igual | `ROLE_MASTER` |

O total de rotas não muda (314 no `exec:java@routes`).

## Campos

### GET sources

| Antes | Agora |
|---|---|
| parâmetro `servidor` | `server` (vazio = `SATURNO_SERVER`) |
| `{ ok, bancos: [...] }` | `[ ... ]` |
| `bancos[].nome` | `name` |
| `bancos[].tabelas` | `tableCount` (só bancos com 50 ou mais tabelas `HS_TB_*`) |
| `bancos[].funcionarios` | `employeeCount` (ativos) |

### GET defaults

| Antes | Agora |
|---|---|
| `{ ok, parametros, horarios }` | `{ parameters, schedules }` |
| `parametros[].{codigo,descricao}` | `parameters[].{code,description}` |
| `horarios[].{codigo,descricao}` | `schedules[].{code,description}` |

### POST registration (corpo)

| Antes | Agora | Validação |
|---|---|---|
| `origem` | `origin` | obrigatório, `^[A-Za-z0-9_-]{1,100}$` (400 "Escolha o banco do Saturno (origem).") |
| `base` | `tenant` | base cadastrada (422 "Escolha a base de destino.") |
| `simular` | `simulate` | só `false` grava de verdade (ausente = simula, como antes) |
| `servidor` | `server` | servidor, servidor\instância ou servidor,porta (400 "Nome de servidor inválido.") |
| `parametro` | `parameterCode` | código de um parâmetro não excluído (422 "Escolha o parâmetro padrão.") |
| `horario` | `scheduleCode` | código de um horário não excluído (422 "Escolha o horário padrão.") |

### POST registration (resposta)

| Antes | Agora |
|---|---|
| `ok`, `simulado` | `simulated` |
| `empresas.{novas,existentes}` | `companies.{created,existing}` |
| `departamentos.{novos,existentes}` | `departments.{created,existing}` |
| `centros.{novos,existentes}` | `costCenters.{created,existing}` |
| `cargos.{novos,existentes}` | `jobs.{created,existing}` |
| `horarios.{novos,existentes}` | `schedules.{created,existing}` |
| `funcionarios.{importados,pulados,motivos}` | `employees.{imported,skipped,reasons}` (até 50 motivos, mesmo texto: "NOME (crachá N): crachá já existe" / "CPF já cadastrado") |

As regras de casamento não mudaram: empresa pelo CNPJ (sem CNPJ, pela razão social; código já usado ganha o próximo
livre), departamento/centro/cargo pela descrição (e empresa, quando a tabela tem), horário pelo código, funcionário
pulado pelo crachá ou pelo CPF ativo (exceto duplo vínculo); referência inexistente vira `null` (a do usuário do
Saturno vira o primeiro usuário); colunas copiadas por nome, só as que existem no destino, sem a identidade.

## Status (mudanças anotadas)

| Situação | Antes | Agora |
|---|---|---|
| servidor inválido (formato da tela) | 400 | **400** `INVALID_FIELDS` (`errors.server`) |
| servidor inválido (regra do driver: instância/porta) | 500 | **422** `BUSINESS_RULE` (mesma mensagem) |
| origem inválida | 400 | **400** `INVALID_FIELDS` (`errors.origin`) |
| base de destino inexistente (POST) | 400 | **422** |
| parâmetro/horário padrão inexistente | 400 | **422** |
| base inexistente (GET defaults) | 404 | **404** `NOT_FOUND` |
| outra importação rodando | 409 | **409** `IMPORT_RUNNING` |
| login do SQL Server pode gravar / certificado não confiável / `SATURNO_CERT` não encontrado | 500 | **422** (mesmas mensagens) |
| falha do SQL Server (conexão, consulta) | 500 "SQL Server: ..." / "Leitura do Saturno falhou: ..." | **502** `SATURNO_ERROR` "SQL Server: <mensagem do driver, até 300 letras>" |
| usuário que não é master | 403 "Somente o usuário master pode fazer isso." | **403** `FORBIDDEN` "Sem permissão para esta operação." |
| erro inesperado | 500 com o texto da exceção | **500** `INTERNAL_ERROR` "Erro no servidor." |

## O que muda para quem consome

- Painel: `web/src/components/tenants/useOrigins.ts` (`server`), `useImportSaturno.tsx` (`{tenant}/defaults`, corpo e
  resposta novos) passam ao contrato novo na etapa 3. **Até lá a tela de importação desta branch não lê o contrato novo.**
- `tools/teste`: nenhum caso chamava estas rotas (elas exigem SQL Server). `teste_saturno.py` continua valendo para o
  `saturno.py exportar` da criação de base.
- Windows sem `SATURNO_USER`: a autenticação integrada do mssql-jdbc precisa da DLL `mssql-jdbc_auth` no
  `java.library.path` (antes o ODBC do Windows fazia isso). Em produção (Ubuntu) usa-se `SATURNO_USER`/`SATURNO_PASSWORD`.
