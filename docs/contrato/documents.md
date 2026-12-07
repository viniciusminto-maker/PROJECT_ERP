# Contrato: Documentos (ml-7, etapa 2)

Documentos para os colaboradores assinarem: o painel publica (Word, PDF, imagem ou HTML), acompanha e baixa; o app de
ponto lista, abre e assina com a foto conferida pelo rosto. Segue as regras gerais de
[calendars.md](calendars.md) (sucesso = DTO direto, erros `{ status, message, code }`, 400 validação, 422 regra, 404 não
encontrado, `companyId` na URL conferido no filtro).

Código: `controllers/DocumentsController` (painel) e `AppDocumentsController` (app), `services/documents/`
(`DocumentsService`, `DocumentBatchService` (ZIP), `AppDocumentsService`, `DocumentConversionService`,
`DocumentRenderService`, `ClosingPublicationService` (publicação do fechamento)), `dao/documents/DocumentsDAO`,
`dtos/documents/*`, `enums/DocumentValues`, `utils/docx/DocxConverter` (Word → HTML com a biblioteca oficial
`org.zwobble.mammoth:mammoth` 1.13.0, BSD-2, no lugar da tradução `Mammoth.java`).

## Papéis e escopo

| Rotas | Papel | Quem |
|---|---|---|
| `/api/documents/**` leitura (GET, `POST /batch`) | `ROLE_DOCUMENTS_READ` | todo usuário do painel (como hoje) |
| `/api/documents/**` escrita | `ROLE_DOCUMENTS_WRITE` | todo usuário do painel (como hoje) |
| `/api/app/documents/**` | `ROLE_DEVICE` | só aparelho (`Authorization: Device`), com a credencial do colaborador (`X-Colaborador`) cobrindo o `personId` |

- Aparelho nas rotas do painel: 403 `DEVICE_ROUTE_FORBIDDEN` (como antes). Usuário do painel nas rotas do app: antes
  403 "Rota exclusiva do app de ponto."; agora 403 `FORBIDDEN` (mensagem padrão).
