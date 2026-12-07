# App PROJECT_ERP 3.2.0: ml-7, revisão do app #6 (parte que não depende do contrato novo da API)

O que mudou no app (`mobile/`) para atender os comentários do app #6 e das revisões anteriores (#5, #4 e #2). A API e o
contrato JSON **não mudaram** nesta etapa: as URLs ficam concentradas no `routesAPI` de cada `api/<domínio>/index.ts`, e só
o mapper de cada domínio conhece os nomes de campo em português que a API devolve. A troca para o contrato novo fica restrita
a esses arquivos.

## Estrutura

- `api/request.ts` é o único `fetch` do app. Ele cuida do timeout, do erro de rede, do parse e de uma só classe de erro,
  `RequestError` (tipos `network`/`http`, com `revoked` e `needsFace`). Ele substitui `ApiError`, `NoNetwork`,
  `WarehouseNoNetwork` e `WarehouseError`.
- `api/<domínio>/index.ts` traz `routesAPI`, as funções tipadas e o mapper. Os domínios são auth, faces, punches, employee,
  timeClock, timesheet, documents, receipts, hr, ppe e warehouse. Telas e hooks não montam URL nem chamam `fetch`.
- `types/` guarda os tipos do app (em inglês) e `constants/` os tempos e limiares com nome (`DAY_MS`, `*_TIMEOUT_MS`,
  `PUNCH_TIMEOUT_MS`, `CANCEL_RETURN_DELAY_MS`, limiares do reconhecimento). Os enums seguem o padrão `as const` + tipo.
- Sem duplicação:
  - utils: `toBrDate`, `initials`, `localDay`, `errorMessage`, `deviceInfoOf`;
  - componente: `ChipGroup`;
  - hooks: `useCountdown`, `useWebViewBridge`, `usePdfLoader`.
- `AppProvider`:
  - o registro de ponto foi para `services/punch.ts` e o enriquecimento para `services/enrichment.ts`;
  - `enrich` passa por `setPeople`, sem mutar o estado;
  - `value` é memoizado.
- Rotas do Expo Router em camelCase: `clockIn`, `hrFaces`, `ppeMenu`.

## Dados gravados no aparelho (migração segura: o 3.1.0 está em campo)

| Onde | Antes | Agora | Como migra |
|---|---|---|---|
| SecureStore | `projecterp.modo` (`pessoal`/`quiosque`) | `projecterp.mode` (`personal`/`kiosk`) | lê a chave nova; se estiver vazia, lê a antiga, grava na nova, confere e só então apaga a antiga |
| SecureStore | `projecterp.chave_banco` | `projecterp.databaseKey` | igual; se a cópia falhar ou não conferir, continua usando a chave antiga e **nunca gera uma chave nova enquanto existir a antiga** |
| SQLite | `tickets(id_local, nome, dt_marc, tentativas, dados)`, `ix_tickets_status`, status `pend`/`err` | `punches(local_id, name, punched_at, attempts, data)`, `ix_punches_status`, status `pending`/`error` | migração v1 (`PRAGMA user_version`) numa transação: cria a nova, copia convertendo, só então remove a antiga |
| SQLite | `faces(pk, dados)` e `meta(k, v)` com chaves em PT | `faces(pk, data)` e `meta(key, value)` com chaves em inglês | mesma transação; caches da API são convertidos pelos mappers |
| meta | `epi:fila`, `epi:falhas`, `epi:pacote:*`, `epi:meu:*`, `epi:termo:*` | `ppe:queue`, `ppe:failures`, `ppe:bundle:*`, `ppe:mine:*`, `ppe:term:*` (campos `type`/`body`/`queuedAt`/`complete`/`attempts`) | na leitura: converte, grava na chave nova e só então apaga a antiga; uma fila com item não reconhecido fica intacta na chave antiga |

As migrações têm testes:

- `storage/migrations.test.ts` usa um banco real do `node:sqlite` com o conteúdo do 3.1.0 e cobre a instalação nova, a
  repetição sem efeito e a falha no meio, que desfaz tudo.
- `storage/secretMigration.test.ts` cobre os casos da chave do banco.
- `storage/legacyWarehouse.test.ts` e `storage/legacyPpe.test.ts` cobrem a fila e os caches, inclusive a conferência de
  que os itens convertidos saem para a API com o mesmo JSON de antes.

## WebView

- **Motor facial: continua na WebView.** Não há alternativa nativa que rode o mesmo modelo (face-api.js + TensorFlow.js,
  descritor de 128 números igual ao dos rostos cadastrados no servidor) sem mudar o reconhecimento e obrigar a recadastrar
  todo mundo.
- **Assinatura (`SignaturePad`): continua na WebView.** O termo precisa de um PNG recortado no traço com 14 px de margem.
  Entre as bibliotecas instaladas, só o `react-native-svg` chegaria perto, por `toDataURL`, mas mudaria a rasterização e o
  recorte da imagem que vai para o servidor e não foi validado na nova arquitetura. Não há lib madura de assinatura sem
  dependência nativa nova.
- **Visor de PDF (`PdfViewer`): continua na WebView com pdf.js.** As opções nativas (`react-native-pdf` e semelhantes)
  exigem módulo nativo novo e não estão instaladas.
- O boilerplate das quatro WebViews ficou num lugar só (`hooks/useWebViewBridge.tsx`): o cast de tipos do
  react-native-webview 14, o envio de mensagem e o `JSON.parse` protegido.
- O protocolo e o JS das páginas estão em inglês (`descriptor`, `box`, `landmarks`, `photo`, `samples`; mensagens
  `reading`, `no-face`, `capture`, `enroll`...).

## Tamanho do app (comentário do app #4)

| Item | Tamanho |
|---|---|
| Modelos faciais (`assets/face`: face-api.txt 1,34 MB, reconhecimento 6,44 MB, landmarks 0,36 MB, detector 0,19 MB, manifestos) | 8,36 MB |
| pdf.js (`assets/pdf`) | 1,41 MB |
| Bundle JS Hermes (`npx expo export --platform android`) | 3,7 MB |
| Export Android completo (bundle + assets) | 13,5 MB |

Mesmo somando o runtime do React Native/Expo (dezenas de MB por ABI), o AAB fica muito abaixo do limite de 200 MB do módulo
base do Google Play e do limite de download do iOS. Não foi feito build de APK/AAB de release nesta etapa.

## Comportamentos conferidos

- Nenhum texto de tela mudou: o multiset de literais `J:` é idêntico ao de a05dc01. Mudaram só chaves e nomes internos,
  rotas, SQL, títulos de teste e a mensagem de desenvolvedor do `useApp`.
- `toBrDate`: ficou a versão que corta em 10 caracteres. As cópias de Documentos e EPI já faziam isso; nas de Espelho e
  Pedidos não muda nada para datas `AAAA-MM-DD`.
- `initials`: o padrão usa maiúsculas e 2 letras (relógio de ponto). A miniatura do RH chama com opção e continua mostrando
  "Md" e "A". O teste que trava "Md" está em `utils/text.test.ts`.
- Achado sem correção (decidir no time): o visor de documentos nunca recebeu a marca de onde assinar. A tela passava
  `marca` e o `PdfModal` lê `mark`, desde antes da ml-7. O comportamento foi mantido; o mapper já entrega a posição como
  `SignatureMark`, se quiserem ligar.
