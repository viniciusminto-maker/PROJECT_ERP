# iOS

O projeto nativo `ios/` não fica no repositório: é gerado do `app.json` pelo `expo prebuild`, como o `android/`.
Configuração do iOS no `app.json`: `ios.bundleIdentifier` (`com.projecterp.pontoapp`), textos de permissão
(câmera, localização) nos plugins e `ITSAppUsesNonExemptEncryption: false`.

## Gerar o app (sem Mac)

GitHub → Actions → **iOS build** → *Run workflow*. No repositório (project-erp-app) o resultado sai
como artefato `projecterp-ponto-ios`; no monorepo, num rascunho de release (envie algo para uma branch `build/ios-*`).
Em uns 15 minutos saem:

| Arquivo | Onde roda |
|---|---|
| `PROJECT_ERP_Ponto_simulador.zip` | Simulador iOS no navegador (Appetize.io: enviar o .zip como está) |
| `PROJECT_ERP_Ponto_ios.ipa` | iPhone real em nuvem de teste (LambdaTest: *Upload*); eles reassinam o app |

O `.ipa` vai **sem assinatura** e não instala num iPhone comum. No simulador a câmera não existe: rosto e QR
só em aparelho.

## iPhone de verdade: TestFlight e App Store

Mesmo caminho do app ProjectErp: as chaves da Apple ficam no **EAS da Expo, conta `acme`**, e o app é assinado pela
equipe Apple (`3XRPT78973`, em `app.json`). Nada de chave no repositório. O certificado de distribuição
da equipe é reaproveitado; o EAS só cria o perfil do PROJECT_ERP Ponto (`com.projecterp.pontoapp`).

### Uma vez só (quem tem acesso à conta Expo `acme` e à conta Apple)

1. Num terminal na pasta do app: `npx eas-cli login` e depois `npx eas-cli init`. Isso liga o projeto à conta
   `acme` e grava o `extra.eas.projectId` no `app.json`; faça commit dessa mudança.
2. `npx eas-cli credentials -p ios`: entre com o Apple ID, escolha *production* e deixe o EAS usar o certificado de
   distribuição que a equipe já tem e criar o perfil do PROJECT_ERP Ponto.
3. `npx eas-cli build -p ios --profile production` e depois `npx eas-cli submit -p ios --latest`: o primeiro envio
   cria o app no App Store Connect e a chave de API de envio (guardada no EAS).
4. Em expo.dev → conta `acme` → *Access tokens*, crie um token e cadastre como segredo **`EXPO_TOKEN`** no
   GitHub (repositório → Settings → Secrets and variables → Actions).

### Depois disso

GitHub → Actions → **iOS TestFlight** → *Run workflow*. O build sai assinado e vai para o TestFlight; os testadores
instalam pelo app TestFlight. Para a App Store, mande a versão para revisão no App Store Connect.
