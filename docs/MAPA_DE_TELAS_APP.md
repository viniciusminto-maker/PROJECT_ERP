# Mapa de telas do APP de ponto (PROJECT_ERP, versão 1.3)

Este arquivo descreve o **APP** do PROJECT_ERP: o aplicativo Android instalado pelo **APK** no **celular** ou **tablet** (também chamado de totem ou quiosque), usado pelos **colaboradores** para bater o ponto e consultar seus dados, pelo **RH** para cadastrar fotos de rosto e pelo **almoxarife/gestor de materiais** para entregar EPI. Ele é diferente do **SITE** (o painel web aberto no computador), descrito em `MAPA_DE_TELAS_SITE.md`. **Só no app:** bater ponto pelo reconhecimento facial, ler o QR do dispositivo, ponto offline com envio depois, assinar documento com o dedo + foto do rosto, buscar pessoa pelo rosto no almoxarifado, almoxarifado offline com fila. **Só no site:** gerar o QR do aparelho (Configurações › Dispositivos (QR)), revogar/reativar aparelho, cadastrar pessoas, publicar documentos e mensagens, tratar o ponto, fechar período, e ver o resultado do NR-1 (tela Risco NR-1). O app só **consulta** o espelho; não trata nada.

---

## [App] Instalar e atualizar o app (APK)

**Onde:** fora do app, no Android (arquivo APK entregue pela empresa).

**Para que serve:** colocar o app de ponto no celular ou tablet. Versão atual: 1.3.

**Botões e campos:** não há tela própria; o app não tem botão de "atualizar" dentro dele.

**Como fazer:**
1. Peça o arquivo APK ao RH ou à TI da empresa.
2. Copie para o aparelho e toque no arquivo.
3. Se o Android pedir, permita instalar apps desta fonte.
4. Abra o app e permita **câmera** e **localização**.
5. Para atualizar: instale o APK novo que a empresa mandar, por cima do antigo.

**Sem internet:** a instalação não depende do servidor; a primeira conexão (QR) precisa de rede.

**Palavras que o usuário pode usar:** instalar app, baixar o aplicativo, APK, atualizar app, versão nova, app do ponto, celular, tablet, totem.

---

## [App] Primeira configuração: escolher o modo do aparelho

**Onde:** primeira tela do app (aparece enquanto o aparelho não está conectado).

**Para que serve:** dizer se o aparelho é de uma pessoa só ou compartilhado por todos.

**Botões e campos:**
- **Celular pessoal**: uma pessoa; fica logada até tocar em Sair.
- **Quiosque**: aparelho da empresa, usado por todos (tablet na parede, totem).
- **Ler QR code**: abre a câmera para ler o QR do dispositivo.
- **ou digite**: campos **Endereço do servidor** e **Token do dispositivo** + botão **Conectar**.

**Como fazer:**
1. Toque em **Celular pessoal** ou **Quiosque** (fica destacado).
2. Toque em **Ler QR code** (ou digite os dados e toque em **Conectar**).
3. O modo escolhido é gravado quando a conexão dá certo; depois só muda pelo menu, com senha de administrador.

**Sem internet:** não conecta; precisa alcançar o servidor uma vez.

**Palavras que o usuário pode usar:** configurar aparelho, primeiro acesso, modo pessoal, modo quiosque, tablet compartilhado, totem, celular próprio.

---

## [App] Conectar o aparelho lendo o QR code

**Onde:** primeira tela › **Ler QR code**. O QR é gerado no site em Configurações › Dispositivos (QR).

**Para que serve:** ligar o aparelho a uma base (empresa) do servidor.

**Botões e campos:**
- Câmera de trás com a moldura do QR.
- **Digitar manualmente**: volta para digitar servidor e token.
- Seta **Voltar**: volta à primeira tela.

**Como fazer:**
1. No computador, abra o QR do dispositivo no site.
2. No app, toque em **Ler QR code** e aponte a câmera.
3. O aparelho vibra, confere o servidor e mostra "Conectado: <empresa>".
4. O app abre na tela inicial.

**Mensagens comuns:** "Esse QR não é de dispositivo" (QR errado); "Servidor não encontrado" (celular fora do mesmo Wi-Fi ou endereço errado); "Token recusado" (dispositivo desativado: gere um novo QR); "Não foi possível abrir a câmera" (libere a permissão de câmera).

**Sem internet:** não conecta.

**Palavras que o usuário pode usar:** ler QR, escanear código, conectar celular, vincular tablet, parear aparelho, QR do dispositivo.

---

## [App] Conectar digitando servidor e token

**Onde:** primeira tela › bloco **ou digite** (ou **Ler QR code** › **Digitar manualmente**).

**Para que serve:** conectar sem câmera.

**Botões e campos:**
- **Endereço do servidor**: ex. http://192.0.2.214:3000.
- **Token do dispositivo**: começa com `dvc_`.
- **Conectar**.

**Como fazer:**
1. Peça à TI o endereço e o token (estão no site, Dispositivos (QR)).
2. Preencha os dois campos e toque em **Conectar** (ou Enter no token).

**Sem internet:** não conecta. Depois de conectado, o app funciona offline.

**Palavras que o usuário pode usar:** digitar token, código do dispositivo, endereço do servidor, IP do servidor, conectar manual.

---

## [App] Tela inicial (menu de início)

**Onde:** abre sozinha quando o app já está conectado; também é para onde o app volta depois de bater o ponto.

**Para que serve:** escolher o que fazer.

**Botões e campos:**
- Topo: nome da empresa, nome do aparelho e botão **⋮** (abre "Este aparelho").
- **ONLINE/OFFLINE**, relógio com data, **GPS** (DISP. ou SEM GPS).
- Nome de quem está logado (no modo pessoal).
- **Marcação de Ponto**: reconhecimento facial para bater o ponto.
- **Espelho**: horas do período.
- **Comprovantes**: pontos batidos.
- **Documentos**: assinar (mostra um número quando há pendentes).
- **Materiais e EPIs**: meus EPIs e almoxarifado (ou arraste o dedo para o lado).
- **Mais opções**: editar fotos com senha, almoxarifado, sincronizar.
- Rodapé **MODO PESSOAL** / **MODO QUIOSQUE** (toque abre "Este aparelho").

**Sem internet:** a tela funciona; mostra OFFLINE.

**Palavras que o usuário pode usar:** tela inicial, início, menu, home, tela principal.

---

## [App] Marcação de Ponto: câmera e reconhecimento facial

**Onde:** tela inicial › **Marcação de Ponto** (tela "Bater Ponto").

**Para que serve:** reconhecer o rosto e registrar o ponto.

