# PROJECT_ERP — Gestão de Ponto

Sistema de ponto eletrônico (Portaria MTP 671/2021) com painel web, API em Java/PostgreSQL e app Android (Capacitor).

## Estrutura

| Pasta | O que é |
|---|---|
| `java-api/` | API (Spring Boot 4, Java 25, Maven): rotas, painel web, tarefas automáticas; multi-base (um schema por cliente) |
| `web/` | Painel web em React + TypeScript (gerado em `dist/<ambiente>` por `npm --prefix web run build` e `npm run build`, que a API serve na raiz) |
| `mobile/` | App do ponto em React Native + TypeScript (Expo), Android e iOS |
| `recursos/documentos/` | Estilos usados pela API ao gerar documentos e relatórios |
| `ponto-mobile/` | App 2.x (Capacitor), substituído pelo `mobile/`; os modelos do rosto em `www/models` ainda são usados pelo painel |
| `deploy/linux/` | Instalação e publicação no servidor Ubuntu (produção), backup e encerramento de cliente |
| `migracao/` | Scripts da migração do Saturno (SQL Server → PostgreSQL) |
| `importacao/` | Importação de cadastro do Saturno |
| `scripts/` | Build do painel, ícones, PDFs e dicionário de dados (Node, só ferramentas) |
| `tools/` | Testes automáticos (`npm test`) e utilitários (o link de fora é o Tailscale Funnel do servidor) |
| `docs/` | Manual, API, dicionário de dados, mapas de telas, conformidade e o **[guia de manutenção](docs/MANUTENCAO.md)** |

**Vai mexer no sistema?** Comece pelo [guia de manutenção](docs/MANUTENCAO.md): arquitetura, como criar rota e tela,
banco, configuração, testes, publicação, operação do servidor e problemas conhecidos.

A API antiga em Node (`server.js`, `routes/`) foi removida em 18/10/2026: tudo roda na `java-api`. O Node fica só para
as ferramentas acima e para o app Capacitor.

## Como rodar

1. Copie `.env.example` para `.env` e preencha (senha do PostgreSQL em `PG_PASSWORD`, etc.). **Nunca versione o `.env`.**
2. `npm install` e `npm run build` (gera o painel em `dist/`)
3. `java-api\gerar.cmd` (gera o jar; JDK 21) e `iniciar-api-java.cmd` (sobe na porta 3000 e reinicia sozinho)
4. Na primeira subida numa base vazia é criado o usuário `admin` com senha aleatória mostrada **uma única vez** no log
   (ou a de `ADMIN_SENHA_INICIAL` no `.env`). Troque no primeiro acesso.

Produção: servidor Ubuntu — veja `deploy/linux/README.md`.

### App Android

```
cd ponto-mobile
npx cap sync android
cd android && gradlew assembleDebug
```
(Java 21; ícones do app: `node scripts/gerar-icones-app.js`.)

## Segurança

- Senhas em Argon2id (as antigas são regravadas no login); MFA opcional (autenticador); bloqueio após tentativas erradas.
- Token só no cabeçalho `Authorization`; aparelho só acessa as rotas do app e só recebe usuários do próprio cliente.
- Consultas ao banco sempre parametrizadas (`$1`, `$2`…); nomes de coluna/ordenação só de listas fixas.
- Usuário com empresas restritas só vê as dele; NR-1 desligado por padrão (chave por empresa).
- Cabeçalhos de segurança HTTP (nosniff, frame same-origin, HSTS em HTTPS, permissions-policy).
- ARP do REP-P imutável (gatilho no banco); NSR único por estabelecimento.
- Fora do Git (`.gitignore`): `.env`, `mfa.chave`, backups, dados de clientes (CSV/JSON), logs, builds, APKs e executáveis.
