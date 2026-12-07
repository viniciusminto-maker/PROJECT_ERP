# Documentação do PROJECT_ERP

**Para baixar (PDF):** Manual de uso · Documentação da API · Dicionário de dados

| Documento | Para quem | O que tem |
|---|---|---|
| [Manual de uso](MANUAL_DE_USO.md) | RH, gestores, almoxarifado, colaboradores | Passo a passo do site, do app de ponto e do módulo de EPI, perguntas frequentes e glossário |
| [Documentação da API](API.md) | Desenvolvedores e integrações | Autenticação (site e aparelho), todas as rotas por módulo com parâmetros, respostas e erros |
| [Guia de manutenção](MANUTENCAO.md) | Quem mexe no código, publica ou cuida do servidor | Arquitetura, mapa do código, como criar rota/tela, banco, configuração, app, testes, publicação, operação do servidor e problemas conhecidos |
| [Mapa de telas do site](MAPA_DE_TELAS_SITE.md) e [do app](MAPA_DE_TELAS_APP.md) | Suporte e a Maya | Cada tela, botão e rotina; é a base de conhecimento da Maya |
| [Dicionário de dados](DICIONARIO_DE_DADOS.md) | Desenvolvedores, DBA, suporte | Todas as tabelas usadas pelo sistema, colunas, tipos, chaves, índices, rotas que usam cada tabela e funções do motor de cálculo |

O dicionário de dados é gerado a partir da estrutura real do banco (nunca dos dados). Depois de mudar o banco, atualize com:

```bash
node scripts/gerar-dicionario.js
```

E para refazer os PDFs (capa, sumário clicável) depois de mudar qualquer .md:

```bash
node scripts/gerar-pdfs-docs.js
```