**Botões e campos:**
- Seta **Voltar**: volta à tela inicial (para de reconhecer).
- Etiqueta **PESSOAL**/**QUIOSQUE**: abre "Este aparelho".
- Botão **Sincronizar** (setas): baixa faces e envia pontos.
- **⋮**: menu "Este aparelho".
- Faixa de status: "Online — N pessoa(s) prontas" ou "Offline — N pessoa(s) no aparelho".
- Câmera com oval guia e dica embaixo.
- Depois de reconhecer: relógio, cartão com nome, **Folha**, empresa, botão **Registrar Ponto** e **Marcações de hoje** (link **Espelho ›**).

**Como fazer:**
1. Toque em **Marcação de Ponto**.
2. Olhe de frente para a câmera, perto e com boa luz.
3. Ao reconhecer, a borda fica verde e a confirmação com contagem abre sozinha.

**Sem internet:** reconhece com as faces já baixadas no aparelho.

**Palavras que o usuário pode usar:** bater ponto, marcar ponto, registrar ponto, reconhecimento facial, face, câmera, entrada, saída, almoço.

---

## [App] Dicas que aparecem na câmera do ponto

**Onde:** Marcação de Ponto, faixa de texto sobre a câmera.

**Para que serve:** explicar por que ainda não reconheceu.

**Mensagens:**
- "Aproxime o rosto da câmera": rosto pequeno ou longe.
- "Olhe de frente para a câmera, com boa luz": imagem ruim.
- "Confirmando… fique parado" / "Quase lá… fique parado, de frente" / "Conferindo… fique parado": o app lê mais vezes.
- "NN% — precisa de 75%": semelhança abaixo do necessário.
- "Não reconhecido — NN%": rosto não bate com ninguém.
- "Aguardando faces — conecte na rede uma vez": aparelho ainda sem faces baixadas.
- "✓ Ponto já registrado hoje às HH:MM": bateu há menos de 1 minuto; não repete.
- "Rosto de outra pessoa — use Sair no menu para trocar": celular pessoal com outra pessoa logada.

**Sem internet:** as dicas funcionam igual.

**Palavras que o usuário pode usar:** não reconhece, não lê meu rosto, reconhecimento falhou, porcentagem, câmera não reconhece.

---

## [App] Confirmar pelo CPF (rosto parecido)

**Onde:** aparece sozinho na Marcação de Ponto (janela "Confirme pelo CPF").

**Para que serve:** decidir quem é quando o rosto não chegou aos 75% ou é muito parecido com outro (ex.: gêmeos).

**Botões e campos:**
- Campo de CPF (000.000.000-00).
- **Confirmar**: confere o CPF com as pessoas parecidas.
- **Cancelar**: fecha; o app espera uns 20 s antes de pedir de novo.

**Como fazer:**
1. Fique uns segundos na frente da câmera; se não confirmar, a janela abre.
2. Digite o CPF e toque em **Confirmar**.
3. Se conferir, segue para a confirmação do ponto.

**Mensagens:** "CPF não confere com os rostos reconhecidos"; "Rosto não confirmado e sem CPF cadastrado: cadastre o CPF no site".

**Sem internet:** funciona (o aparelho guarda só o código embaralhado do CPF, não o CPF aberto).

**Palavras que o usuário pode usar:** pediu CPF, digitar CPF, rosto parecido, gêmeos, não reconheceu direito.

---

## [App] Mensagem do RH antes do ponto

**Onde:** Marcação de Ponto, logo depois de reconhecer (janela "Mensagem para você").

**Para que serve:** mostrar recados do RH para o colaborador antes da contagem.

**Botões e campos:**
- Texto da mensagem e barra de tempo ("Fecha sozinha em N s").
- **OK, li a mensagem**: fecha e marca como lida.

**Como fazer:**
1. Leia a mensagem.
2. Toque em **OK, li a mensagem** (ou espere fechar sozinha; conta como vista).
3. A contagem do ponto começa em seguida.

**Sem internet:** mostra as últimas mensagens guardadas no aparelho; a confirmação de leitura só vai com internet.

**Palavras que o usuário pode usar:** recado do RH, aviso, mensagem no ponto, comunicado.

---

## [App] Confirmação do ponto: contagem, Cancelar e Registrar agora

**Onde:** Marcação de Ponto, depois do reconhecimento (e da mensagem do RH, se houver).

**Para que serve:** dar 4 segundos para a pessoa conferir e desistir se quiser.

**Botões e campos:**
- Foto, nome e empresa/vínculo.
- Relógio correndo com a data ("horário do celular").
- Círculo com a contagem (4 s).
- "Último ponto: hoje às HH:MM" (ou "Primeiro ponto registrado neste aparelho").
- Aviso de documentos para assinar, se houver.
- **Cancelar**: não registra (bip grave, mensagem "Cancelado").
- **Registrar agora**: registra sem esperar.

**Como fazer:**
1. Confira nome e vínculo.
2. Espere a contagem ou toque em **Registrar agora**.
3. Para desistir, toque em **Cancelar**.

Sair da frente da câmera durante a contagem não cancela; só o botão Cancelar.

**Sem internet:** funciona; o ponto fica guardado no aparelho.

**Palavras que o usuário pode usar:** contagem, cancelar ponto, desistir, bati errado, confirmar ponto.

---

## [App] Escolher o vínculo (duplo vínculo)

**Onde:** janela "Registrar ponto em:" na Marcação de Ponto; janela "Qual vínculo você quer consultar?" no Espelho, Comprovantes, Documentos e Meus EPIs.

**Para que serve:** quem tem mais de um vínculo (mesmo CPF em duas empresas ou duas Folhas) escolhe onde o ponto entra ou qual vínculo consultar.

**Botões e campos:**
- Um botão por vínculo: número do vínculo, empresa, CNPJ, cargo e **Folha**.
- **Cancelar**: não registra (ou volta ao início, nas consultas).
- Nas consultas: cartão do vínculo atual com botão **Trocar**.
- No cartão da Marcação de Ponto: chip com o vínculo (toque para trocar).

**Como fazer:**
1. Toque no vínculo certo.
2. Para mudar depois: **Trocar** na tela de consulta, ou menu **⋮** › **Trocar vínculo**.

**Sem internet:** funciona.

**Palavras que o usuário pode usar:** duplo vínculo, dois empregos, duas empresas, duas Folhas, trocar empresa, vínculo errado.

---

## [App] Ponto registrado e Marcações de hoje

**Onde:** Marcação de Ponto, depois da contagem.

**Para que serve:** mostrar que o ponto foi gravado e listar os pontos do dia.

**Botões e campos:**
- Janela **Ponto registrado** com hora, data ("horário do celular") e nome; vibra e toca dois bipes. Depois de uns 2 s o app volta à tela inicial.
- **Marcações de hoje**: cada ponto com hora e situação: **Registrado** (com NSR ou "No servidor"), **Aguardando envio** ("Salvo no aparelho") ou **Falha no envio** (com o motivo).
- Link **Espelho ›**.

**Sem internet:** o ponto aparece como **Aguardando envio** e vai sozinho quando a rede voltar.

**Palavras que o usuário pode usar:** ponto registrado, deu certo, confirmação, batidas de hoje, minhas marcações, NSR.

---

## [App] Data e hora automáticas obrigatórias

**Onde:** aparece na Marcação de Ponto quando o Android está com data/hora manual (janela "Ative a data e hora automáticas").

**Para que serve:** o ponto só vale com a data e hora da rede ligadas no celular, para ninguém mexer no relógio.

**Botões e campos:**
- **Abrir ajustes de data e hora**: abre a tela do Android.
- **Agora não**: fecha; o ponto não é registrado.

**Como fazer:**
1. Toque em **Abrir ajustes de data e hora**.
2. Ligue "Data e hora automáticas" (ou "Usar hora fornecida pela rede").
3. Volte ao app e bata o ponto de novo.

**Sem internet:** a exigência continua; a opção do Android funciona pela rede da operadora.

**Palavras que o usuário pode usar:** hora errada, relógio errado, data automática, não deixa bater ponto, ajustar hora do celular.

---

## [App] Localização (GPS) na batida

**Onde:** automático em cada ponto; o estado aparece na tela inicial (**GPS: DISP.** ou **SEM GPS**).

**Para que serve:** guardar o local da batida junto com o ponto.

**Como funciona:**
1. Durante a contagem o app pede a posição (até 4 s).
2. Sem permissão ou sem sinal, o ponto vai **sem local**; o GPS nunca impede o ponto.
3. Para liberar: permita "Localização" para o app nas configurações do Android.

**Sem internet:** o GPS funciona sem internet; o local vai junto quando o ponto for enviado.

**Palavras que o usuário pode usar:** GPS, localização, local do ponto, geolocalização, sem GPS.

---

## [App] Bater ponto sem internet e sincronização

**Onde:** Marcação de Ponto (botão **Sincronizar** no topo) e menu **⋮** › **Sincronizar agora**.

**Para que serve:** o app bate ponto offline e envia depois.

**Como funciona:**
1. Sem rede, o ponto fica guardado no aparelho como **Aguardando envio**.
2. O app tenta enviar sozinho a cada 15 s e quando a rede volta (aviso "Online").
3. Enviado, o ponto recebe o **NSR** e o comprovante completo.
4. As faces, vínculos e cadastros são atualizados a cada 60 min ou ao tocar em **Sincronizar**.
5. Se o servidor recusar um ponto, ele fica como **Falha no envio** com o motivo; os outros seguem.

**Sem internet:** reconhecer e bater ponto funcionam; não funcionam o PDF do comprovante, o PDF do espelho e os Documentos.

**Palavras que o usuário pode usar:** offline, sem internet, sem sinal, sincronizar, enviar pontos, ponto pendente, ponto não subiu, atualizar faces.

---

## [App] Confirmar a face para consultar dados

**Onde:** ao abrir **Espelho**, **Comprovantes**, **Documentos** ou **Meus EPIs** (tela "Confirme sua face").

**Para que serve:** só o dono vê os próprios dados.

**Botões e campos:**
- Câmera pequena com dicas ("Olhe para a câmera", "Confirmando… fique parado").
- **Consultar pelo CPF** (Espelho, Documentos) ou **Entrar pelo CPF** (Meus EPIs). Comprovantes não tem essa opção.
- **Voltar**.

**Como fazer:**
1. Olhe para a câmera até reconhecer.
2. Duplo vínculo: escolha o vínculo.
3. Se acabou de ser reconhecido (últimos 5 s), abre direto.

No celular pessoal só o titular consulta: "Rosto de outra pessoa. Só o titular deste celular pode consultar."

**Sem internet:** o reconhecimento funciona.

**Palavras que o usuário pode usar:** confirmar rosto, ver meus dados, consultar, não abre espelho.

---

## [App] Consultar pelo CPF (sem ler o rosto)

**Onde:** tela "Confirme sua face" › **Consultar pelo CPF** / **Entrar pelo CPF**.

**Para que serve:** entrar na consulta quando a câmera não reconhece.

**Botões e campos:** campo de CPF, **Entrar**, **Cancelar**.

**Como fazer:**
1. Toque em **Consultar pelo CPF**.
2. Digite o CPF e toque em **Entrar**.

**Mensagens:** "Este CPF não é do titular deste celular" (modo pessoal); "Sem internet e CPF não encontrado neste aparelho".

**Sem internet:** confere com os CPFs embaralhados das pessoas do aparelho.

**Palavras que o usuário pode usar:** entrar com CPF, consultar com CPF, câmera não funciona, sem rosto.

---

## [App] Comprovantes (lista de pontos batidos)

**Onde:** tela inicial › **Comprovantes** (confirma a face antes).

**Para que serve:** ver o comprovante de cada ponto batido neste aparelho.

**Botões e campos:**
- Cartão do vínculo com **Trocar** (duplo vínculo).
- Um cartão por ponto, do mais novo ao mais antigo, com selo: **NSR nnn**, **ENVIADO**, **PENDENTE** ou **FALHA**.
- Ponto ainda não enviado: data, colaborador, vínculo, chave local e "Comprovante: sai com o NSR, ao enviar".
- **Comprovante completo (PDF)** / **PDF assinado**: abre o PDF.

**Como fazer:**
1. Abra **Comprovantes** e confirme o rosto.
2. Toque no botão de PDF do ponto desejado.

Mostra só os pontos batidos **neste aparelho**.

**Sem internet:** a lista aparece; o PDF precisa de internet ("Sem conexão: o PDF do comprovante precisa de internet").

**Palavras que o usuário pode usar:** comprovante, recibo do ponto, ticket, prova do ponto, NSR, ponto pendente.

---

## [App] Comprovante completo (Portaria 671) e PDF assinado

**Onde:** Comprovantes › cartão de um ponto já enviado › botão **PDF assinado**.

**Para que serve:** comprovante oficial do registro de ponto (REP-P, Portaria 671, art. 79).

**O que aparece no cartão:** título, hora, **NSR**, data e hora, **Empregador**, **CNPJ/CPF**, **CNO/CAEPF** (se houver), **Local**, **Trabalhador**, **CPF**, **Registro INPI**, **Hash SHA-256**.

**Botões do PDF:** **−** e **+** (zoom), **Salvar / compartilhar** (WhatsApp, e-mail, Drive, Arquivos). O subtítulo diz "assinado (ICP-Brasil)" ou "sem assinatura".

**Como fazer:**
1. Toque em **PDF assinado** (ou **Comprovante completo (PDF)**).
2. Role com o dedo; use **+** para ampliar.
3. Toque em **Salvar / compartilhar**.

**Sem internet:** o cartão com os dados aparece; o PDF precisa de internet.

**Palavras que o usuário pode usar:** comprovante completo, comprovante oficial, Portaria 671, PDF do ponto, hash, assinatura digital, ICP-Brasil, mandar comprovante no WhatsApp.

---

## [App] Espelho de ponto: períodos e totais

**Onde:** tela inicial › **Espelho** (ou **Espelho ›** em Marcações de hoje). Confirma a face antes. Título "Meu Espelho".

**Para que serve:** ver a mesma apuração do site (só leitura).

**Botões e campos:**
- Cartão do vínculo com **Trocar** (duplo vínculo).
- **‹** período apurado anterior; **›** período mais recente.
- Datas do período (toque): lista **Períodos** (o atual "aberto, em apuração" e os apurados do histórico de fechamento).
- **Totais do período**: Faltas (dias), Dias abonados, colunas do espelho e outros totais.
- **Férias, afastamentos e atestados**.

**Como fazer:**
1. Abra o Espelho (abre no período atual).
2. Use **‹ ›** ou toque nas datas para outro período.

**Sem internet:** mostra a última cópia guardada ("Sem conexão: mostrando a última cópia"); sem cópia: "Offline e sem cópia deste período".

**Palavras que o usuário pode usar:** espelho, folha de ponto, cartão de ponto, apuração, minhas horas, horas extras, faltas, período.

---

## [App] Espelho: banco de horas e dia a dia

**Onde:** Espelho, abaixo dos períodos.

**Para que serve:** ver o saldo e o cálculo de cada dia.

**Botões e campos:**
- **Banco de horas**: Saldo anterior, Créditos, Débitos, Saldo atual (e a conta).
- **Dia a dia**: cada dia com batidas, jornada, eventos e situação (OK, Falta, Alerta, Folga, Feriado, Férias, Afastamento, Desligado, Não calculado, Abonado).
- Batida incluída no tratamento aparece destacada; **F.M.** = falta de marcação; "sem marcação".
- Toque no dia: abre o detalhe (Colunas do espelho, Eventos calculados, Abono, Batidas com a origem, Jornada, Horário, Atividade, Parâmetro).
- **Ver / baixar em PDF**.

**Sem internet:** igual à seção anterior (última cópia).

**Palavras que o usuário pode usar:** banco de horas, saldo, horas positivas, horas negativas, dia abonado, atestado, detalhe do dia, cálculo do dia.

---

## [App] Espelho em PDF

**Onde:** Espelho › **Ver / baixar em PDF**.

**Para que serve:** abrir o espelho do período em PDF para guardar ou mandar.

**Botões e campos:** **−** / **+** (zoom), **Salvar / compartilhar**, seta **Voltar**.

**Como fazer:**
1. Escolha o período no Espelho.
2. Toque em **Ver / baixar em PDF**.
3. Toque em **Salvar / compartilhar**.

**Sem internet:** não funciona ("Sem conexão: o PDF precisa de internet").

**Palavras que o usuário pode usar:** baixar espelho, PDF do espelho, imprimir espelho, mandar espelho.

---

## [App] Documentos para assinar (lista)

**Onde:** tela inicial › **Documentos** (confirma a face antes). O número no botão mostra quantos faltam. A confirmação do ponto também avisa "Você tem N documento(s) para assinar".

**Para que serve:** ver e assinar documentos que o RH publicou (ex.: espelho do período, comunicados).

**Botões e campos:**
- Cartão do vínculo com **Trocar** (duplo vínculo).
- **Para assinar (N)**: itens com selo **Assinar**.
- **Assinados**: itens com selo **Assinado** e a data.
- "Tudo assinado." quando não há pendentes.

**Como fazer:**
1. Abra **Documentos**.
2. Toque no documento para ler e assinar.

**Sem internet:** não funciona ("Os documentos precisam de internet").

**Palavras que o usuário pode usar:** documentos, assinar documento, termo, assinatura, espelho para assinar, pendências.

---

## [App] Assinar um documento (assinatura + foto)

**Onde:** Documentos › tocar no documento.

**Para que serve:** assinar com o dedo e confirmar com uma foto do rosto, conferida com o rosto cadastrado.

**Botões e campos:**
- Visualizador: **−**/**+**, botão de nuvem (**Salvar / compartilhar**), **Assinar**. No PDF aparece a marca "✍ Sua assinatura" onde ela vai.
- Tela **Sua assinatura**: quadro para o dedo, **Limpar**, **Continuar: foto**.
- Câmera: **Cancelar** e botão redondo (tira a foto e assina).