- Usuário restrito a empresas: só vê documentos com destinatário nas empresas dele (senão 404 "Documento não
  encontrado."), só as cópias das empresas dele; arquivar/excluir exige que todas as cópias sejam das empresas dele
  (403 `COMPANY_FORBIDDEN`, mesma mensagem). Publicar para colaborador de outra empresa: 403 `COMPANY_FORBIDDEN`
  "Seu usuário não tem acesso a este colaborador (é de outra empresa)." (como o escopo antigo fazia com `pessoas`).
- App: `personId` fora das empresas do aparelho: 403 `COMPANY_FORBIDDEN`; sem credencial do colaborador (modo
  exigir): 403 `EMPLOYEE_CREDENTIAL` "Reconheça o rosto de novo para ver ou pedir algo deste colaborador.";
  cópia de outro colaborador: 403 `FORBIDDEN` "Este documento não é deste colaborador.".

## Rotas

| Método | Rota antiga | Rota nova | Papel | Resposta |
|---|---|---|---|---|
| POST | `/api/documents/convert` | igual | WRITE | JSON |
| POST | `/api/documents` | igual (responde **201**) | WRITE | JSON |
| GET | `/api/documents/persons` | igual | READ | array |
| GET | `/api/documents` | igual | READ | array |
| GET | `/api/documents/panel` | igual | READ | JSON |
| GET | `/api/documents/:id` | `/api/documents/{id}` | READ | JSON |
| DELETE | `/api/documents/:id` (arquivar) | `/api/documents/{id}` (responde **204** sem corpo) | WRITE | — |
| POST | `/api/documents/:id/delete` (excluir de vez) | `/api/documents/{id}/delete` | WRITE | JSON |
| GET | `/api/documents/:id/original` | `/api/documents/{id}/original` | READ | PDF ou HTML (binário, igual) |
| GET | `/api/documents/signatures/:aid/:item(foto\|assinatura\|arquivo)?baixar=1` | `/api/documents/signatures/{signatureId}/{item}` com `item` = `photo` \| `signature` \| `file`, `?download=true` | READ | JPEG / PNG / PDF ou HTML |
| GET | `/api/documents/filters` | igual | READ | JSON |
| GET | `/api/documents/search?...` | igual (parâmetros novos abaixo) | READ | JSON |
| POST | `/api/documents/batch` | igual | READ | ZIP |
| GET | `/api/app/documents?pk=` | `/api/app/documents?personId=` | DEVICE | JSON |
| GET | `/api/app/documents/:aid?pk=` | `/api/app/documents/{signatureId}?personId=` | DEVICE | JSON |
| POST | `/api/app/documents/:aid/sign` | `/api/app/documents/{signatureId}/sign` | DEVICE | JSON |

Total de rotas igual (16). Valores gravados (`ds_status` `assinado`/`pendente`, `ds_origem` `manual`/`fechamento`,
`ds_pos_html` `marcador`/`fim`) não mudam no banco; o contrato usa `signed`/`pending`, `manual`/`closure`,
`marker`/`end`. Datas: `aaaa-mm-dd` (período) e data-hora local `aaaa-mm-ddThh:mm:ss` sem fuso (antes o Node mandava
`...Z`).

## Campos

### POST convert (corpo) e resposta

| Antes | Agora | Validação |
|---|---|---|
| `html` | `html` | HTML digitado (limpo: sem script, iframe, eventos, `javascript:`) |
| `base64` | `base64` | arquivo (aceita `data:...;base64,`); vazio 422 "Arquivo vazio."; acima de 15 MB 422 |
| `nome` | `fileName` | a extensão decide: pdf, docx, jpg/jpeg/png, html/htm; `.doc` 422; outro 422 "Tipo de arquivo não aceito..." |
| `{ ok, tipo, html, pdfBase64 }` | `{ type, html, pdfBase64 }` | `type` = `html` \| `pdf` |
| Word inválido: 500 "Erro: ..." | **422** "Arquivo .docx inválido." (ou "... grande demais" na proteção contra zip bomb) | |

### POST publicar (corpo)

| Antes | Agora | Validação |
|---|---|---|
| `titulo` | `title` | obrigatório (422 "Informe o título do documento."), gravado com até 200 |
| `descricao` | `description` | opcional |
| `pessoas[]` | `personIds[]` | ao menos um (422 "Escolha pelo menos um colaborador."); repetidos/0 ignorados |
| `posicao.{pagina,x,y,w,h}` | `position.{page,x,y,w,h}` | PDF: página (vazio = última), caixa em frações 0..1 (padrão 0.6/0.85/0.3/0.08) |
| `posicao.html` (`marcador`\|`fim`) | `position.html` (`marker`\|`end`) | outro valor 400 |
| `origem` | `source` (`manual`\|`closure`) | padrão `manual` |
| `html`, `base64`, `nome` | `html`, `base64`, `fileName` | como no convert |
| `periodo_ini`, `periodo_fim` | `periodStart`, `periodEnd` | `aaaa-mm-dd` (400 se inválida; antes 500) |
| `empresa` | `companyId` | conferida com as empresas do usuário (403) |
| `{ ok, id, destinatarios, mensagem }` | `{ id, recipientCount, message }` | **201** |

### GET persons

| Antes (`items[]`) | Agora (array) |
|---|---|
| `pk`, `nome`, `cracha` | `personId`, `name`, `badge` |
| `empresa_id`, `empresa` | `companyId`, `company` |
| `departamento`, `cargo` | `department`, `jobTitle` |
| `tem_face` | `hasFace` |

### GET lista

| Antes (`items[]`) | Agora (array, até 500) |
|---|---|
| `id`, `titulo`, `descricao`, `tipo`, `origem` | `id`, `title`, `description`, `type`, `source` |
| `ini`, `fim` | `periodStart`, `periodEnd` |
| `criado`, `por` | `createdAt`, `createdBy` |
| `total`, `assinados`, `vistos` | `total`, `signed`, `seen` |

### GET panel

| Antes | Agora |
|---|---|
| `{ ok, totais, porPeriodo, porDoc, pendentes, recentes, dias }` | `{ totals, byPeriod, byDocument, pending, recent, days }` |
| `totais.{documentos,total,assinados,pendentes,vistos,ultimos7,pessoas_pendentes,similaridade_media}` | `totals.{documents,total,signed,pending,seen,last7Days,pendingPersons,averageSimilarity}` |
| `porPeriodo[].{ini,fim,total,assinados}` | `byPeriod[].{periodStart,periodEnd,total,signed}` |
| `porDoc[].{id,titulo,total,assinados}` | `byDocument[].{id,title,total,signed}` |
| `pendentes[].{pk,nome,cracha,pendentes,mais_antigo}` | `pending[].{personId,name,badge,pending,oldest}` |
| `recentes[].{aid,doc,titulo,nome,em,similaridade}` | `recent[].{signatureId,documentId,title,name,signedAt,similarity}` |
| `dias[].{dia,n}` | `days[].{day,count}` |

### GET um documento

| Antes | Agora |
|---|---|
| `{ ok, documento, assinaturas }` | `{ document, signatures }` |
| `documento.{id,titulo,descricao,tipo,origem,arquivo,pagina,x,y,w,h,pos_html,ini,fim,criado,por}` | `document.{id,title,description,type,source,fileName,page,x,y,w,h,htmlPosition,periodStart,periodEnd,createdAt,createdBy}` |
| `assinaturas[].{aid,pk,nome,cracha,status,visto,assinado,similaridade,dispositivo,geo,tem_foto}` | `signatures[].{signatureId,personId,name,badge,status,seenAt,signedAt,similarity,device,geo,hasPhoto}` |
| inexistente: 404 "Documento não encontrado." | 404 igual |

### DELETE (arquivar) e POST delete (excluir de vez)

| Antes | Agora |
|---|---|
| arquivar: `{ ok: true }` | **204** sem corpo |
| excluir, corpo `{ titulo }` (só para o log de alterações) | `{ title }` (opcional, só para o log) |
| excluir: `{ ok, mensagem: "Documento excluído." }` | `{ message: "Documento excluído." }` |
| com assinatura: **409** "Este documento já tem N assinatura(s)..." | **422** `BUSINESS_RULE`, mesma mensagem |

### Arquivos de uma cópia

| Antes | Agora |
|---|---|
| `.../foto` (JPEG), `.../assinatura` (PNG), `.../arquivo` | `.../photo`, `.../signature`, `.../file` |
| sem foto / sem assinatura: 404 "Sem foto." / "Sem assinatura." | 404 `NOT_FOUND`, mesmas mensagens |
| `?baixar=1` → `Content-Disposition: attachment; filename="..."` | `?download=true` → `attachment; filename="..."` (com `filename*=UTF-8''...` quando o nome tem acento) |
| colaborador de outra empresa: 403 "Sem acesso a este colaborador." | 403 `COMPANY_FORBIDDEN`, mesma mensagem |

### GET filters

| Antes | Agora |
|---|---|
| `{ ok, empresas, departamentos, cargos }` com `{id, nome}` | `{ companies, departments, jobTitles }` com `{id, name}` (por nome, pt-BR) |

### GET search (parâmetros) e resposta

| Antes | Agora |
|---|---|
| `pessoa` | `person` (só dígitos = crachá ou código de folha; senão parte do nome, sem acento) |
| `empresa`, `departamento`, `cargo` | `companyId`, `departmentId`, `jobTitleId` |
| `documento` | `document` (parte do título, sem acento) |
| `status=assinado\|pendente` | `status=signed\|pending` (outro valor 400) |
| `origem=manual\|fechamento` | `source=manual\|closure` (outro valor 400) |
| `de`, `ate` | `from`, `to` (`aaaa-mm-dd`; data que não existe = sem filtro, antes 500) |
| `{ ok, items, mais }` | `{ items, more }` (até 3000) |
| `items[].{aid,doc,titulo,tipo,origem,ini,fim,publicado,pk,nome,cracha,empresa,departamento,cargo,status,visto,assinado,similaridade}` | `items[].{signatureId,documentId,title,type,source,periodStart,periodEnd,publishedAt,personId,name,badge,company,department,jobTitle,status,seenAt,signedAt,similarity}` |

### POST batch (ZIP)

| Antes | Agora |
|---|---|
| `aids[]` | `signatureIds[]` |
| `filtro` | `filter` (os campos da busca) |
| `incluirPendentes` | `includePending` |
| cabeçalhos `X-Arquivos`, `X-Pulados` | `X-Files`, `X-Skipped` |
| `documentos_aaaammdd_hhmm.zip`, pastas `Empresa/Colaborador (crachá)/` + `indice.csv` | igual |
| nada / mais de 1500 / nenhum assinado: 400 | **422**, mesmas mensagens |

### App: GET lista

| Antes | Agora |
|---|---|
| `?pk=` (ou `pk` no corpo); sem: 400 "pk obrigatório." | `?personId=` obrigatório (400 `INVALID_FIELDS`) |
| `{ ok, items, pendentes }` | `{ items, pendingCount }` |
| `items[].{aid,titulo,descricao,tipo,origem,ini,fim,publicado,status,assinado}` | `items[].{signatureId,title,description,type,source,periodStart,periodEnd,publishedAt,status,signedAt}` |

### App: GET um documento (marca como visto)

| Antes | Agora |
|---|---|
| `{ ok, aid, titulo, status, assinado?, tipo, pdfBase64, html, posicao? }` | `{ signatureId, title, status, signedAt?, type, pdfBase64, html, position? }` |
| `posicao.{pagina,x,y,w,h}` (PDF) ou `posicao.html` (`marcador`\|`fim`) | `position.{page,x,y,w,h}` ou `position.html` (`marker`\|`end`); só no pendente |

### App: POST sign (corpo) e resposta

| Antes | Agora | Validação |
|---|---|---|
| `pk` | `personId` | obrigatório (400) |
| `assinatura` | `signature` | data URL `image/png`, ao menos 300 bytes (422 "Faça a assinatura no quadro.") |
| `foto` | `photo` | data URL `image/jpeg`, ao menos 2000 bytes (422 "A foto no momento da assinatura é obrigatória.") |
| `descritor` | `descriptor` | 128 números (422 "Não foi possível ler o rosto na foto...") |
| `geo.{lat,lng,precisao}` | `geo.{lat,lng,accuracy}` | gravado "lat, lng (±N m)" |
| `dispositivo` | `device` | até 120 (padrão: o nome do aparelho) |
| `{ ok, similaridade, mensagem }` | `{ similarity, message }` | |
| imagem grande demais: 400 | **422** | |
| já assinado: **409** | **422** "Este documento já foi assinado." | |
| sem rosto cadastrado: **409** | **422** (mesma mensagem) | |
| rosto não confere / parecido com outra pessoa: **403** | **422** (mesmas mensagens) | |

A foto conferida com 75%+ ensina o cadastro facial depois que a assinatura é gravada (em segundo plano, como antes;
`services/face/FaceService.learnSample`).

## Publicação do fechamento

`POST /api/closure/close` com `publicar` (módulo de fechamento, ainda legado) chama `ClosingPublicationService` (bean)
com a sessão do pedido (`Credentials.runAs`): espelho de ponto de cada colaborador fechado (visual dos relatórios) e até
10 anexos; cada documento numa transação; o resultado volta para o fechamento no formato antigo (`espelhos`, `anexos`,
`erros`).

## Banco (sem mudança nesta etapa)

`doc_documentos_api` e `doc_assinaturas_api` (DDL em `db/base/V5`; nada é criado em tempo de execução) — renome para
inglês em `banco.md` quando for ligado. Sem migração nova (V28/V29 não usadas).

## O que muda para quem consome

- Painel: `web/src/components/documents/*` (`DocDashboard`, `DocDetail`, `DocList`, `DocParts`, `Publish`, busca e lote,
  cabeçalhos `X-Files`/`X-Skipped`) passa aos campos novos na etapa 3.
- App: telas de documentos (lista, abrir, assinar: `personId`, `signature`, `photo`, `descriptor`, `geo.accuracy`).
- `tools/teste`: `casos/09-documentos-log.js` (corpo `title`, 422 `BUSINESS_RULE`) e `casos/14-matriz-rotas.js`
  (`:signatureId`; parâmetro com valores fixos usa o primeiro valor no exemplo).
