# Contrato: Planilhas de cadastro (Configurações › Planilhas)

Formato e regras gerais: [calendars.md](calendars.md). Código: `controllers/SpreadsheetsController`,
`services/spreadsheets/` (`SpreadsheetsService` com os passos decodificar → ler → conferir/gravar → resumir;
`SpreadsheetCatalog` com a ordem da tela; `SpreadsheetFiles` para o .xlsx e o CSV; `SheetBridge` para falar com os
services; `sheets/*` com um arquivo por cadastro), `dtos/spreadsheets/SpreadsheetDTO`.

**O que mudou por dentro:** a importação e a exportação **não chamam mais a própria API por HTTP**. Cada cadastro chama o
service do módulo (o mesmo que a rota do cadastro chama), com as credenciais de quem importa: mesmo escopo de empresa,
mesma validação Jakarta do corpo (o `SheetBridge` valida o DTO como a rota valida), mesmas regras e mensagens. Cada linha
gravada entra no log de alterações como a rota do mesmo cadastro (módulo, ação e "o que mudou"), pelo
`ChangeLogWriter.around`. As rotas usadas só para esse registro ficam numa tabela única (`SheetRoutes`) que o
`RouteTablesTest` confere com as rotas registradas.

Papéis: `ROLE_SPREADSHEETS_READ` (lista, modelo, exportação) e `ROLE_SPREADSHEETS_WRITE` (importação), que todo usuário do
painel tem. Além deles, cada cadastro exige o papel do próprio módulo (ex.: `ROLE_REGISTRATIONS_WRITE` para importar
empresas, `ROLE_PPE_WRITE` para materiais, `ROLE_USERS_MANAGE` para exportar usuários); sem ele, 403 `FORBIDDEN`.
Aparelho não alcança (403 `DEVICE_ROUTE_FORBIDDEN`). O cadastro "users" só aparece e só abre para o master.

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/spreadsheets` | igual | `ROLE_SPREADSHEETS_READ` |
| GET | `/api/spreadsheets/:chave/:tipo(molde\|exportar)` | `/api/spreadsheets/{key}/{type:template\|export}` | `ROLE_SPREADSHEETS_READ` + leitura do cadastro |
| POST | `/api/spreadsheets/:chave/import` | `/api/spreadsheets/{key}/import` | `ROLE_SPREADSHEETS_WRITE` + escrita do cadastro |

### Chaves dos cadastros (valor do caminho)

| Antes | Agora | Importa |
|---|---|---|
| `empresas` | `companies` | sim |
| `departamentos` | `departments` | sim (só inclui) |
| `centroscusto` | `costCenters` | sim (só inclui) |
| `cargos` | `jobTitles` | sim (só inclui) |
| `localizacoes` | `locations` | sim (só inclui) |
| `tol-atrasos` | `lateTolerances` | sim |
| `tol-hextra` | `overtimeTolerances` | sim |
| `horarios` | `schedules` | sim |
| `escalas` | `rosters` | sim |
| `parametros` | `parameters` | sim (só cria, pelo modo simples) |
| `eventos` | `events` | sim |
| `just-marcacao` | `punchJustifications` | sim |
| `just-abono` | `allowanceJustifications` | sim |
| `calendarios` | `calendars` | sim (uma linha por feriado) |
| `horas-aula` | `classHours` | sim |
| `pessoas` | `persons` | sim |
| `cercas` | `geofences` | sim |
| `epi-materiais` | `ppeMaterials` | sim |
| `epi-almox` | `ppeWarehouses` | sim |
| `epi-perfis` | `ppeProfiles` | sim (uma linha por material) |
| `epi-motivos` | `ppeReasons` | não (só exportação) |
| `usuarios` | `users` | não (só exportação, master) |

Valores do tipo: `molde` → `template`, `exportar` → `export`. Os nomes dos arquivos continuam `modelo-<key>.xlsx` e
`cadastro-<key>.xlsx` (com a chave nova).

## O arquivo (.xlsx e CSV)

**Não muda para quem preenche**: aba "Dados" com os mesmos títulos de coluna em português (obrigatória com " *"), aba
"Instruções", células como texto (zeros à esquerda ficam), CSV com `;` ou `,` em UTF-8 (com ou sem BOM) ou ANSI, até 5.000
linhas e 15 MB. Uma planilha exportada pela versão anterior importa igual, porque os títulos são os mesmos.

Muda só o nome interno de cada coluna (que também era aceito como título alternativo): agora é o nome do campo do
contrato do módulo, em inglês. Ex.: Crachá `cracha` → `badge`, Admissão `admissao` → `admissionDate`, Empresa (código)
`empresa` → `companyCode`, Seg entrada `d1start` → `day1Start`, Entrada (min) `mne` → `entryMinutes`, Material (código)
`material` (igual), Cargos (códigos) `cargos` → `jobTitles`. Quem usa os títulos (o painel e as planilhas) não percebe.

## Campos

### GET lista

| Antes | Agora |
|---|---|
| `{ ok, items: [...] }` | `[ ... ]` |
| `chave` | `key` |
| `titulo` | `title` |
| `grupo` | `group` |
| `sobre` | `about` |
| `importa` | `imports` |
| `colunas[].titulo` | `columns[].title` |
| `colunas[].obrigatoria` | `columns[].required` |

### GET modelo / exportação

Resposta igual: o .xlsx (`application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`), `Content-Disposition:
attachment`, `Cache-Control: private, no-store`. Cadastro inexistente (ou "users" para quem não é master): 400 →
**404** `NOT_FOUND` "Cadastro não encontrado.". Tipo fora de `template|export`: 404 `NOT_FOUND`.

### POST import (corpo)

| Antes | Agora | Validação |
|---|---|---|
| `arquivo` | `file` | base64 do .xlsx ou .csv (prefixo `data:...;base64,` aceito); vazio: 400 "Escolha a planilha (.xlsx ou .csv)."; inválido: 400 "Arquivo inválido."; acima de 15 MB: 400 |
| `conferir` | `checkOnly` | `true` = só mostra o que faria |

### POST import (resposta)

| Antes (conferir) | Antes (importar) | Agora (os dois) |
|---|---|---|
| `{ ok, conferir: true, ... }` | `{ ok, ... }` | `{ checkOnly, rows, created, updated, errors, total, message }` |
| `linhas[].linha` | `linhas[].linha` | `rows[].row` (número da linha no Excel) |
| `linhas[].chave` | `linhas[].chave` | `rows[].key` |
| `linhas[].acao`: `criar`\|`alterar`\|`erro` | `linhas[].acao`: `criado`\|`alterado`\|`alterado (horário trocado a partir de hoje)`\|`sem alteração: <motivo>`\|`erro` | `rows[].action`: `create`\|`update`\|`error` (conferir) ou `created`\|`updated`\|`unchanged`\|`error` (importar) |
| `linhas[].erro` | `linhas[].erro` | `rows[].message`: o erro, o motivo de `unchanged` ("já cadastrado", "já cadastrada", "parâmetro já existe (ajuste pela tela)") ou o detalhe de `updated` ("horário trocado a partir de hoje"); ausente quando não há |
| `criar` | `criados` | `created` (no conferir: quantos seriam criados) |
| `alterar` | `alterados` | `updated` (no conferir: quantos seriam alterados) |
| `erros` | `erros` | `errors` |
| `total` | `total` | `total` |
| — | `mensagem` | `message` (só ao importar: "Empresas: 1 criado(s), 2 alterado(s), 1 com erro.") |

Regras iguais: linha com erro não para as outras; no conferir, coluna obrigatória vazia só é erro para o que é novo e
chave repetida na planilha é erro (menos nos cadastros de várias linhas por registro: calendários, perfis de EPI e cerca
virtual). A mensagem de erro de uma linha é a do service do módulo (a mesma da tela). Um erro inesperado numa linha mostra
"Erro no servidor." (antes "Erro: <detalhe interno>"; o detalhe vai só para o log).

### Erros da importação inteira

| Situação | Antes | Agora |
|---|---|---|
| títulos de outro cadastro, colunas obrigatórias faltando (.xlsx), planilha vazia, mais de 5.000 linhas, arquivo ilegível | 400 `{ ok:false, error }` | **400** `code: INVALID_SPREADSHEET`, mesma `message` |
| cadastro só de exportação | 400 | **400** `INVALID_SPREADSHEET` "\"EPI · Motivos\" é só para exportar." |
| cadastro inexistente | 400 | **404** `NOT_FOUND` |
| sem o papel do cadastro | — (a rota interna recusava a linha) | **403** `FORBIDDEN` |
| erro inesperado | 500 "Erro: ..." | 500 `INTERNAL_ERROR` "Erro no servidor." |

## O que muda para quem consome

- Painel: `web/src/components/spreadsheets/Spreadsheets.tsx` já usa o contrato novo (`utils/spreadsheets/rows.ts`).
- `tools/teste`: `casos/12-planilhas.js` usa o contrato novo e as listas de `/api/lookups` no contrato de pessoas
  (`companies`, `departments`... com `code`) — era isso que fazia o caso falhar no CI ("a cópia precisa de empresa,
  departamento, centro, cargo, horário e parâmetro").
- Log de alterações: a importação continua gravando uma linha por registro alterado (módulo do cadastro) e uma linha da
  própria importação (`API_PLANILHAS`, ação `IMPORTAR`, o corpo sem o arquivo).