**Como fazer:**
1. Leia até o fim e toque em **Assinar**.
2. Assine com o dedo acima da linha; **Continuar: foto**.
3. Olhe para a câmera (só você na foto) e toque no botão redondo.
4. Aparece "Documento assinado". Assinados ganham **Salvar / compartilhar**.

**Sem internet:** não funciona.

**Palavras que o usuário pode usar:** assinar, assinatura digital, assinar com o dedo, selfie, foto para assinar.

---

## [App] NR-1 (risco psicossocial pela feição)

**Onde:** não tem tela no app. Funciona escondido na Marcação de Ponto, só para empresas com o NR-1 ligado.

**Para que serve:** durante a contagem do ponto, o app mede números da feição do rosto (boca, olhos, sobrancelhas) e manda junto com a batida. O índice é calculado e mostrado **só no site** (tela Risco NR-1), para o RH/SESMT.

**Como funciona:**
1. Empresa com NR-1 desligado: ponto normal, nada da feição é medido.
2. Ligado: mede durante a contagem; nenhuma foto é enviada, só números.
3. Ponto cancelado não gera leitura. Não bloqueia o ponto e não é diagnóstico.

**Sem internet:** a medida fica com o ponto e vai quando ele for enviado.

**Palavras que o usuário pode usar:** NR-1, risco psicossocial, saúde mental, feição, humor, estresse, cansaço.

