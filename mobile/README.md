# PROJECT_ERP Ponto 3 (React Native + TypeScript)

App do ponto por reconhecimento facial para **Android e iOS**, feito com Expo (SDK 58) e Expo Router.
Substitui o app 2.x em Capacitor (`../ponto-mobile`) e fala com a **mesma API Java** (`../java-api`).

## O que faz (tudo o que o app 2.x fazia)

| Tela | O que faz |
| --- | --- |
| `parear` | Lê o QR do aparelho (painel › Dispositivos) ou recebe endereço + token; modo pessoal ou quiosque |
| `ponto` | Câmera + reconhecimento no aparelho (offline), 2 leituras, CPF para rostos parecidos, confirmação automática (recado do RH → vínculo → contagem de 4 s) com bipe e vibração, batida com GPS e hora do servidor; NR-1 medido em silêncio quando a empresa liga |
| `index` | Abertura (splash nativo + carregamento do 2.x) e vai ao menu |
| `menu` | Tela inicial do 2.x: rede, relógio, GPS, 4 botões, Materiais e EPIs, Mais opções, ⋮ Este aparelho (modo, sair, desconectar com senha de administrador) |
| `epimenu` | Materiais e EPIs: Meus EPIs e os botões do almoxarifado |
| `espelho` | Apuração do período (a mesma da web), banco de horas, totais e eventos; cópia offline |
| `pedidos` | Incluir marcação, abonar o dia (escolhendo o evento), atestado com foto; acompanhar e cancelar |
| `documentos` | Ler (PDF/HTML), assinar com o dedo e foto conferida pelo rosto no servidor |
| `comprovantes` | Itens do comprovante (Portaria 671) e o PDF assinado |
| `epi` | Meus EPIs: posse, trocas, entregas/devoluções e termo em PDF (cópia offline) |
| `almox` | Almoxarifado: pendentes, nova entrega, devolução, descarte e inventário **offline** (pacote + fila com offlineId); painel, apuração e materiais online; gestor (pelo rosto) ou login do portal (offline com a credencial de 30 dias) |
| `rosto-rh` | Cadastro de rosto pelo RH com as poses (até 12 vetores), remover, e fila offline com a liberação de 30 dias |

A lista item a item do que o 2.x tinha e como está no 3 fica em [PARIDADE-2x.md](PARIDADE-2x.md).

## Como está organizado

```
app/                   telas (Expo Router: cada arquivo é uma rota; só reexporta a tela de components/screens)
components/screens/    as telas em si
components/            componentes visuais (portão do rosto, topo, folha, toast...); face/ = motor de rosto
                       (o face-api.js do app 2.x numa WebView + os pesos em assets/face); webview/ = PDF,
                       assinatura e ponte de criptografia; ppe/ = partes do almoxarifado
services/              regras puras, testadas com `npm test` (reconhecimento, QR, hora da rede, NR-1),
                       sincronização e EPI/almoxarifado (services/ppe)
api/                   cliente da API Java (token do aparelho + credencial do colaborador)
storage/               Keychain/Keystore (segredos), SQLite cifrado (SQLCipher) e senha local
context/               estado do app (aparelho, rostos, quem está reconhecido) e as ações
hooks/, constants/     inatividade; tema (cores e letras)
```

**Por que o face-api.js numa WebView:** os rostos cadastrados no servidor são descritores de 128 números gerados pelo
face-api.js. Usando os mesmos modelos e o mesmo código, o app novo gera descritores compatíveis e ninguém precisa
recadastrar o rosto. As regras de decisão (75%, margem para o 2º, 2 leituras) estão em `services/recognition.ts`,
iguais às do app 2.x.

**Segurança:** token do aparelho e chave do banco no Keychain (iOS) / Keystore (Android), só neste aparelho
(`WHEN_UNLOCKED_THIS_DEVICE_ONLY`); rostos e batidas offline em SQLite cifrado (SQLCipher); sem backup do Android;
servidor só por https; as páginas internas (motor de rosto, PDF, assinatura, criptografia) não têm acesso à rede
(CSP `connect-src 'none'`). Nenhuma senha sai do servidor: a conferência sem internet usa um verificador PBKDF2
(150 mil iterações) criado pelo próprio aparelho depois de um login com internet.

## Comandos

```bash
npm install
npm test          # regras do reconhecimento, NR-1, QR, hora e almoxarifado (Node, sem celular)
npm run typecheck
npm run lint
npx expo start    # desenvolvimento (precisa de um development build: usa SQLCipher e câmera na WebView)
```

## Gerar os instaladores (Expo/EAS, na nuvem — não precisa de Mac para o iOS)

```bash
npx eas-cli@latest login
npx eas-cli@latest build --profile preview --platform android   # APK para instalar direto nos aparelhos
npx eas-cli@latest build --profile production --platform ios    # precisa da conta Apple Developer da empresa
```

O identificador é `com.projecterp.pontoapp` (diferente do app 2.x, `com.projecterp.pontoweb`): os dois podem ficar
instalados lado a lado durante a troca. A chave de assinatura do Android fica guardada no Expo (com backup), não
num PC.
