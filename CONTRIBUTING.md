# Como contribuir — PROJECT_ERP

Segue o padrão de engenharia Acme v4 (repositório `acme-10-1`) e a adoção registrada em
docs/conformidade/adocao-v4. Guia técnico: [docs/MANUTENCAO.md](docs/MANUTENCAO.md).

## Branches e fluxo

| Branch | Para quê | Entra por |
|---|---|---|
| `desenvolvimento` | integração do dia a dia | PR de `feat/*`, `fix/*`, `refactor/*`… |
| `qa` | homologação (cópia anonimizada) | PR de `desenvolvimento` |
| `main` | produção | PR de `qa`; publica **só o pacote que o CI gerou** (`publicar.ps1 -DoCI`) |

- Nada vai direto em `qa` ou `main`: só por PR, com revisão de outra pessoa (CODEOWNERS) e CI verde
  (`segredos`, `java`, `node`). As regras estão em [.github/rulesets](.github/rulesets) para o administrador importar.
- Nome da branch: `tipo/ML-NN-descricao-curta` (ex.: `fix/ML-70-hora-do-abono`).
- Commits no formato *Conventional Commits*: `feat(solicitacoes): ...`, `fix(epi): ...`, `refactor(...)`, `docs`, `ci`,
  `chore`, `sec`. Mensagem em português, dizendo o porquê.
- Toda entrega vira card Tarefa no Jira (projeto ML) com o commit.

## Arquitetura (ADR-003)

Mesma organização do PROJECT_ERP principal (`hub-api`, `hub-web`, `hub-app`), com o código em inglês. Detalhes em
[docs/ESTRUTURA_DE_CODIGO.md](docs/ESTRUTURA_DE_CODIGO.md).

```text
controllers/   HTTP: lê o pedido, chama o service, devolve o JSON
services/      regra de negócio (sem SQL)
dao/           todo acesso ao banco (SQL explícito via db.Sql)
dtos/ model/   dados entre as camadas e entidades de domínio (model em Java puro)
```

O `ArchitectureTest` quebra o build se uma camada depender da errada, e o acesso a banco fora de `dao/` e `db/` só pode cair.
Nomes de código em inglês; dados (chaves de JSON, colunas, textos para o usuário e de log) continuam como estão.

## Banco

Mudança de estrutura = arquivo novo `java-api/src/main/resources/db/base/V<n>__descricao.sql` (bases de cliente) ou
`db/master/` (master). Nunca edite migração publicada. Teste com `npm test`, que roda com os papéis do servidor (sem dono
do schema, trilhas só INSERT).

## Testes

`npm test` antes de todo PR: testes Java (domínio, casos de uso, arquitetura) + casos contra a API numa **cópia
anonimizada** do banco. Nunca use ou grave dado real em teste. Rota nova entra na matriz rota × perfil e no
`java-api/src/test/resources/openapi.yaml` (o teste de contrato confere).

## Dados e segurança

- Nada de segredo no código, no log ou no teste. Vulnerabilidade: [SECURITY.md](SECURITY.md).
- Dado de colaborador não é apagado durante o contrato; rosto (5 anos) e GPS (2 anos) contam do cancelamento.
- O campo `codfolha` é **Folha** (nunca "Matrícula").