---

## [App] Mais opções

**Onde:** tela inicial › **Mais opções**.

**Para que serve:** atalhos de RH, almoxarifado e do aparelho.

**Botões e campos:**
- **🔒 Editar fotos (RH)**: abre o Cadastro de faces (pede usuário e senha do site).
- **🔒 Almoxarifado (Materiais e EPIs)**: abre o login do almoxarifado.
- **Sincronizar agora**: baixa faces e envia pontos pendentes.
- **Este aparelho**: abre o menu do aparelho.
- **Fechar**.

**Sem internet:** os itens abrem; cada um tem suas regras offline.

**Palavras que o usuário pode usar:** mais opções, opções, configurações, editar fotos, almoxarifado.

---

## [App] Menu "Este aparelho" (configurações do aparelho)

**Onde:** botão **⋮** na tela inicial ou na Marcação de Ponto; ou etiqueta do modo; ou Mais opções › **Este aparelho**.

**Para que serve:** configurações do celular/tablet.

**Botões e campos:**
- **Servidor**: endereço usado (só leitura).
- **Sincronizar agora**.
- **Cadastro de faces (RH)**.
- **Trocar vínculo** (só para quem tem duplo vínculo e está logado).
- **🔒 Modo quiosque: LIGADO/desligado** (pede senha de administrador).
- **🔒 Sair** (celular pessoal, pede senha de administrador).
- **🔒 Desconectar aparelho** (pede senha de administrador).
- **Fechar**.

**Sem internet:** funciona; a senha de administrador é conferida no aparelho.

**Palavras que o usuário pode usar:** configurações, ajustes, menu do aparelho, três pontinhos, servidor, trocar modo.

---

## [App] Senha de administrador

**Onde:** janela "🔒 Senha de administrador" ao trocar o modo, Sair ou Desconectar.

**Para que serve:** impedir que o colaborador mude o aparelho sozinho.

**Botões e campos:** **Usuário**, **Senha**, **Confirmar**, **Cancelar**. Se o usuário usa autenticador, pede o código de 6 dígitos.

**Como fazer:**
1. Digite o login e a senha de qualquer usuário ativo do site **desta base**.
2. Toque em **Confirmar**.

**Mensagens:** "Este usuário é de outra base"; "Usuário não encontrado nesta base".

**Sem internet:** confere com a lista de usuários baixada na última sincronização ("Sem internet e sem a lista de usuários: conecte uma vez para sincronizar").

**Palavras que o usuário pode usar:** senha do administrador, senha do RH, login do site, autenticador, código de 6 dígitos.

