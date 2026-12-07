# Painel web do PROJECT_ERP (React + TypeScript)

Painel web em React 19 + TypeScript (Vite) — o front é 100% TypeScript (o painel antigo em JavaScript, `src/`, saiu em
11/11/2026). Fala com a **API Java** (`../java-api`) e é servido por ela na raiz (`/`), com o `config.js` do ambiente
(`environments/<env>/config.js`) ao lado. Visual igual ao do painel antigo (CSS legado em `src/assets/styles/legacy/`).

- Sessão por cookie HttpOnly. Toda escrita leva `X-CSRF`;
  401 renova a sessão uma vez (`/api/auth/refresh`).
- Rotas por `#` (`/#/persons`): a API não precisa conhecer as rotas.
- CSP estrita no `index.html` (só scripts do próprio site; nada embutido).

## Telas migradas

Rotinas (tratamento coletivo, ponto diário, programação de abonos, recálculo, importar AFD, limpeza de dias, exportar
para a folha, manutenção geral com histórico e desfazer), Login (com 2º fator), troca obrigatória de senha e de autenticador, Início, Tratamento de ponto (grade, inclusão/correção de batidas, trocas, abono, lançamento, restaurar,
sobreaviso, sugestões e cálculo), Fechamento de período (fechar com progresso, em lote, quitar banco de horas, publicar espelho,
alterar/abrir período anterior, histórico com reabrir, aviso de período vencido ao entrar), Relatórios (espelho de ponto, fechamento, ocorrências, banco de horas e totalizador,
com impressão/PDF e CSV), EPI e materiais (painel, entregar/devolver com leitura do rosto ou senha + assinatura,
movimentos e termos, estoque com inventário/descarte/transporte, materiais com CA oficial, perfis por cargo, configurações), Documentos (painel, lista, detalhe das assinaturas, buscar/baixar em lote e publicar
PDF/Word/imagem/HTML com a posição da assinatura), Fiscais (AFD do estabelecimento e por relógio, AEJ, com a assinatura .p7s), Solicitações do app (aprovar/recusar),
Cadastros (empresas, horários, escalas, hora-aula, eventos, calendários de feriados, parâmetros com assistente e editor completo,
justificativas), Pessoas (lista e cadastro completo: foto com leitura do rosto, duplo vínculo, jornada com vigências, férias/afastamentos/desligamento, tolerâncias, cerca virtual no mapa, mensagens para o app e aulas do professor),
Painéis (gerencial, absenteísmo e risco NR-1 com a chave por base e empresa), Locais de registro (mapa Leaflet + OpenStreetMap),
Log de alterações, Log do sistema, Bases de clientes, Planilhas de cadastro, Usuários, Dispositivos (QR) e Minha conta.
Registrar ponto pelo site (reconhecimento facial com vivacidade, duplo vínculo, comprovante do REP-P e feição NR-1),
Maya (assistente de IA com confirmação das alterações) e os 39 passo a passo guiados dela.
Os grupos do menu ficam no topo, como no painel antigo, e todas as telas dele estão aqui.

## Comandos

```bash
npm ci
npm run dev        # http://localhost:5173 com a API em VITE_API (padrão http://localhost:3000), pelo proxy
npm run build      # gera dist/; o build da raiz (npm run build) copia para dist/<ambiente>, com o config.js do ambiente
npm run lint
```
