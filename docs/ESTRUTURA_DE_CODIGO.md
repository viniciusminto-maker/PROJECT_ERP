# Estrutura de código (padrão PROJECT_ERP / hub)

A partir de 13/11/2026 o código do PROJECT_ERP segue a mesma organização do PROJECT_ERP principal
(`hub-api`, `hub-web`, `hub-app`), com **nomes de código em inglês**. A reorganização **não muda nada de
funcionamento, tela ou aparência**: só pastas, arquivos e nomes internos (classes, funções, variáveis, tipos).

## O que NÃO muda (é comportamento)

Mudar qualquer um destes itens muda o sistema, então eles ficam **exatamente** como estão:

- métodos HTTP e os caminhos `/api/...` (desde a PE-15, 16/11/2026, os caminhos estão em inglês: tabela em
  [ROTAS_EM_INGLES.md](ROTAS_EM_INGLES.md)), nomes de campos do JSON e formato dos valores, cabeçalhos, cookies,
  códigos de status;
- SQL: tabelas, colunas, consultas e a ordem/semântica delas;
- migrações do banco (`db/base/V*`, `db/master/V*`): nome e lugar do arquivo (o Flyway guarda o nome de cada
  migração já rodada);
- variáveis de ambiente (`PG_*`, `CREDENCIAL_COLABORADOR`...);
- textos que a pessoa vê (telas, mensagens de erro, PDFs) e textos de log: continuam em português, iguais;
- chaves guardadas no navegador ou no aparelho (localStorage, SecureStore, tabelas e chaves do SQLite local);
- classes CSS, arquivos públicos (`public/`, `assets/`), configuração do Expo (`app.json`, `eas.json`);
- os endereços das telas (rotas do painel `/#/...` e as rotas do app; em inglês desde a PE-15).

## O que muda

Pastas, nomes de arquivos, pacotes, classes, componentes React, funções, métodos, variáveis, parâmetros, tipos e
constantes internas passam para o inglês (`camelCase` para funções e variáveis, `PascalCase` para classes, tipos
e componentes, `UPPER_SNAKE_CASE` para constantes). Comentários podem continuar em português.

## API (Java) — padrão `hub-api`

Desde a ml-7 (ADR-004) a base é a mesma do hub-api: Maven, Java 25, Spring Boot 4, Spring MVC + Security, jOOQ e
Flyway; os módulos passam ao padrão novo um por vez (guia em `java-api/README.md`, contratos em `docs/contrato/`).
Nos módulos migrados o JSON e os parâmetros passam ao inglês (é troca de contrato, combinada com painel e app).

`Controller → Service → DAO → banco`, com DTOs nas bordas.

```
com.projecterp.ponto
├── Main.java                 inicialização (era Aplicacao)
├── configuration/            configuração da aplicação e do log
├── controllers/              rotas HTTP: lê a requisição, chama o service, monta a resposta
├── services/<assunto>/       regra de negócio e orquestração (sem SQL)
├── dao/<assunto>/            todo acesso ao banco (módulos migrados: jOOQ via db.TenantDsl; legado: db.Sql)
├── dtos/<assunto>/           dados de entrada/saída entre as camadas
├── model/                    entidades e valores de domínio
├── enums/                    constantes tipadas
├── exceptions/               exceções próprias
├── security/                 autenticação, sessão, MFA, senhas
├── components/http/          o roteador HTTP legado (sai quando o último módulo for migrado; ADR-004)
├── cron/                     tarefas agendadas
├── db/                       pools por base, Flyway, TenantDsl/MasterDsl (jOOQ) e o executor de SQL legado
├── jooq/entities/            classes geradas pelo jOOQ (não editar; java-api/tools/jooq/ddl-para-jooq.js)
├── utils/                    utilitários (js, pdf, json...)
└── tools/                    geração do OpenAPI e listagem de rotas
```

Os JSON continuam montados como hoje (mapas na mesma ordem), para a resposta sair idêntica byte a byte.

## Painel (React + Vite) — padrão `hub-web`

```
web/src
├── app/                      entrada, layout e tabela de rotas
├── components/<assunto>/     telas e partes de cada assunto
├── components/common/        componentes reaproveitados (botões, tabela, toast...)
├── service/                  cliente HTTP e chamadas à API
├── hooks/                    hooks (sessão...)
├── model/                    tipos
├── utils/                    regras puras e formatação
├── constants/
└── assets/styles/            CSS (o visual legado continua igual)
```

## App (Expo / React Native) — padrão `hub-app`

```
mobile
├── app/                      telas (Expo Router), arquivos em camelCase (clockIn, hrFaces, ppeMenu)
├── api/
│   ├── request.ts            único fetch do app (timeout, erro de rede, parse, RequestError)
│   └── <domínio>/index.ts    routesAPI + chamadas + mapper (JSON da API -> tipos do app em inglês)
├── components/               componentes visuais (ChipGroup, webview/, face/...)
├── context/                  estado global (AppContext, value memoizado; regras ficam em services/)
├── services/                 regras (registro de ponto, enriquecimento, reconhecimento, sincronização, EPI...)
├── storage/                  banco local cifrado (migração por PRAGMA user_version), segredos e leituras compatíveis
├── types/                    tipos compartilhados do app
├── hooks/                    useWebViewBridge, useCountdown, usePdfLoader, hooks de tela
├── utils/                    regras puras com teste (datas, texto, erros...)
└── constants/                tema, tempos (time, timeouts, timeClock), limiares do reconhecimento, rotas
```

Identificadores, tipos, chaves gravadas e comentários em inglês; textos de tela em PT-BR. Detalhes da ml-7 (migrações,
WebView, tamanho do app) em `docs/APP_ML7.md`.

## Como se garante que nada mudou

- `java-api/src/test/resources/openapi.yaml` gerado depois da mudança é **idêntico** ao de antes (mesmas rotas, métodos e parâmetros);
- todos os testes Java passam, e a bateria de API (`tools/teste`, banco sintético) roda no CI sem nenhuma alteração
  nos casos;
- painel e app: `tsc`, lint, testes e build passam; os textos das telas são os mesmos.