---

## [App] Modo quiosque e modo pessoal

**Onde:** menu **⋮** › **🔒 Modo quiosque**. O modo atual aparece na etiqueta **PESSOAL**/**QUIOSQUE** e no rodapé.

**Para que serve:**
- **Pessoal**: uma pessoa; continua logada até **Sair**; outro rosto não troca. Para bater ponto precisa ser reconhecida de novo.
- **Quiosque**: reconhece qualquer pessoa, troca sozinho e desloga uns 5 s depois que o rosto sai da câmera; ninguém fica salvo.

**Como fazer:**
1. Menu **⋮** › **🔒 Modo quiosque**.
2. Confirme a pergunta.
3. Digite a senha de administrador.

**Sem internet:** funciona.

**Palavras que o usuário pode usar:** modo quiosque, totem, tablet da portaria, modo pessoal, celular compartilhado, várias pessoas no mesmo celular.

---

## [App] Sair (trocar a pessoa no celular pessoal)

**Onde:** menu **⋮** › **🔒 Sair** (só aparece no modo pessoal com alguém logado).

**Para que serve:** tirar a pessoa logada para outra usar o celular.

**Como fazer:**
1. Toque em **🔒 Sair** e confirme.
2. Digite a senha de administrador.
3. Aparece "Você saiu"; a próxima pessoa se identifica pelo rosto.

**Sem internet:** funciona.

**Palavras que o usuário pode usar:** sair, deslogar, trocar de pessoa, outra pessoa, logout.

---

## [App] Desconectar aparelho

**Onde:** menu **⋮** › **🔒 Desconectar aparelho**.

**Para que serve:** apagar os dados locais e voltar à tela de conexão (para ligar a outra base ou a um novo QR).

**Como fazer:**
1. Toque em **🔒 Desconectar aparelho** e digite a senha de administrador.
2. Confirme. Se houver pontos não enviados, o app avisa: "N ponto(s) ainda não foram enviados ao servidor e serão perdidos".
3. Leia o QR de novo.

Antes de desconectar, sincronize com internet para não perder pontos.

**Sem internet:** desconecta, mas os pontos pendentes são perdidos.

**Palavras que o usuário pode usar:** desconectar, resetar app, trocar servidor, trocar empresa, apagar dados, novo QR.

---

## [App] Aparelho desativado (revogado) no site

**Onde:** faixa de status da Marcação de Ponto.

**Para que serve:** avisar que o administrador revogou o aparelho no site.

**O que aparece:** "Aparelho desativado no painel — pontos guardados no celular. Menu › Desconectar e leia um novo QR."

**Como fazer:**
1. Os pontos continuam sendo guardados no aparelho; o app não desloga sozinho.
2. Se o site **reativar** o aparelho, o app volta a enviar sozinho.
3. Se não, gere um novo QR no site, use **Desconectar aparelho** (sincronize antes, se possível) e conecte de novo.

**Sem internet:** os pontos ficam guardados.

**Palavras que o usuário pode usar:** aparelho bloqueado, revogado, desativado, token recusado, pontos não sobem.

---

## [App] Cadastro de faces (RH): entrar

**Onde:** tela inicial › **Mais opções** › **🔒 Editar fotos (RH)**; ou menu **⋮** › **Cadastro de faces (RH)**.

**Para que serve:** o RH cadastra, troca ou remove a foto do rosto dos colaboradores pelo próprio app.

**Botões e campos:** **Usuário**, **Senha**, **Entrar** (mesmo login do site; pode pedir o código do autenticador). Depois de entrar, botão de sair no topo.

**Como fazer:**
1. Digite usuário e senha do site e toque em **Entrar**.
2. A sessão acaba ao sair desta tela.

**Sem internet:** entra se este usuário já entrou uma vez com internet neste aparelho (vale 30 dias).

**Palavras que o usuário pode usar:** cadastrar rosto, cadastrar face, foto do colaborador, editar fotos, biometria facial.

---

## [App] Cadastro de faces: lista e busca

**Onde:** Cadastro de faces, depois de entrar.

**Botões e campos:**
- Busca por **Nome, crachá ou CPF** + botão **›**.
- Filtros **Todos**, **Com foto**, **Sem foto** (com a contagem).
- Grade de pessoas ativas com bolinha: verde = face válida, amarela = foto sem rosto reconhecível, vermelha = sem foto.
- **Carregar mais**.

**Como fazer:**
1. Use **Sem foto** para ver quem falta.
2. Toque na pessoa para abrir a ficha.

**Sem internet:** usa a lista de ativos guardada no aparelho.

**Palavras que o usuário pode usar:** quem está sem foto, buscar colaborador, procurar crachá, lista de faces.

---

## [App] Cadastro de faces: tirar a foto

**Onde:** Cadastro de faces › tocar na pessoa.

**Botões e campos:**
- Ficha: foto, nome, crachá, cargo, empresa e situação ("Face cadastrada — vale para o reconhecimento", "Foto sem rosto reconhecível — tire outra", "Sem face cadastrada").
- **Cadastrar foto** / **Tirar nova foto (câmera da frente)**, **Usar câmera de trás**, **Remover foto**, **Voltar para a lista**.
- Câmera: **Cancelar**, botão redondo, **Virar**.

**Como fazer:**
1. Centralize o rosto no círculo e toque no botão redondo.
2. Siga as poses: de frente, esquerda, direita, queixo para cima, para baixo, sorriso.
3. Na janela "Salvar esta foto?", toque **Salvar foto** ou **Tirar outra** (menos de 6 vetores: tente com mais luz).
4. "Foto salva — já vale para o reconhecimento".

Só uma pessoa pode aparecer na foto.

**Palavras que o usuário pode usar:** tirar foto do rosto, recadastrar face, poses, vetores, foto ruim.

---

## [App] Cadastro de faces: rosto parecido e remover foto

**Onde:** Cadastro de faces, ao salvar ou na ficha da pessoa.

**Para que serve:** evitar que o rosto de uma pessoa reconheça outra.

**Botões e campos:**
- Janela **Rosto parecido com outra pessoa**: **Não salvar** ou **São pessoas diferentes (gêmeos): salvar**.
- **Remover foto**: a pessoa deixa de ser reconhecida até cadastrar outra.

**Como fazer:**
1. Confira se a foto é do colaborador certo.
2. Só use "gêmeos: salvar" se forem mesmo pessoas diferentes.

**Sem internet:** a trava de rosto parecido funciona; **Remover foto** precisa de internet.

**Palavras que o usuário pode usar:** gêmeos, rosto igual, apagar foto, excluir face, foto duplicada.

---

## [App] Cadastro de faces sem internet

**Onde:** Cadastro de faces, entrando sem rede (aparece "SEM INTERNET (as fotos vão na fila)").

**Para que serve:** cadastrar rostos em lugares sem sinal.

**Como funciona:**
1. Precisa ter entrado com internet neste aparelho nos últimos 30 dias (o app guarda a senha embaralhada e a lista de ativos).
2. A foto tirada já vale na hora para o reconhecimento **deste** aparelho.
3. Quando a rede volta, a foto é enviada ao servidor sozinha (uma por pessoa; a mais nova substitui).
4. Se cair a rede na hora de salvar, a foto vai para a fila.

**Não funciona offline:** remover foto; entrar com usuário que nunca entrou com internet no aparelho.

**Palavras que o usuário pode usar:** cadastrar sem internet, foto offline, fila de fotos.

---

## [App] Materiais e EPIs (menu do EPI)

**Onde:** tela inicial › **Materiais e EPIs**, ou arraste o dedo da direita para a esquerda na tela inicial (arraste para o outro lado para voltar).

**Para que serve:** reunir o EPI do colaborador e as funções do almoxarifado.

**Botões e campos:**
- **Meus EPIs**: o que está comigo, termos (pelo rosto).
- **Almoxarifado** (🔒 login do portal ou rosto do gestor): **Entregar**, **Pendentes**, **Devolução**, **Descarte**, **Inventário**, **Painel**, **Apuração**, **Materiais**.
- Logado: "🔓 <usuário>" com botão **Sair**.

**Sem internet:** abre; cada função tem suas regras offline.

**Palavras que o usuário pode usar:** EPI, materiais, almoxarifado, equipamento de proteção, uniforme, ferramenta.

---

## [App] Meus EPIs (colaborador)

**Onde:** Materiais e EPIs › **Meus EPIs** (confirma a face ou **Entrar pelo CPF**).

**Para que serve:** o colaborador vê o que está com ele e baixa os termos.

**Botões e campos:**
- **Comigo agora**: item, quantidade, CA, data de recebimento e selo de troca ("troca dd/mm" ou "trocar já"). Toque no item: detalhes (foto, CA, validade, fabricante, troca).
- **Minhas entregas e devoluções**: cada movimento com botão **Termo** (concluído) ou "aguardando retirada"/"em trânsito".
- **Almoxarifado (gestor de materiais)**: só para quem é gestor.
- Para pedir material, fale com o almoxarifado ou com o gestor.

**Sem internet:** mostra a última versão guardada.

**Palavras que o usuário pode usar:** meus EPIs, o que está comigo, minha bota, troca de EPI, validade do CA, termo de entrega.

---

## [App] Termo de EPI do colaborador

**Onde:** Meus EPIs › **Termo** em uma entrega ou devolução concluída.

**Para que serve:** ver e guardar o termo assinado da entrega/devolução.

**Botões e campos:** **−**/**+** (zoom), **Salvar / compartilhar**, seta **Voltar**.

