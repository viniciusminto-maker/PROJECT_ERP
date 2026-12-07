# Contrato: Maya (assistente do painel)

Formato e regras gerais: [calendars.md](calendars.md). Código: `controllers/AiController`, `services/ai/`
(`AiChatService` com os passos preparar → manual/dados antes → voltas com o modelo → fim e auditoria; `OllamaClient`;
`AiKnowledgeBase` com o manual e os mapas de telas; `AiQuestionReader`; `AiPrompt`; `AiToolExecutor`; `AiDataReader`;
`AiRoutePolicy`; `AiAuditService`), `dao/ai/AiAuditDAO` (jOOQ, master), `dtos/ai/AiDTO`.

Papéis: `ROLE_AI_USE` (status e conversa, todo usuário do painel) e `ROLE_AI_AUDIT` (auditoria, só o master; outro
usuário: 403 `FORBIDDEN`). Aparelho: 403 `DEVICE_ROUTE_FORBIDDEN`.

## O que mudou por dentro

- **Sem HTTP dentro da API.** As ferramentas de dados (só com `AI_DATA=1`; desligadas pela política POL-IA-001) chamam os
  services dos módulos direto, com as credenciais de quem conversa: `PersonsService` (procurar pessoa),
  `TimesheetGridViewService` (ponto da pessoa), `PpeAdminService`/`PpeQueryService`/`PpeMovementService` (EPI). Mesmo escopo
  de empresa e mesmas mensagens de erro.
- **Uma tabela de rotas.** A ferramenta "consultar" lê só as rotas do catálogo do `AiDataReader` (cada uma respondida pelo
  service que o controller da rota chama, exigindo o papel da rota); as propostas de alteração (o navegador executa depois
  do Confirmar) só saem para rotas que o `AiRoutePolicy` permite e que existem na tabela de rotas da API (as anotações dos
  controllers, `MvcRoutes`). O `RouteTablesTest` compara as listas com as rotas registradas.
- Correções que a tabela pegou: a proposta de recálculo mandava o corpo antigo (`ini`, `fim`, `pessoas`); agora manda o do
  contrato de rotinas (`start`, `end`, `employeeIds`). A permissão de escrita citava `clocking/(punch|allowance)`, rotas
  que não existem mais (as marcações e abonos ficam em `/api/timesheet/`, já permitido).
- O que vai para o modelo continua minimizado (sem CPF, PIS, senhas, tokens, fotos, rostos, salário); a lista de campos
  sensíveis ganhou os nomes em inglês dos contratos novos (`password`, `photo`, `signature`, `salary`...).
- A conversa com o modelo (prompt, nomes das ferramentas e seus argumentos) continua em português: é o idioma em que o
  modelo responde ao usuário. Não é contrato da API.
- Configuração tipada em `ApiProperties.ai`: `AI_ENABLED` (ligada por padrão; `0` desliga, como antes), `AI_MODEL`,
  `AI_TIMEOUT_S` (mín. 10), `OLLAMA_URL` (só localhost), `AI_GPU` (`0` = processador), `AI_DATA` (`1` religa os dados).

## Rotas

| Método | Rota | Papel |
|---|---|---|
| GET | `/api/ai/status` | `ROLE_AI_USE` |
| POST | `/api/ai/chat` | `ROLE_AI_USE` |
| GET | `/api/ai/audit` | `ROLE_AI_AUDIT` (master) |

## Campos

### GET status

| Antes | Agora |
|---|---|
| `{ ok, pronto, desligada?, aviso }` | `{ ready, disabled, warning? }` |
| `pronto` | `ready` |
| `desligada` (só quando desligada) | `disabled` (sempre) |
| `aviso` | `warning` (ausente quando pronta; os mesmos textos) |

### POST chat (corpo)

| Antes | Agora | Validação |
|---|---|---|
| `mensagens[]` | `messages[]` | até 200; usadas as 8 últimas de `user`/`assistant`, cada uma até 2.500 letras |
| `mensagens[].role` | `messages[].role` | `user` ou `assistant` (outros são ignorados) |
| `mensagens[].content` | `messages[].content` | texto |
| `tela` | `screen` | id da tela aberta no painel (os mesmos ids: `pessoas`, `epi-estoque`...) |
| `origem` | `origin` | `site` (padrão) ou `app` |

Antes de começar a responder: Maya desligada 503 `{ ok:false, error }` → **503** `code: AI_DISABLED`, mesma mensagem;
sem pergunta 400 → **400** `INVALID_FIELDS` "Escreva uma pergunta.".

### POST chat (resposta)

Igual no formato: `200`, `application/x-ndjson; charset=utf-8`, `Cache-Control: no-cache`, `X-Accel-Buffering: no`, uma
linha JSON por evento enquanto a resposta é gerada (sem ETag).

| Antes | Agora |
|---|---|
| `{ t: "txt", v }` | `{ type: "text", value }` (pedaço do texto) |
| `{ t: "limpa" }` | `{ type: "clear" }` (apagar os pedaços mostrados) |
| `{ t: "passo", v }` | `{ type: "step", value }` ("consultando o manual"...) |
| `{ t: "fim", resposta, acoes }` | `{ type: "end", answer, actions }` |
| `{ t: "erro", error }` | `{ type: "error", message }` |
| `acoes[]: { tipo: "navegar", tela, descricao }` | `actions[]: { type: "navigate", screen, description }` |
| `acoes[]: { tipo: "confirmar", descricao, metodo, rota, corpo }` | `actions[]: { type: "confirm", description, method, route, body }` (o painel executa a rota só depois do Confirmar) |

Os textos (respostas, avisos, erros) são os mesmos de antes, em português.

### GET audit

| Antes | Agora |
|---|---|
| `{ ok, items: [...] }` (últimas 200) | `[ ... ]` (últimas 200) |
| `id` | `id` |
| `quando` | `at` |
| `login` | `login` |
| `base` | `tenant` |
| `tela` | `screen` |
| `pergunta` | `question` (CPF/PIS/telefone mascarados) |
| `resposta` | `answer` (idem) |
| `ferramentas` | `tools` |
| `acoes` | `actions` (as ações propostas **no formato gravado**, igual ao de antes: `{tipo: "navegar", tela, descricao}` / `{tipo: "confirmar", descricao, metodo, rota, corpo}`; o banco não muda) |
| `erro` | `error` |

## O que muda para quem consome

- Painel: `web/src/components/ai/useMaya.ts` e `Maya.tsx` já usam o contrato novo (`utils/ai/maya.ts`, `fromServer`).
- `tools/teste-senhas.js` (auditoria da Maya) manda `messages`.