**Como fazer:**
1. Toque em **Termo**.
2. Toque em **Salvar / compartilhar** para mandar por WhatsApp, e-mail ou guardar em Arquivos.

**Sem internet:** abre se o termo já foi guardado no aparelho (o app guarda os 15 mais recentes quando tem internet).

**Palavras que o usuário pode usar:** termo de EPI, termo de responsabilidade, comprovante de entrega, PDF do termo.

---

## [App] Almoxarifado: entrar (login do portal ou gestor pelo rosto)

**Onde:** Materiais e EPIs › qualquer botão do Almoxarifado; ou Mais opções › **🔒 Almoxarifado**.

**Para que serve:** liberar as funções do almoxarife.

**Botões e campos:**
- Janela "Como você quer entrar?": **Login do portal** (usuário e senha do site) ou **Sou gestor de materiais** (entrar pelo rosto).
- Tela de login: **Usuário**, **Senha**, **Entrar**.

**Como fazer:**
1. Escolha **Login do portal** e digite usuário e senha; ou **Sou gestor de materiais** e olhe para a câmera.
2. Fica logado enquanto estiver no EPI; ao voltar para a tela de início, sai.

Modo gestor confirma entregas só pela leitura facial.

**Sem internet:** login do portal funciona se o usuário já entrou com internet neste aparelho (30 dias); gestor usa os dados baixados.

**Palavras que o usuário pode usar:** login do almoxarifado, almoxarife, gestor de materiais, entrar no EPI.

---

## [App] Almoxarifado: abas

**Onde:** tela "Almoxarifado · Materiais e EPIs", depois de entrar.

**Botões e campos:** abas **Pendentes**, **Nova entrega**, **Devolução**, **Painel**, **Apuração**, **Materiais**, **Inventário**, **Descarte**. Subtítulo: "Logado como <usuário>" ou "Gestor de materiais: <nome>" (e "· sem internet"). Seta **Voltar**: volta ao menu do EPI.

**Sem internet:** funcionam **Pendentes**, **Nova entrega**, **Devolução**, **Inventário** e **Descarte**. **Painel**, **Apuração** e **Materiais** precisam de internet.

**Palavras que o usuário pode usar:** abas do almoxarifado, requisição, entrega, devolução, estoque.

---

## [App] Almoxarifado: Pendentes

**Onde:** Almoxarifado › aba **Pendentes**.

**Para que serve:** listar as requisições de entrega aguardando retirada (inclusive as feitas pelo app).

**Botões e campos:**
- **Buscar pelo rosto**: filtra só as requisições da pessoa na frente da câmera; depois **<nome> · mostrar todas** tira o filtro.
- Cada requisição: nome, código, itens, data ("pedido pelo app") e botão **Entregar**.

**Como fazer:**
1. Ache a requisição (ou use **Buscar pelo rosto**).
2. Toque em **Entregar**: abre **De qual estoque sai?** com o saldo de cada item em cada almoxarifado (verde dá, vermelho falta); toque no estoque.
3. Confirme (leitura facial ou senha, depois assinatura).

**Sem internet:** funciona com a lista baixada; entregas feitas offline aparecem como "no aparelho".

**Palavras que o usuário pode usar:** requisições pendentes, pedidos de EPI, aguardando retirada, entregar requisição.

---

## [App] Almoxarifado: buscar pessoa pelo rosto

**Onde:** Almoxarifado › **Pendentes** ou **Nova entrega** › **Buscar pelo rosto**.

**Para que serve:** achar o colaborador sem digitar o nome.

**Como fazer:**
1. Toque em **Buscar pelo rosto** e tire a foto do rosto (botão **Tirar foto**).
2. Se a leitura for segura e houver um vínculo só, a pessoa é escolhida direto ("Encontrado: <nome> (NN%)").
3. Senão aparece "Quem é?" com os rostos mais parecidos e a porcentagem; toque na pessoa/vínculo (empresa e **Folha**).

**Mensagens:** "Os rostos ainda não foram baixados neste aparelho"; "Ninguém parecido… Busque pelo nome ou crachá".

**Sem internet:** funciona (compara com os rostos guardados no aparelho).

**Palavras que o usuário pode usar:** achar pelo rosto, reconhecer colaborador, buscar pela face, identificar pessoa.

---

## [App] Almoxarifado: Nova entrega

**Onde:** Almoxarifado › aba **Nova entrega** (ou menu do EPI › **Entregar**).

**Para que serve:** montar uma entrega do zero para qualquer colaborador.

**Botões e campos:**
- Campo **Nome ou crachá do colaborador** e **Buscar pelo rosto**.
- Cartão da pessoa com **Trocar** ("sem face cadastrada" se for o caso).
- **De qual estoque sai?**: um botão por almoxarifado (com um só, já vem escolhido). Escolhido o estoque, cada item mostra "neste estoque: N" em verde (dá) ou vermelho (falta); sem estoque escolhido mostra o total.
- **Itens da função** (perfil do cargo; itens com troca vencida ou nunca recebidos já vêm com 1) e **Outros itens** com busca.
- **−**/**+** por item; toque na foto do item para ver detalhes.
- **Só salvar a requisição**: fica em Pendentes.
- **Entregar agora**.

**Como fazer:**
1. Ache a pessoa pelo nome, crachá ou rosto.
2. Toque no estoque de onde sai (no alto) e ajuste as quantidades.
3. **Entregar agora** e confirme.

**Sem internet:** funciona; vai para a fila.

**Palavras que o usuário pode usar:** nova requisição, entregar EPI, montar pedido, dar material.

---

## [App] Almoxarifado: confirmar a entrega (rosto ou senha, fotos)

**Onde:** depois de **Entregar** / **Entregar agora** / **Devolver com foto** / **Descartar com foto**.

**Botões e campos:**
- Janela de confirmação: **Leitura facial** (foto do colaborador conferida com o cadastro + foto do item) ou **Senha do almoxarifado** (senha do site). No modo gestor: só **Abrir a câmera**.
- **Cancelar** / **Deixar pendente**.
- Câmera: **Cancelar**, **Tirar foto**, depois **Tirar foto do item** (câmera de trás) ou **Pular foto do item**.

**Como fazer:**
1. Escolha **Leitura facial**.
2. Enquadre o rosto e toque em **Tirar foto** ("✓ Rosto lido").
3. Mostre o item e toque em **Tirar foto do item** (opcional).
4. Siga para a assinatura.

Nada é criado se cancelar no meio.

**Sem internet:** funciona; a senha é conferida no aparelho e nunca guardada na fila.

**Palavras que o usuário pode usar:** confirmar entrega, foto do EPI, foto do colaborador, senha do almoxarife.

---

## [App] Almoxarifado: assinatura do termo e sucesso

**Onde:** depois das fotos ou da senha, em entrega, devolução e descarte.

**Botões e campos:**
- Tela **Assinatura do termo**: quadro para o dedo, **Limpar**, **Confirmar entrega/devolução/descarte**.
- Janela de sucesso ("EPI entregue com sucesso!", "Devolução registrada com sucesso!", "Descarte registrado com sucesso!" ou "Guardado no aparelho"), com bip e vibração.
- **Ver e compartilhar o termo** (ou **Ver o comprovante (provisório)** offline) e **OK**.

**Como fazer:**
1. O colaborador (ou o responsável pelo descarte) assina com o dedo.
2. Toque em **Confirmar …**.
3. Toque em **Ver e compartilhar o termo** se quiser mandar o PDF.

Sem assinatura o termo não é concluído.

**Palavras que o usuário pode usar:** assinar termo, termo de entrega, assinatura do colaborador.

---

## [App] Almoxarifado: Devolução

**Onde:** Almoxarifado › aba **Devolução**.

**Para que serve:** receber de volta o que está com a pessoa.

**Botões e campos:**
- Campo **Nome ou crachá do colaborador**.
- **Está com a pessoa**: itens com **−**/**+** (até o saldo).
- **Motivo** (alguns marcam "não volta ao estoque").
- **Almoxarifado**.
- **Devolver tudo** e **Devolver com foto**.

**Como fazer:**
1. Ache a pessoa.
2. Marque as quantidades (ou **Devolver tudo**), o motivo e o almoxarifado.
3. **Devolver com foto**, confirme e colete a assinatura.

**Sem internet:** funciona; vai para a fila.

**Palavras que o usuário pode usar:** devolver EPI, receber de volta, desligamento, troca de EPI, devolução.

---

## [App] Almoxarifado: Descarte

**Onde:** Almoxarifado › aba **Descarte**.

**Para que serve:** tirar itens do estoque (danificado, vencido etc.) com termo de descarte.

**Botões e campos:**
- **Almoxarifado**, **Motivo**.
- **Responsável pelo descarte**: busca por nome ou crachá (no modo gestor é o próprio gestor).
- **Procurar item** e lista com estoque e **−**/**+**.
- **Descartar com foto** (vermelho).

**Como fazer:**
1. Escolha almoxarifado, motivo e responsável.
2. Marque as quantidades.
3. **Descartar com foto**: foto do responsável, foto do item e assinatura.

**Sem internet:** funciona; vai para a fila.

**Palavras que o usuário pode usar:** descartar, jogar fora, baixa de estoque, perda, item estragado.

---

## [App] Almoxarifado: Inventário

**Onde:** Almoxarifado › aba **Inventário**.

**Para que serve:** contar o que tem na prateleira; o estoque do almoxarifado passa a ser o contado.

**Botões e campos:**
- **Almoxarifado**, **Procurar item**.
- Cada item: "no sistema: N" e campo **contado** (mostra a diferença ou "confere"). Item em branco fica como está.
- **Últimos inventários** (com "N diferença(s)" ou "sem diferença").
- **Concluir inventário** › **Concluir** / **Voltar**.

**Como fazer:**
1. Digite as quantidades contadas.
2. **Concluir inventário** e confirme. O termo de inventário fica no site (EPI > Estoque > Inventário).

**Sem internet:** funciona; o estoque é ajustado quando a conexão voltar.

**Palavras que o usuário pode usar:** inventário, contagem de estoque, balanço, conferir estoque.

---

## [App] Almoxarifado: Painel

**Onde:** Almoxarifado › aba **Painel**.

**Para que serve:** acompanhar CAs, trocas e estoque.

**Botões e campos:**
- Cartões: **CAs vencidos**, **CAs vencendo**, **Trocas vencidas**, **Trocas próximas**, **Em uso c/ CA vencido**, **Em circulação**, **Em estoque**, **Abaixo do mínimo**, **Pendentes** (toque leva à lista).
- Listas: **Trocas vencidas e próximas**, **Validade dos CAs**, **Abaixo do estoque mínimo**, **Quem está com o quê** (com filtro por pessoa, cargo ou item).

**Sem internet:** não funciona.

**Palavras que o usuário pode usar:** painel do EPI, CA vencido, troca vencida, estoque baixo, quem está com o quê.

---

## [App] Almoxarifado: Apuração

**Onde:** Almoxarifado › aba **Apuração**.

**Para que serve:** listar entregas e outros movimentos por período, com totais e termos.

**Botões e campos:**
- **De**, **Até**, **Tipo** (Entregas, Devoluções, Descartes, Transportes, Todos), **Pessoa ou código**.
- **Apurar**.
- Totais: concluídos, itens, pessoas, pendentes, sem rosto conferido.
- Lista com data, % do rosto e quem concluiu; toque em "termo ›" abre o PDF.

**Como fazer:**
1. Ajuste o período e o tipo.
2. Toque em **Apurar**.
3. Toque num movimento concluído para ver o termo.

Mostra no máximo 500; diminua o período se precisar.

**Sem internet:** não funciona.

**Palavras que o usuário pode usar:** relatório de EPI, histórico de entregas, apuração de EPI, termos emitidos.

---

## [App] Almoxarifado: Materiais

**Onde:** Almoxarifado › aba **Materiais**.

**Para que serve:** cadastrar e editar itens (com ou sem CA) e tirar a foto do item.

**Botões e campos:**
- **Cadastrar material**, **Procurar (nome, código ou CA)**, lista com "editar ›".
- Ficha: **Código**, **CA (se tiver)** (consulta a base oficial e preenche a descrição), **Descrição**, **Tipo** (EPI, UNIFORME, FERRAMENTA, MATERIAL), **Troca a cada (dias)**, **Estoque mínimo**, **Controla estoque**, **Tirar foto do item**, **Voltar**, **Salvar**.
- CA fora da base oficial: **Salvar assim** ou **Corrigir**.

**Como fazer:**
1. **Cadastrar material**, preencha e **Salvar**.
2. Para a foto: abra o material salvo › **Tirar foto do item**.

**Sem internet:** não funciona.

**Palavras que o usuário pode usar:** cadastrar EPI, novo material, número do CA, foto do item, estoque mínimo.

---

## [App] Almoxarifado sem internet (fila)

**Onde:** Almoxarifado, quando cai a rede (aviso "Sem internet — entregas, devoluções, pendentes, inventário e descarte continuam funcionando").

**Para que serve:** trabalhar em lugar sem sinal.

**Como funciona:**
1. O aparelho precisa ter baixado os dados do EPI uma vez com internet.
2. As operações ficam numa fila com a hora real ("N guardada(s) no aparelho").
3. Quando a rede volta, a fila é enviada sozinha, na ordem, sem duplicar ("operação(ões) feitas sem internet foram enviadas").
4. Se o servidor recusar alguma (ex.: requisição apagada no site), aparece "N não aceita(s)…" com **Ok, entendi**; as outras seguem.
5. Liberação offline do login do portal vence em 30 dias: entre com internet.

**Palavras que o usuário pode usar:** EPI offline, entrega sem internet, fila, pendente de envio.

---

## [App] Comprovante provisório de EPI (sem internet)

**Onde:** janela de sucesso offline › **Ver o comprovante (provisório)**.

**Para que serve:** dar um comprovante na hora, enquanto o termo oficial não é gerado.

**O que mostra:** tipo (entrega, devolução, descarte), colaborador ou responsável, data e hora, forma de confirmação (leitura facial ou senha), itens com CA, fotos e assinatura.

**Botões e campos:** **Salvar / compartilhar**.

**Como fazer:**
1. Toque em **Ver o comprovante (provisório)**.
2. Salve ou compartilhe se precisar.
3. O termo oficial (com código e verificação) é gerado quando a fila for enviada; depois fica em Apuração e em Meus EPIs.

**Palavras que o usuário pode usar:** comprovante provisório, recibo offline, termo sem internet.

---

## [App] Ver PDF no app (zoom, salvar e compartilhar)

**Onde:** qualquer PDF aberto no app (comprovante, espelho, documento, termo).

**Botões e campos:**
- Rolagem com o dedo; aviso "N página(s) · arraste para rolar".
- **−** e **+**: diminuir/ampliar (até 300%).
- **Salvar / compartilhar**: abre o compartilhar do Android (WhatsApp, Drive, e-mail, Arquivos/Downloads).
- Seta **Voltar**: fecha o PDF.

**Sem internet:** abre só os PDFs já guardados (termos de EPI); os outros precisam de rede.

**Palavras que o usuário pode usar:** abrir PDF, ampliar, zoom, baixar, salvar no celular, mandar por WhatsApp, imprimir.

---

## [App] Voltar, sair do app e tempo parado

**Onde:** botão de seta **Voltar** das telas e botão voltar do Android.

**Como funciona:**
1. Voltar fecha a janela aberta; numa tela, volta à tela inicial (nunca fecha o app no meio).
2. Na tela inicial, toque voltar **duas vezes** para sair ("Toque voltar de novo para sair").
3. Durante a contagem do ponto o voltar não age; use **Cancelar**.
4. Parado por **2 minutos** na Marcação de Ponto, Espelho, Comprovantes, Documentos ou Meus EPIs, o app volta sozinho à tela inicial.
5. Ao ir para segundo plano, o app solta a câmera e religa ao voltar.
6. O login do aparelho continua mesmo desligando o celular; só **Desconectar aparelho** apaga.

**Palavras que o usuário pode usar:** voltar, fechar app, sair do app, tela voltou sozinha, celular desligou.

---

## [App] Problemas comuns no app

**Câmera não abre:** libere a permissão de câmera do app nas configurações do Android.

**"Aguardando faces — conecte na rede uma vez":** o aparelho nunca baixou as faces; conecte e toque em **Sincronizar**.

**Não reconhece:** aproxime o rosto, boa luz, fique parado de frente; se continuar, peça ao RH para tirar nova foto (Cadastro de faces).

**Não deixa bater ponto:** ligue a data e hora automáticas do celular.

**Ponto "Aguardando envio" há muito tempo:** conecte à internet e toque em **Sincronizar**; se estiver "Falha no envio", veja a mensagem e fale com o RH.

**"Aparelho desativado no painel":** o site revogou o aparelho; veja a seção "Aparelho desativado (revogado) no site".

**"Servidor não encontrado":** confira o Wi-Fi e o endereço do servidor.

**Palavras que o usuário pode usar:** erro, problema, não funciona, travou, câmera preta, ponto não foi, ajuda.

## [App] Espelho — pedir ao RH (marcação, abono, atestado com foto)
Onde: Menu › Espelho › toque no dia › "Pedir ao RH"
Para que serve: o colaborador pede ao RH para incluir uma marcação esquecida, abonar o dia ou manda o atestado com foto. O RH aprova ou recusa no site (Rotinas › Solicitações do app).
Botões e campos: no detalhe do dia, "Incluir marcação", "Abonar o dia" e "Atestado (foto)". Marcação pede a hora que faltou (e outra opcional) e o motivo; abono pede o motivo; atestado pede até quando vale, o motivo e a foto (câmera de trás, com "Tirar outra" para repetir). No abono e no atestado aparece "Evento a abonar" com os eventos calculados no dia (ex.: Faltas, Atrasos) para o colaborador escolher; se o dia tem um só, ele já vem marcado. O RH recebe esse evento preenchido no site.
Como fazer:
1. Abra o Espelho e toque no dia.
2. Em "Pedir ao RH", escolha o tipo, preencha e toque em "Enviar ao RH" (no atestado, tire a foto e confira).
3. Acompanhe em "Meus pedidos ao RH" no topo do Espelho: Aguardando o RH, Aprovado ou Recusado (com a resposta). Pedido ainda aguardando pode ser cancelado.
Sem internet: o pedido precisa de conexão.
Palavras que o usuário pode usar: esqueci de bater, pedir marcação, pedir abono, mandar atestado, foto do atestado, justificar falta pelo celular, pedido ao RH.

## [App] Carregamento ao abrir
Onde: ao abrir o app (tela azul com a logo PROJECT_ERP e a barra)
Para que serve: carrega os dados do aparelho (rostos), prepara a inteligência artificial do reconhecimento facial na placa de vídeo e sincroniza; quando some, a câmera já reconhece na hora.
Palavras que o usuário pode usar: app demorando para abrir, carregando, tela de abertura.