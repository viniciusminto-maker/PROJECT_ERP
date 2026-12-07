# PROJECT_ERP — Manual de Uso

Ponto eletrônico, app de ponto com reconhecimento facial e controle de EPI

> Este manual explica, passo a passo, como usar o **site** (painel web) e o **app de ponto** (celular ou tablet).
> Os nomes de botões e menus aparecem em **negrito**, do jeito que estão na tela.
> Todos os nomes de pessoas e empresas usados nos exemplos são fictícios.

---

## Sumário

1. [Apresentação e perfis de usuário](#1-apresentação-e-perfis-de-usuário)
2. [Acesso ao site](#2-acesso-ao-site)
3. [Cadastros](#3-cadastros)
4. [Rotina diária do RH](#4-rotina-diária-do-rh)
5. [Fechamento e relatórios](#5-fechamento-e-relatórios)
6. [Rotinas administrativas](#6-rotinas-administrativas)
7. [Documentos e mensagens](#7-documentos-e-mensagens)
8. [Módulo EPI completo](#8-módulo-epi-completo)
9. [App de ponto](#9-app-de-ponto)
10. [Perguntas frequentes e solução de problemas](#10-perguntas-frequentes-e-solução-de-problemas)
11. [Glossário](#11-glossário)

---

## 1. Apresentação e perfis de usuário

O PROJECT_ERP reúne três partes que trabalham juntas:

| Parte | Para que serve | Onde se usa |
|---|---|---|
| **Site (painel web)** | Cadastros, tratamento do ponto, fechamento, relatórios, documentos, EPI e configurações | Navegador do computador (também funciona no celular/tablet) |
| **App de ponto** | Bater o ponto pelo rosto, ver espelho, comprovantes, assinar documentos e ver os EPIs | Celular ou tablet Android |
| **Módulo EPI** | Materiais com CA, perfis por cargo, estoque, entrega e devolução com termo | No site (menu **Materiais e EPIs**) e no app (**Almoxarifado**) |

### Quem usa o quê

| Perfil | O que faz no dia a dia |
|---|---|
| **RH / Departamento Pessoal** | Cadastra pessoas, horários e feriados; trata o ponto; fecha o período; emite relatórios; publica documentos |
| **Gestor** | Acompanha painéis (Painel gerencial, Absenteísmo), relatórios e locais de registro |
| **Almoxarifado** | Cadastra materiais, monta perfis por cargo, dá entrada no estoque, entrega e recebe EPIs, faz inventário e descarte |
| **Gestor de materiais (EPI)** | Colaborador marcado no cadastro que, pelo app, faz requisições e entregas de EPI sem precisar do login do site |
| **Gestor de pessoas** | Colaborador marcado no cadastro que, pelo app, cadastra, troca ou remove as fotos/rostos dos colaboradores, entrando pelo próprio rosto (sem a senha do site) |
| **Colaborador** | Bate o ponto no app, consulta espelho e comprovantes, assina documentos, vê os EPIs que estão com ele |
| **Usuário master** | Cria usuários, define as empresas de cada um e é o único que pode usar a **Limpeza de dias** |

---

## 2. Acesso ao site

### 2.1 Entrar no sistema

1. Abra o endereço do sistema no navegador (o endereço é informado pela sua empresa).
2. Na tela **PROJECT_ERP**, preencha **Usuário** e **Senha**.
3. Clique em **Entrar**.

<!-- print -->
<figure class="print"><figcaption>Tela de entrada do site</figcaption></figure>
<figure class="print"><figcaption>Depois de entrar, o sistema abre sempre no Painel gerencial</figcaption></figure>
<!-- /print -->


> **Dica:** se o período de apuração de alguma empresa já terminou, logo depois do login aparece o aviso **Período de apuração vencido** com o botão **Ir para o fechamento**.

### 2.2 Trocar a senha ou sair

1. Clique no seu nome, no canto superior direito.
2. Escolha **Trocar minha senha** (informe a **Senha atual**, a **Nova senha** e **Repita a nova senha**) ou **Sair**.

> **Regras da senha:**
> - pelo menos **8 caracteres**, com **letra maiúscula, letra minúscula, número e símbolo** (ex.: `! @ # $ %`);
> - não pode repetir nenhuma das **5 últimas**;
> - vale **90 dias**. Depois disso, ao entrar, o sistema pede uma senha nova antes de abrir as telas;
> - a senha criada ou trocada pelo administrador é **provisória**: no primeiro acesso você cria a sua.

### 2.3 Navegação: menu de cima e barra lateral

O menu de cima tem os grupos. Ao clicar em um grupo, a barra lateral mostra as telas dele:

<!-- print -->
<figure class="print"><figcaption>Menu de cima (módulos) e barra lateral (telas do módulo)</figcaption></figure>
<!-- /print -->


| Menu de cima | Telas na barra lateral |
|---|---|
| **Dashboards** | Painel gerencial · Absenteísmo · Assinaturas |
| **Cadastros** | Pessoas · Empresas · Horários · Escalas · Eventos · Calendários / feriados · Parâmetros e Hora Extra |
| **Rotinas** | Tratamento de Ponto · Tratamento coletivo · Ponto diário · Programação de abonos · Fechamento de período · Recálculo · Importar AFD · Limpeza de dias |
| **Relatórios** | Espelho de ponto · Fechamento · Ocorrências · Banco de horas · Totalizador acumulado · Locais de registro |
| **Publicações** | Documentos · Buscar e baixar |
| **Fiscais** | AFD · AEJ |
| **EPI** | Painel · Entregar e devolver · Materiais e CAs · Perfis por cargo · Estoque · Movimentos e termos · Configurações |
| **Configurações** | Usuários · Dispositivos (QR) |
| **Registrar ponto** | Bater o ponto pelo rosto no próprio navegador (câmera do computador) |

### 2.4 Barra lateral recolhível

- No **computador**: clique na **seta** no topo da barra lateral para **Recolher menu** (ficam só os ícones) ou **Expandir menu**. O navegador lembra a sua escolha.
- Com a barra recolhida, pare o mouse sobre um ícone para ver o nome da tela.

<!-- print -->
<figure class="print"><figcaption>Barra lateral recolhida: só os ícones, mais espaço para a tela</figcaption></figure>
<!-- /print -->


### 2.5 Usando no celular ou tablet

- Em telas de até 1024 px de largura, a barra lateral fica sempre só com os ícones.
- Toque na **seta** para abrir a barra por cima do conteúdo. Ao escolher uma tela (ou tocar fora da barra), ela fecha sozinha.

<!-- print -->
<div class="cels"><figure class="cel"><figcaption>Painel no celular</figcaption></figure><figure class="cel"><figcaption>Tratamento de ponto no celular</figcaption></figure></div>
<!-- /print -->


### 2.6 Registrar ponto pelo navegador

1. Clique em **Registrar ponto** no menu de cima.
2. Clique em **Ativar** para ligar a câmera e aproxime o rosto.
3. Para desligar a câmera, clique em **Parar**.

---

### 2.7 Maya, a assistente

No canto de baixo da tela, o botão **Maya** abre a assistente do PROJECT_ERP. Escreva do seu jeito:

- **Como fazer:** "como entrego um EPI?", "como fecho o período?" — ela responde em passos, com o caminho no menu, e oferece o **passo a passo** na tela.
- **Abrir telas:** "abra o estoque", "vá para o tratamento de ponto".
- **Onde vejo…:** "onde vejo quem está com troca vencida?" — ela diz em qual tela olhar e abre a tela para você.

> **Importante:** a Maya **não consulta nem altera dados** (pessoas, ponto, EPI, estoque): ela só ensina a usar o sistema e abre telas. Para saber "quantos…" ou "quem…", ela mostra a tela onde você vê isso. A conversa fica só nesta aba do navegador; o botão ↻ começa uma conversa nova. As respostas podem levar de alguns segundos a cerca de 1 minuto. Pergunta que passa de 2 minutos é interrompida.
>
> **Inteligência artificial:** a Maya roda **no próprio servidor** (nada é enviado para fora). Cada resposta vem marcada como **gerada por IA**: confira antes de usar. As conversas ficam registradas para auditoria, sem CPF, PIS ou telefone.

<!-- print -->
<figure class="print"><figcaption>Maya: ensina a usar o sistema e abre telas</figcaption></figure>
<!-- /print -->
## 3. Cadastros

> **Dica geral:** nas listas de cadastro, use o campo **Pesquisar** (código ou descrição) e o botão **Novo**. Ao editar, os botões ficam no topo: **Salvar**, **Excluir** (lixeira) e a seta para voltar à lista. Se houver mudanças não gravadas, aparece o aviso **alterações não salvas**.

### 3.1 Empresas

1. Vá em **Cadastros › Empresas** e clique em **Novo** (ou clique em uma empresa para editar).
2. Em **Dados principais**, preencha **Código**, **Razão social**, **Tipo de documento** (CNPJ ou CPF) e **Documento**. O sistema confere o número na hora (✔ válido / ✖ número inválido). Aceita o **CNPJ alfanumérico** (letras e números nas 12 primeiras posições, obrigatório para CNPJs novos a partir de julho de 2026), ex.: `12.ABC.345/01DE-35`.
   - **CAEPF** e **CNO** (obra) são opcionais. Quando preenchidos, vão no AFD/AEJ no campo "CNO ou CAEPF". O antigo **CEI** só aparece se a empresa já tinha.
   - Pode cadastrar **mais de uma empresa com o mesmo CNPJ ou CPF** (filiais, obras): o sistema grava e avisa quais empresas têm o mesmo documento. Para diferenciar nos arquivos fiscais, use o CAEPF ou o CNO.
3. Opcional: arraste o **Logo da empresa** (JPG ou PNG, até 5 MB).
4. Em **Endereço**, digite o **CEP**: o endereço é preenchido sozinho (precisa de internet).
5. Em **Período de apuração atual**, informe **Início** e **Fim**.
6. Em **Dados adicionais**, pode escrever a **Mensagem do recibo de banco de horas**.
7. Clique em **Salvar**.

<!-- print -->
<figure class="print"><figcaption>Cadastro de empresas</figcaption></figure>
<!-- /print -->


> **Aviso:** o período de apuração é o usado por padrão nos relatórios, no tratamento de ponto e nos arquivos AFD/AEJ quando você clica em **Período da empresa**.

> **Quem usa:** nas listas de **Empresas**, **Horários**, **Escalas** e **Parâmetros**, clique no número da coluna **Pessoas** para baixar a planilha dos colaboradores ativos que usam aquele item: código e descrição do item, Folha, nome, CPF e empresa (abre no Excel).

### 3.2 Pessoas (colaboradores)

<!-- print -->
<figure class="print"><figcaption>Lista de colaboradores com busca e filtros</figcaption></figure>
<figure class="print"><figcaption>Cadastro aberto: setas ‹ › para o próximo, busca para abrir outro e blocos Pessoa, Trabalho, Jornada e Contato</figcaption></figure>
<figure class="print"><figcaption>Bloco Trabalho (aqui fica a marcação "Gestor de materiais (EPI)")</figcaption></figure>
<!-- /print -->


#### Lista de pessoas

- Em **Cadastros › Pessoas**, busque por **Nome / Crachá / CPF** (aceita nome parcial, sem acento ou com erro de digitação).
- Filtre por **Situação**: Todos, Somente ativos ou Somente desligados.
- Use **Anterior** e **Próxima** para mudar de página.

#### Cadastrar um colaborador

1. Clique em **Cadastrar**. O cadastro abre numa tela única, dividida em 4 blocos:
   - **1 Pessoa** — Nome, foto, CPF, PIS, crachá e folha (sempre aberto)
   - **2 Trabalho** — Admissão, empresa, departamento e cargo
   - **3 Jornada** — Horário, parâmetro e tolerâncias
   - **4 Contato** — Telefones e e-mail · férias e afastamentos
2. Clique no título de um bloco para abrir; use **Expandir tudo / Recolher tudo** no topo.
3. Preencha os campos obrigatórios (marcados com `*`). Em colaborador novo, o sistema já sugere o **próximo crachá livre** e os valores mais usados.
4. Clique em **Salvar colaborador** (rodapé) ou **Salvar** (topo).

Ajudas automáticas:
- O **nome** vira maiúsculas ao sair do campo.
- **CPF** e **PIS** recebem máscara e são conferidos (✓ válido / inválido). Sem PIS tudo bem: a batida vale pelo CPF.
- Se a **Folha** ficar vazia, ela recebe o mesmo número do **Crachá**.
- Se faltar algo ao salvar, o bloco com problema abre e uma janela mostra o que falta.

> **Atenção:** o campo é **Folha** (número da folha de pagamento), não "Matrícula".

**Duplo vínculo:** quando a mesma pessoa tem mais de um cadastro (empresas/folhas diferentes), marque **Duplo vínculo** e escolha o **Nº** do vínculo. O CPF passa a ter 12 dígitos (nº do vínculo na frente).

**Botão `+` ao lado das listas** (Empresa, Departamento, Centro de custo, Cargo, Horário, Parâmetros, Calendário, Localização): cria um item novo sem sair do cadastro (informe **Código** e **Descrição** e clique em **Criar**).

#### Navegar entre cadastros sem fechar

- Use as setas **‹ ›** no topo para ir ao cadastro **anterior** ou **próximo** da lista.
- Ou digite no campo **Abrir outro: nome, crachá ou CPF** e escolha a pessoa.
- Se houver alteração não salva, o sistema pergunta antes de trocar.

#### Foto (usada no reconhecimento facial)

1. No bloco **Pessoa**, seção **Foto**, clique em **Escolher arquivo** (JPG ou PNG, até 8 MB) ou **Tirar foto** (câmera do computador → **Capturar**).
2. Para apagar, clique em **Remover**.
3. A foto só é gravada ao **Salvar**.

> **Aviso:** se o rosto for muito parecido com o de outra pessoa já cadastrada, o sistema pergunta antes de salvar (só confirme se forem pessoas diferentes, por exemplo gêmeos). Se a foto não tiver rosto detectável, aparece um aviso: o reconhecimento não vai funcionar com ela.

#### Tolerâncias

- Nos campos **Tolerância de atrasos** e **Tolerância de hora extra**, o `+` cria e o lápis edita a grade: minutos de **Entrada**, **Intervalo**, **Saída** e **Diária**.
- **Abater?** marcado = ao passar da tolerância conta só o excedente (ex.: tolerância 10, fez 15 → conta 5). Desmarcado = conta tudo (15).

#### Jornada: horário fixo ou escala (com histórico)

- Em **Tipo de jornada**, escolha **Horário fixo (semanal)** ou **Escala (12x36, 6x1, revezamento...)**.
- Em colaborador já salvo, a seção mostra o histórico (**De / Até**). Para mudar a partir de uma data, preencha **Nova vigência** e clique em **Incluir vigência**. O sistema mostra como o histórico vai ficar e pede **Confirmar e gravar**.

> **Dica:** trocar o campo **Horário** direto no cadastro vale **a partir de hoje**. Para outra data, use a vigência.

#### Férias, afastamentos e desligamento

1. Salve o cadastro primeiro e abra de novo.
2. No bloco **Contato**, seção **Férias, afastamentos e desligamento**, escolha o **Tipo**, **Início**, **Fim (retorno previsto)** e **Observação**.
3. Clique em **Lançar**.
4. Para desligar, escolha o tipo **Desligado** e informe a **Data do desligamento**. O sistema pede confirmação.

#### Cerca virtual (local do ponto)

1. No bloco **Contato**, seção **Cerca virtual (local do ponto)**, toque no mapa para marcar o centro do local de trabalho (ou use **Usar local da última batida**).
2. Informe o **Raio (metros)**, que não tem limite de tamanho, e, se quiser, o **Nome do local**.
3. Deixe **Cerca ativa** marcada e clique em **Adicionar cerca** (ou **Salvar cerca**, quando estiver editando uma).

O colaborador pode ter **várias cercas** (ex.: Matriz, Filial, Obra). Clique em **Nova cerca** para adicionar outra. Clique no nome de uma cerca, ou no círculo dela no mapa, para editá-la. **Desativar esta cerca** desliga só a cerca escolhida.

Uma batida conta como **fora** quando não está dentro de **nenhuma** cerca ativa. Essas batidas aparecem em **Relatórios › Locais de registro**, e a planilha de inconsistências mostra a cerca mais próxima.

#### Gestor de materiais (EPI)

- No bloco **Trabalho** de uma pessoa já salva, marque **Gestor de materiais (EPI)**. A marcação grava na hora.
- Essa pessoa passa a fazer requisições e entregas de EPI pelo app (reconhecida pelo rosto, em **Meus EPIs**).

#### Gestor de pessoas

- No bloco **Trabalho** de uma pessoa já salva, marque **Gestor de pessoas**. A marcação grava na hora.
- No app, em **Mais opções › Editar fotos (gestor de pessoas)**, o app lê o rosto. **Só** quem é gestor de pessoas entra para cadastrar, trocar ou remover as fotos dos colaboradores. Não pede usuário nem senha.
- O servidor confere o rosto com o cadastro antes de liberar. Entrar pelo CPF não libera.
- **Sem internet:** funciona se esse gestor já entrou com internet naquele aparelho nos últimos 7 dias. As fotos vão para a fila e são enviadas na próxima sincronização.
- **Desmarcar** o gestor cancela na hora as liberações que ele tinha nos aparelhos.

### 3.3 Horários

1. Vá em **Cadastros › Horários** e clique em **Novo** (ou no ícone de copiar para **Duplicar** um existente).
2. Em **Dados principais**, informe **Código**, **Nome** e a **Apuração**:
   - **Britânico (horário fixo)** — compara cada batida com o horário previsto (entrada, refeição, saída). Chegar depois gera atraso; sair antes gera saída antecipada, com as tolerâncias da pessoa.
   - **Jornada** — apura pela carga do dia: o que passar da jornada é hora extra e o que faltar é atraso/falta, sem olhar o horário exato de cada batida.
3. Opcional (só no britânico): marque **Compensa atraso com hora extra** — os atrasos do dia são descontados das horas extras do mesmo dia.
4. Em **Configuração dos dias**, para cada dia escolha o **Tipo** (Jornada, DSR, Compensado, Dia livre) e preencha **Entrada 01, Saída 01, Entrada 02, Saída 02**, **H. Virada** e **H. Desc.** (horas descontadas em caso de falta; vazio = igual à jornada).
5. Use o botão de copiar da linha para repetir o horário de um dia nos outros dias de Jornada.
6. Clique em **Salvar**. A **Jornada semanal** é somada automaticamente.

<!-- print -->
<figure class="print"><figcaption>Lista de horários</figcaption></figure>
<figure class="print"><figcaption>Editor do horário: dias da semana, apuração, compensação e refeição flexível</figcaption></figure>
<!-- /print -->


O número ao lado de cada hora indica o dia da marcação: **1** = mesmo dia, **2** = dia seguinte, **3** = dois dias depois. Clique no número para trocar.

> **Dica:** turno que passa da meia-noite (ex.: entra 22:00 e sai 06:00) → a saída fica com o **2**. Em turno noturno, use uma **H. Virada** como 12:00 no dia 2.
>
> **Aviso:** só pode haver **um DSR** e **um Compensado** por horário. Para duas folgas, use DSR + Dia livre.

#### Refeição flexível

- Na seção **Refeição flexível**, marque **Usa flexível** no dia e informe **Pode sair a partir de** e **Tem que voltar até**.
- A refeição pode ser feita a qualquer hora dentro da faixa, sem gerar atraso de refeição, desde que respeite o tempo do intervalo.
- **Flexível único** aplica a mesma regra do sistema anterior.

### 3.4 Escalas

1. Em **Cadastros › Escalas**, clique em **Novo**.
2. Informe **Código**, **Descrição** e **Início do ciclo (1º dia da sequência)**.
3. Clique em um modelo (**12x36**, **6x1**, **5x2**, **4x2**, **2x2**) ou monte a **Sequência de dias** com **Adicionar dia** (Trabalho, Folga, Descanso + horário).
4. Marque as opções desejadas (ex.: **Gera DSR nas folgas**, **Feriado trabalhado conta como dia normal**).
5. Confira a prévia dos **Próximos 14 dias** e clique em **Salvar**.

### 3.5 Eventos

Eventos são os tipos de hora que o cálculo gera (hora extra, falta, atraso...).

1. Em **Cadastros › Eventos**, abra um evento ou clique em **Novo**.
2. Informe **Código**, **Descrição** e **Fator (multiplicador)** (ex.: 1,60).
3. Escolha a **Natureza** (positivo ou negativo) — usada nos dashboards.
4. Escolha o **Evento de resumo / folha** (agrupa eventos no fechamento e na exportação para a folha).
5. Em **Opções**, defina se aparece no espelho (**Mostrar no espelho do colaborador**), se é verba em R$, se é evento de atestado e o reflexo no DSR.
6. Clique em **Salvar**.

### 3.6 Calendários e feriados

1. Em **Cadastros › Calendários / feriados**, clique em **Novo calendário** (ou abra um existente).
2. Informe o **Nome do calendário** e digite a **Cidade**; escolha na lista.
3. Opcional: marque **Incluir Carnaval (ponto facultativo)**.
4. Clique em **Buscar feriados da cidade**. Abre a lista dos dias encontrados:
   - nacionais (com os móveis do ano) e estaduais: vêm da API de feriados, consultada pelo servidor uma vez por dia;
   - municipais: vêm da base da cidade.

   Marque os dias que vão para o calendário e clique em **Aprovar marcados**. Os facultativos (Carnaval, Corpus Christi) vêm desmarcados.
5. Confira a lista. Use **+ Adicionar feriado** para incluir outros e a lixeira para tirar.

> A API **só é consultada**: nenhum calendário muda sozinho. Ela serve para os calendários novos e para quando você clica em **Buscar feriados da cidade**. Os estaduais vêm da API só com o token configurado no servidor (`FERIADOS_TOKEN`); sem ele, valem os da base do sistema.
6. Clique em **Salvar**.

<!-- print -->
<figure class="print"><figcaption>Calendários e feriados</figcaption></figure>
<!-- /print -->


> **Aviso:** **Repete todo ano** serve para feriados de data fixa (Natal, Tiradentes...). Feriados móveis (Sexta-feira Santa, Carnaval, Corpus Christi) mudam a cada ano e **não podem** ser "repete todo ano" — cadastre a data de cada ano.
>
> **Recálculo automático:** se você incluir, alterar ou remover um feriado em **data que já passou**, ao salvar aparece a janela **Feriado em data que já passou**. Escolha **Recalcular para todos** ou **Selecionar** quem recalcular. Sem recálculo, os dias antigos continuam com o cálculo de antes.

### 3.7 Parâmetros e Hora Extra

Define como as horas além da jornada são tratadas.

1. Em **Cadastros › Parâmetros e Hora Extra**, abra um parâmetro (ou clique em **Novo** — é preciso já existir pelo menos um; para o primeiro, use **Duplicar**).
2. O assistente tem 3 passos: **Modalidade › Regras › Revisão**.
   - **Banco de horas** — horas excedentes viram crédito. Escolha como tratar domingos e feriados (**Pagar como hora extra 100%**, **Banco de horas 100%** ou **Banco de horas 1:1**).
   - **Hora extra** — informe o percentual de **Segunda a sexta**, **Sábado** e **Domingos e feriados** (entre 50% e 300%).
   - **Compensação mensal** — créditos e débitos se compensam no mês; escolha **Pagar 100%** ou **Compensar 1:1** para domingos e feriados.
3. Confira e clique em **Salvar parâmetros**.

> **Dica:** para regras detalhadas (eventos, cálculos, banco de horas, tabelas de HE diurna/noturna), clique em **Configurações avançadas**.
>
> **Aviso:** depois de mudar um parâmetro, **recalcule** os períodos abertos.

---

## 4. Rotina diária do RH

### 4.1 Tratamento de Ponto (individual)

Tela para conferir e corrigir o ponto de um colaborador.

<!-- print -->
<figure class="print"><figcaption>Tratamento de ponto: um colaborador, dia a dia, com totais no topo</figcaption></figure>
<figure class="print"><figcaption>Clique numa batida: desconsiderar ou incluir outra no mesmo dia</figcaption></figure>
<figure class="print"><figcaption>Abono: escolha o evento, onde lançar e a justificativa</figcaption></figure>
<!-- /print -->


1. Vá em **Rotinas › Tratamento de Ponto**.
2. Clique em **Buscar outros** e digite nome ou crachá (use ↑ ↓ e Enter).
3. Navegue entre colaboradores com as setas **‹ ›** (ou **Alt + ←** / **Alt + →**).
4. O período vem com o **Período da empresa**. Para outro, informe **De** e **Até** e clique em **Carregar**.
5. No topo aparecem os totais do período (faltas, dias com alerta, eventos).

#### Ícones de status do dia

| Situação | Significado |
|---|---|
| Dia correto | Tudo certo |
| Alerta | Batidas ímpares ou falta de marcação (F.M.) |
| Falta | Sem batidas em dia de trabalho |
| Folga / DSR, Feriado, Férias, Afastamento, Desligado | Dia sem jornada |
| Dia ainda não calculado | Precisa calcular |
| Abonado | Dia abonado |

#### Incluir uma batida

1. Clique no **-** (espaço vazio) do dia, digite as horas ali mesmo (ex.: `0800 1200 1300 1700`) e tecle **Enter**: abre a confirmação **Incluir batidas** com as horas e a **Justificativa** em foco (a última usada já vem escolhida) — tecle **Enter** de novo para gravar. Se o dia estiver entre os dias marcados (caixinha), as horas digitadas vão para **todos** os marcados. Também dá para marcar os dias e clicar em **Incluir batidas** na barra.
2. A **Justificativa** é obrigatória (a Portaria 671 exige o motivo da inclusão).
3. Digite as horas de cada dia separadas por espaço (ex.: `08:00 12:00 13:00 17:00` ou `8 12 13 17:30`). Com vários dias, **Mesmas horas para todos os dias** preenche todas as linhas (as que você mudar à mão ficam como estão).
4. Tecle **Enter** — confirma **todos os dias de uma vez** (se algum dia tiver erro, nada é gravado e a janela mostra qual). **Esc** cancela.
5. Hora menor que a anterior na mesma linha conta como **dia seguinte** (jornada que passa da meia-noite, ex.: `22:00 02:00`); madrugada (antes das 06:00) num dia que já tem batida depois das 18:00 também.
6. Passe o mouse na batida para ver a justificativa gravada. Na correção de hora (duplo clique) a justificativa também é pedida.

#### Mexer em uma batida existente

- **Clique simples** na batida abre o menu: **Desconsiderar batida** (do relógio), **Restaurar batida**, **Excluir batida incluída**, **Remover F.M.** ou **Incluir outra batida neste dia**.
- **Duplo clique** abre a correção (hora e a qual dia pertence: Mesmo dia, Dia seguinte ou Dia anterior).

> **Aviso:** batida do relógio nunca é apagada — ela é **desconsiderada** e continua guardada, como exige a Portaria 671.

#### Ver ou editar o horário do dia (olho)

- Na coluna **Hora**, clique no **olho** ao lado do código do horário. O cadastro do horário abre **por cima**, sem fechar o tratamento.
- Ao salvar, o sistema oferece **Recalcular** o período do colaborador para ver o efeito.

> **Atenção:** a mudança no horário vale para **todos** que usam esse horário.

#### Ações nos dias marcados

Marque os dias na caixinha (Shift + clique marca um intervalo) ou use **Marcar todos**. Depois:

| Botão | O que faz |
|---|---|
| **Restaurar** | Desfaz alterações manuais e recalcula (escolha o que voltar: batidas incluídas, horário, atividade, parâmetro, virada, abonos) |
| **Abono** | Abona um evento ocorrido (falta, atraso...) lançando em um evento de abono, com justificativa, total ou só algumas horas |
| **Lançamento manual** | Soma horas a um evento do dia |
| **Troca de atividade** | Muda a atividade do dia (ex.: Férias, Folga, Compensado) |
| **Troca de horário** / **Troca de parâmetro** | Muda horário ou parâmetro só nos dias marcados |
| **Sobreaviso** | Lança horas de sobreaviso: informe **Início** e **Fim** (fim menor que o início termina no dia seguinte, ex.: 18:00 a 07:00) e clique nas datas no **mini calendário**: o mesmo horário é repetido em cada data escolhida (já vêm marcados os dias selecionados na grade). Na mesma janela aparecem os sobreavisos do período, com a lixeira para excluir. Os dias são recalculados sozinhos; o evento sai pelo **Sobreaviso** configurado na tabela de hora extra do parâmetro |
| **Sugerir inclusões** | Sugere batidas em **todo dia com batida ímpar** (e nos dias com F.M.), usando o horário previsto, sem atraso e sem hora extra. Dia sem jornada (folga, DSR, feriado com batida) ou com batidas fora do previsto também recebe sugestão — pelo horário de outro dia do período, marcada "confira" |
| **F.M** (olho) | Mostra ou esconde F.M. e batidas desconsideradas |
| **Calcular** | Recalcula o período mostrado (os abonos são mantidos) |

> **Dica:** clicar no valor de um evento na grade marca aquele dia e abre o **Abono** já com os eventos dele.
>
> **Sugestões:** aparecem em verde. Use **Aprovar todas**, **Aprovar dias marcados** ou **Recusar** na barra que aparece. Ao aprovar, escolha a **justificativa** (Enter confirma).
>
> **Cadastro:** o botão **Cadastro** abre o cadastro do colaborador por cima; ao fechar, a grade é recarregada.

> **Aviso — período fechado:** se o período já foi fechado, aparece **Período já fechado**. Se alterar algo, será preciso fazer um **novo fechamento**.

### 4.2 Ponto diário (um dia, todos os colaboradores)

1. Vá em **Rotinas › Ponto diário**.
2. Escolha a **Empresa** e o **Dia** (setas para dia anterior/próximo ou **Hoje**).
3. Em **Mostrar**, filtre: Todos, **Com pendência (falta / ímpar / F.M.)**, **Sem batida** ou **Com batida**. Use **Buscar** para nome, crachá ou departamento.
4. Para incluir batidas de uma pessoa, digite no campo **+ hora** (uma ou mais, ex.: `0800 1200`) e tecle **Enter**.
5. Clique em uma batida para **Desconsiderar**, **Restaurar** ou **Excluir**.
6. Use os botões da linha para **Abonar** ou **Recalcular o dia**.
7. Para várias pessoas: marque as caixinhas (ou **Selecionar todos**) e use **Incluir batidas**, **Abonar** ou **Recalcular**.

<!-- print -->
<figure class="print"><figcaption>Ponto diário: todos os colaboradores de um dia na mesma tela</figcaption></figure>
<!-- /print -->


> **Dica:** dia futuro mostra só as batidas, sem cálculo.

### 4.3 Tratamento coletivo

Encontra problemas de muitos colaboradores e trata em lote.

<!-- print -->
<figure class="print"><figcaption>Tratamento coletivo</figcaption></figure>
<!-- /print -->


1. Vá em **Rotinas › Tratamento coletivo**.
2. Escolha **Empresa**, **Departamento**, **Cargo** e o período (**De / Até** ou **Período da empresa**).
3. Marque os tipos: **F.M. / batidas ímpares**, **Falta**, **Atraso**, **Saída antecipada**. Ajuste **Atraso/saída a partir de** (minutos).
4. Clique em **Buscar inconsistências**.
5. Marque as linhas e escolha a ação:
   - **Sugestão de inclusão** (só F.M.) — completa as batidas que faltam com o horário previsto.
   - **Abonar** — escolha o **Evento de abono** e a **Justificativa**.
   - **Trocar atividade do dia**.
   - **Lançar evento** — evento e horas por dia.
6. O ícone de link da linha abre o colaborador no tratamento individual.

### 4.4 Programação de abonos

Abonos combinados com antecedência (ex.: acordo sindical), aplicados pelo cálculo nas datas programadas.

<!-- print -->
<figure class="print"><figcaption>Programação de abonos</figcaption></figure>
<!-- /print -->


1. Vá em **Rotinas › Programação de abonos** e clique em **Nova programação**.
2. Preencha **Código**, **Descrição**, **Evento a abonar**, **Evento de abono (destino)** e **Justificativa**.
3. Em **Quanto abonar**, escolha **Todo o evento do dia** ou **Até uma quantidade de horas**. Opcional: **mínimo** e **máximo**.
4. Em **Datas**, adicione uma data ou um intervalo (**Só seg. a sex.** se quiser).
5. Em **Colaboradores**, escolha a empresa e marque as pessoas.
6. Clique em **Salvar**. Se houver datas que já passaram, o sistema oferece recalcular.

---

## 5. Fechamento e relatórios

### 5.1 Fechamento de período

O fechamento encerra o período de apuração da empresa, fecha o banco de horas e o resumo e inicia o próximo período.

<!-- print -->
<figure class="print"><figcaption>Fechamento de período por empresa</figcaption></figure>
<!-- /print -->


#### Fechar o período de uma empresa

1. Vá em **Rotinas › Fechamento de período**, aba **Períodos abertos**.
2. No cartão da empresa, clique em **Fechar período**.
3. Confira as datas (pode escolher outras).
4. **Quitar banco de horas** (opcional): marque para transformar saldos **positivos** em hora extra e/ou **negativos** em atraso, zerando o saldo. Sem marcar, o saldo segue para o próximo mês.
5. **Publicar para os colaboradores assinarem no app** (opcional): **Espelho de ponto do período de cada colaborador** e anexos (PDF, Word .docx, imagem ou HTML).
6. Marque **Conferi o tratamento de ponto e quero fechar** e clique em **Fechar período**.
7. Acompanhe a barra de progresso no cartão.

> **Aviso:** não existe fechamento sem troca de período: o próximo começa no dia seguinte à data final.

**Várias empresas de uma vez:** marque os cartões (ou **Selecionar todas**) e clique em **Fechar selecionadas**. Cada empresa fecha o seu período aberto.

#### Outros botões do cartão

| Botão | O que faz |
|---|---|
| **Banco de horas** | Mostra quem tem saldo no fim do período (só consulta) |
| **Desfazer quitação** | Tira os pagamentos/descontos da quitação de um mês (lançamentos manuais ficam) |
| **Alterar período** | Muda as datas do período aberto |
| **Abrir período anterior** | Volta ao período anterior para tratar. Depois é **obrigatório** fechar de novo |
| **Voltar ao período aberto** | Aparece quando a empresa está reaberta para consulta; volta sem recalcular nada |

#### Histórico de fechamentos

1. Clique na aba **Histórico de fechamentos** e escolha a **Empresa**.
2. Veja cada período fechado, colaboradores, banco de horas e a data do fechamento.
3. **Reabrir** abre um período antigo **só para consulta** — o fechamento e o banco de horas **não são desfeitos**.
4. Se não alterar nada, clique em **Voltar ao período aberto**.

> **Aviso:** se alterar algo num período reaberto, **feche de novo** (o novo fechamento substitui o anterior). Se houver períodos fechados depois dele, feche também os seguintes, em ordem, porque o saldo do banco passa de um mês para o outro.

### 5.2 Relatórios

Todos os relatórios têm os filtros **Empresa**, **Departamento**, **Cargo**, **Colaboradores**, período (**De / Até** ou **Período da empresa**) e **Incluir desligados**.

<!-- print -->
<figure class="print"><figcaption>Relatório: espelho de ponto</figcaption></figure>
<!-- /print -->


1. Escolha o relatório em **Relatórios**.
2. Ajuste os filtros e clique em **Gerar**.
3. Use **Imprimir / PDF** ou **Excel (CSV)**.

| Relatório | Conteúdo |
|---|---|
| **Espelho de ponto** | Batidas, eventos do dia, totais e resumo por colaborador (até 62 dias) |
| **Fechamento** | Eventos do período por colaborador (por **Mês de referência**); opções **Somente eventos que geram resumo** / **que vão para a folha** |
| **Ocorrências** | Faltas, F.M., atrasos, horas extras, batida em dia sem jornada, divergência de horário (e outros tipos que você marcar) |
| **Banco de horas** | Saldo anterior, créditos, débitos e saldo atual |
| **Totalizador acumulado** | Soma dos eventos escolhidos em qualquer período, com subtotais por departamento e empresa (atalhos: Horas extras, Faltas e atrasos, Banco de horas) |
| **Locais de registro** | Mapa com os pontos do GPS (batidas pelo app e assinaturas). Marque **Só fora da cerca** e use **Exportar inconsistências** |

### 5.3 Dashboards

- **Painel gerencial**: horas normais, hora extra, adicional noturno, crédito de banco, positivos × negativos, evolução diária e índices por grupo.
- **Absenteísmo**: taxa de absenteísmo, horas perdidas, dias de falta, composição das ausências e colaboradores com mais ausência. Opção **Contar afastamentos e atestados como ausência**.

<!-- print -->
<figure class="print"><figcaption>Painel gerencial</figcaption></figure>
<figure class="print"><figcaption>Absenteísmo</figcaption></figure>
<!-- /print -->


Como usar:
1. Escolha o período (**De / Até** ou atalhos **Período da empresa**, **Mês atual**, **Mês anterior**, **90 dias**) e clique em **Atualizar**.
2. Filtre por Empresa, Departamento, Cargo, Colaborador e escolha **Agrupar por**.
3. Clique numa barra ou linha para detalhar. Use **CSV** nas tabelas.

> **Dica:** os painéis usam os totais gravados pelo cálculo/fechamento. Se aparecer "Nenhum evento calculado", calcule ou feche o período.

---

## 6. Rotinas administrativas

### 6.1 Recálculo

1. Vá em **Rotinas › Recálculo**.
2. Escolha **Empresa**, **De**, **Até** e **Quem** (todos os ativos ou **Escolher colaboradores…**).
3. Clique em **Recalcular** e acompanhe a barra.

<!-- print -->
<figure class="print"><figcaption>Recálculo de datas anteriores</figcaption></figure>
<!-- /print -->


> **Aviso:** dia futuro nunca é calculado. Se o período já estiver **fechado**, reabra no Fechamento e feche de novo para o resumo e o banco de horas refletirem.

### 6.2 Importar AFD (relógio Portaria 1510 ou 671)

1. Vá em **Rotinas › Importar AFD**.
2. Escolha o **Arquivo AFD (.txt)** (até 45 MB). Opcional: **Importar a partir de**.
3. Deixe marcado **Recalcular os dias importados**.
4. Clique em **Conferir arquivo**: aparece o resumo (relógio, empregador, marcações novas, já importadas, sem colaborador).
5. Clique em **Importar N marcação(ões)**.

O tipo do relógio vem do leiaute do arquivo: 671 é **REP-C**, 1510 é **REP 1510**. Esses relógios contam o **NSR no próprio aparelho**, e cada um aparece em **Fiscais › AFD › Relógios físicos**, com o último NSR e o botão **AFD do aparelho**. O ponto do app e do navegador (REP-P) tem **um NSR por CNPJ**, gerado no banco no momento em que a batida é gravada.

<!-- print -->
<figure class="print"><figcaption>Importar AFD</figcaption></figure>
<!-- /print -->


> **Dica:** marcações já importadas (mesmo relógio e NSR) não entram de novo. Marcações de PIS/CPF sem cadastro ficam guardadas e entram quando o cadastro for corrigido.

### 6.3 Limpeza de dias (somente usuário master)

> **ATENÇÃO:** esta rotina **apaga de vez, sem volta**: marcações e abertura do dia, eventos, abonos, lançamentos, banco de horas, resumo do fechamento e locais. Só fica o registro legal do REP-P (AFD do app/navegador), que a lei não deixa apagar.

<!-- print -->
<figure class="print"><figcaption>Limpeza de dias (só o master; pede para digitar LIMPAR)</figcaption></figure>
<!-- /print -->


1. Vá em **Rotinas › Limpeza de dias**.
2. Escolha o modo: **Dias** (de uma data até outra) ou **Antes da admissão**.
3. Escolha **Empresa**, datas e **Quem**.
4. Clique em **Ver quanto será apagado** e confira.
5. Clique em **Apagar N registro(s)**, digite **LIMPAR** (em maiúsculas) e confirme em **Apagar de vez**.

### 6.3.1 Exportar para a folha

Gera o arquivo para o sistema de folha de pagamento com os mesmos valores do relatório de **Fechamento**, só com os eventos de resumo marcados **Vai para a folha**.

1. Uma vez só: em **Cadastros › Eventos**, abra cada evento que a folha deve receber (horas extras, faltas, atrasos, adicional noturno, DSR…), clique no lápis do **Evento de resumo / folha** e marque **Vai para a folha**. O **código do evento de resumo** é o código que vai no arquivo — use o mesmo código do evento no seu sistema de folha.
2. Feche o período (**Rotinas › Fechamento de período**) para os valores não mudarem depois.
3. Vá em **Rotinas › Exportar para a folha**, escolha a **Empresa** e uma **data dentro do período**.
4. Escolha o **Arquivo** (CSV separado por `;` ou TXT em posições fixas), as **Horas** (decimais 8,50 ou 08:30), a **identificação** (número da Folha ou crachá) e a **Codificação** (ANSI é o padrão das folhas).
5. Clique em **Prévia** para conferir e depois em **Gerar arquivo**. Quem estiver sem número de Folha aparece num aviso e fica fora do arquivo.

TXT em posições fixas: identificação (15, zeros à esquerda) + evento (5) + quantidade (11, duas casas sem vírgula; horas em HHMM se escolhido) + tipo (H horas, D dias, V valor).

### 6.3.2 Manutenção geral

Altera **vários colaboradores de uma vez**, como a Manutenção geral do Saturno. Cada manutenção ganha um número e guarda o valor anterior de cada pessoa, então dá para **desfazer**.

1. Vá em **Rotinas › Manutenção geral**.
2. Em **1. Colaboradores**, filtre por empresa, departamento, cargo, centro de custo, horário, escala, parâmetro, situação ou nome. Marque quem vai mudar (ou **Marcar todos da lista**).
   - **Lotes:** **Salvar lote** guarda os marcados com um nome. Depois é só escolher o **Lote salvo** para marcar todos de novo. **Excluir lote** apaga só o grupo, os colaboradores não mudam.
3. Em **2. O que alterar**, escolha o **Campo** e o novo valor:
   - **Cadastro:** empresa, cargo, departamento, centro de custo, parâmetro de cálculo, calendário, controle de localização.
   - **Jornada:** horário ou escala **a partir de uma data**. Entra na linha do tempo da jornada de cada um, como no cadastro, e antes dessa data continua o que estava. Também os horários alternativos 1, 2 e 3.
   - **Tolerâncias e cálculo:** tolerância de atrasos e de horas extras, base de horas mensal (HH:MM), horas in itinere (já habilita), isento de marcação, feriado como dia normal, hora extra na refeição, marcação pré-assinalada na refeição.
   - **Salário:** reajuste em % ou somar um valor (R$).
   - **Situação:** **Férias / afastamento / aviso prévio / maternidade** (início e fim) ou **Desligamento** (data). Usa as mesmas regras do cadastro. Quem já tiver outra situação nas datas, ou admissão depois delas, **fica de fora** e aparece no resultado com o motivo.
   - **Aparelhos:** habilitar ou desabilitar o reconhecimento facial.
   - **Tipo de colaborador:** Mensalista, Horista, Estagiário ou Professor.
4. Clique em **Aplicar em N colaborador(es)** e confirme.
5. Mudou jornada, situação ou parâmetro? **Recalcule** o período (Tratamento de ponto ou **Rotinas › Recálculo**).

**Histórico:** mostra cada manutenção (nº, quando, quem, o que mudou e para quem). Clique no número de colaboradores para ver o antes e o depois de cada um. **Desfazer** volta o valor anterior. Férias, afastamentos e desligamentos lançados por ela ficam marcados como excluídos (não somem do histórico). Se uma manutenção posterior mexeu no mesmo campo das mesmas pessoas, desfaça primeiro a mais nova.

### 6.3.3 Hora-aula e aulas do professor

**Tipo de colaborador:** no cadastro de pessoas, escolha **Mensalista**, **Horista**, **Estagiário** ou **Professor**. Para mudar muitos de uma vez, use a Manutenção geral.

**Cadastrar as horas-aula:**
1. Vá em **Cadastros › Hora-aula** e clique em **Nova hora-aula**.
2. Informe **Código**, **Descrição**, **Início** e **Fim** da aula e quanto ela **Vale (minutos)**.
3. Se quiser, preencha:
   - as tolerâncias de atraso e de saída;
   - a **Presença mínima (%)**: quanto da aula o professor precisa estar presente para ela contar como dada;
   - o prêmio, com o fator.
4. Escolha os **Eventos** de aula dada, não dada, falta e prêmio. São eles que vão para a folha.
5. Clique em **Salvar**. Uma hora-aula que já está na agenda de algum professor não pode ser excluída.

**Professor no cadastro de pessoas:**
1. Em **Tipo de colaborador**, escolha **Professor**. O campo **Horário** e a seção **Jornada** somem, e no lugar do horário aparece **Horas-aula**.
2. Em **Horas-aula**, escolha as aulas que ele dá. Cada uma aparece embaixo, e o **×** tira da lista.
   - O **+** cadastra uma hora-aula nova sem sair do cadastro.
   - O **✎** edita a última escolhida.
3. Em **Aulas do professor**, escolha quando ele dá essas aulas:
   - **pelo calendário:** clique nos dias. Os dias marcados ficam verdes; o número no canto é quantas aulas já há no dia. Clicar num dia também mostra as aulas dele, com o **×** para tirar uma;
   - **ou por dias da semana num período:** marque os dias e o **De** / **Até** (no máximo 400 dias). Vale quando nenhum dia está marcado no calendário.
4. Clique em **Lançar aulas**. Num cadastro novo, as aulas são lançadas quando você **salva** o colaborador.
   - Aulas que já estão lançadas não se repetem.
   - Marque **Substituir** para trocar as aulas que já estão nesses dias.
   - A ordem das aulas do dia (1ª, 2ª…) segue o horário de início.

Professor sem nenhuma hora-aula não salva: o campo fica **vermelho**. Qualquer campo que impede salvar o cadastro fica vermelho até ser corrigido.

**Pela tela da hora-aula:** em **Cadastros › Hora-aula**, abra a aula. Em **Professores** aparece quem dá essa aula de hoje em diante: dias, período e quantas aulas.
- Para **Vincular professor**: escolha a pessoa, o período e os dias da semana. Se ela ainda não for do tipo Professor, o sistema pergunta se pode mudar.
- **Desvincular** tira essa aula do professor de hoje em diante. As aulas passadas ficam como estão.

### 6.4 Fiscais (Portaria 671)

- **AFD – Arquivo Fonte de Dados**: escolha a **Empresa** e clique em **Gerar e baixar**. Antes, preencha uma vez e clique em **Salvar configuração**: **Nº de registro do REP-P no INPI**, **CPF do responsável** e **Local de prestação de serviços**.
- **AEJ – Arquivo Eletrônico de Jornada**: escolha **Empresa**, colaboradores (opcional) e período, depois **Gerar e baixar**.

> **Dica:** confira o arquivo no Validador de Arquivos do MTE. A assinatura digital (.p7s) é feita com o certificado ICP-Brasil da empresa.

### 6.5 Usuários e Dispositivos (QR)

**Usuários** (somente o master cria):
1. Em **Configurações › Usuários**, informe **Login**, **Base (cliente)** e **Senha** (em branco = o sistema gera).
2. Marque as **Empresas liberadas** (nenhuma marcada = todas) ou **Master (todas as bases)**.
3. Clique em **Criar usuário**.

<!-- print -->
<figure class="print"><figcaption>Usuários e aparelhos conectados</figcaption></figure>
<!-- /print -->


**Dispositivos (QR)** — para conectar o app:
1. Em **Configurações › Dispositivos (QR)**, informe **Nome** (ex.: Tablet Portaria), **Local** e **Empresa**.
2. Clique em **Gerar QR**.
3. No app, leia esse QR (veja o capítulo 9). Na lista, use **Ver QR** para mostrar de novo ou **Revogar** para desativar o aparelho. Aparelho revogado mostra **Reativar**: o QR que ele já tem volta a valer. Usuário desativado também tem **Reativar** e volta a entrar com a senha que tinha.

### 6.5.1 Log de alterações

Em **Configurações › Log de alterações** aparece tudo o que foi alterado na base. Cada linha mostra:
- quando;
- o **usuário** responsável e o endereço de acesso (IP);
- o **módulo** (`API_CADASTRO`, `API_FECHAMENTO`, `API_EPI`, `API_ACESSO`…) e a **ação** (criar, alterar, excluir, aplicar…);
- o **colaborador** envolvido.

Na edição de um cadastro aparece **só o que mudou**: o campo, o valor antigo (riscado) e o novo.

- Filtre por **período**, **colaborador**, **módulo**, **usuário**, **ação** ou texto. Clique no nome de um colaborador para ver só as alterações dele.
- **Exportar (CSV)** baixa o que está filtrado.
- Senhas, fotos, assinaturas e arquivos nunca vão para o log. CPF e PIS aparecem mascarados.
- O log não pode ser alterado nem apagado. Só usuários sem restrição de empresa consultam.

### 6.6 Cancelar e ativar um cliente (somente o master)

**Cancelar:**
1. Em **Configurações › Bases**, clique na **lixeira** (ícone vermelho) na linha do cliente. A base em uso não aparece com o botão: entre em outra base antes.
2. Informe a **Data do cancelamento** e o **Motivo**.
3. Marque o **termo** e clique em **Tirar do ar**.
4. Na data, a base **sai do ar**: os usuários, os aparelhos e as sessões do cliente são desligados. **Nenhum dado é apagado**, nem pelo botão, nem por rotina automática.

Guardar os dados em zip e descartar rosto, NR-1 e GPS são feitos **à mão**, pelo responsável, no servidor. O procedimento está em `docs/conformidade/TERMO-cancelamento-manual.md`.

**Ativar:**
1. Na **Lixeira**, clique em **Ativar** na linha do cliente.
2. Escolha o **Motivo**:
   - reversão do cancelamento;
   - pagamento / liberação de dívida;
   - outro.
3. Descreva a **Documentação** que libera a base. Por exemplo: nº do aditivo, comprovante de pagamento ou e-mail do cliente.
4. Se quiser, anexe o arquivo (PDF, PNG ou JPG, até 8 MB).

A base volta ao ar com os usuários e aparelhos que o cancelamento desligou. Cada ativação fica em **Ativações**, com quem fez, quando, o motivo, a documentação e o anexo para baixar. Esse registro não pode ser alterado.

Campo obrigatório que falta fica **vermelho**.
### 6.7 Ligar ou desligar o NR-1 (somente o master)

Em **Configurações › NR-1**, clique em **Ligar** ou **Desligar**. Para ligar, informe a **base legal e a avaliação de impacto**, o **nome completo** e o **CPF** do responsável, e aceite o **termo de ciência**. Para desligar, basta o nome e o CPF. Cada troca fica registrada de forma permanente (nome, CPF, data, hora, endereço de acesso e o texto aceito).

> **Dado sensível:** o índice emocional do NR-1 só aparece para o usuário master, e cada consulta fica registrada. Ele é apoio à avaliação de riscos psicossociais, **não é diagnóstico**.

---

## 7. Documentos e mensagens

### 7.1 Publicar um documento para assinatura no app

1. Vá em **Publicações › Documentos** e clique em **Publicar documento**.
2. **Passo 1 – Conteúdo**: informe o **Título** e a **Descrição**. Escolha:
   - **Enviar arquivo** (PDF, Word .docx, JPG, PNG ou HTML, até 15 MB), ou
   - **Escrever o documento** no editor (use **Marcar lugar da assinatura** para indicar onde assinar).
3. **Passo 2 – Onde assinar**:
   - PDF: arraste na página para desenhar o quadro da assinatura (ou marque **Sempre na última página**).
   - Texto/HTML: **No fim do documento** ou **Onde está o marcador {{ASSINATURA}}**.
4. **Passo 3 – Colaboradores**: filtre e marque (**Marcar os filtrados**).
5. Clique em **Publicar para assinar**.

<!-- print -->
<figure class="print"><figcaption>Documentos para assinatura</figcaption></figure>
<!-- /print -->


O colaborador assina no app com o dedo e tira uma foto na hora.

### 7.2 Acompanhar assinaturas

- **Dashboards › Assinaturas** (aba **Painel**): documentos publicados, assinaturas feitas, pendentes, semelhança facial média, quem mais tem pendência e últimas assinaturas.
- **Publicações › Documentos** (aba **Documentos**): clique num documento para ver quem assinou, quando, a semelhança do rosto e o local (📍 mapa). Botões **Ver original** e **Arquivar** (some das listas e do app, sem apagar as assinaturas).
- **Publicações › Buscar e baixar**: filtre por colaborador, empresa, documento, **Situação** (Assinados/Pendentes), **Origem** (Fechamento/Manual) e período. Use **Baixar selecionados** ou **Baixar tudo do filtro** (ZIP).

### 7.3 Mensagens para o app

O RH pode deixar um recado que aparece no app **antes** da confirmação do ponto.

1. Abra o cadastro da pessoa (já salvo), bloco **Contato**, seção **Mensagens para o app**.
2. Escreva a **Mensagem**.
3. Em **Mostrar**, escolha **Toda vez que bater o ponto** ou **Só uma vez (até dar OK)**.
4. Defina quantos segundos **Fica aberta** e, se quiser, **De / Até**.
5. Clique em **Adicionar**. A lista mostra se a mensagem já foi vista. O **X** desativa.

---

## 8. Módulo EPI completo

### 8.1 Visão geral do fluxo

1. **Cadastrar os materiais** (com CA, quando houver).
2. **Montar os perfis por cargo** (quais itens cada cargo usa).
3. **Dar entrada no estoque**.
4. **Entregar** ao colaborador (sai o termo) e, quando for o caso, **devolver**.
5. Controlar com **Painel**, **Inventário**, **Transporte**, **Descarte** e **Movimentos e termos**.

<!-- print -->
<figure class="print"><figcaption>Painel de EPI: validade dos CAs, trocas, quem está com o quê e estoque</figcaption></figure>
<!-- /print -->


### 8.2 Cadastrar material (Materiais e CAs)

1. Vá em **Materiais e EPIs › Materiais e CAs** e clique em **Novo material** (ou clique num material para editar).
2. Preencha **Código** e **Descrição** e escolha o **Tipo** (EPI, UNIFORME, FERRAMENTA, MATERIAL).
3. Se tiver **CA**, digite o número: validade, fabricante e situação vêm da **base oficial** do Ministério do Trabalho (e a descrição é sugerida).
4. Informe **Troca a cada (dias)**, **Estoque mínimo**, **Valor unitário (R$)** e marque **Controla estoque** e **Ativo**.
5. Clique em **Salvar**.

<!-- print -->
<figure class="print"><figcaption>Lista de materiais com CA, troca e estoque</figcaption></figure>
<figure class="print"><figcaption>Material aberto: o CA puxa validade e fabricante da base oficial; a foto vem do ConsultaCA, de arquivo ou da câmera</figcaption></figure>
<!-- /print -->


> **Aviso:** se o CA não estiver na base oficial, aparece **CA fora da base oficial** — só clique em **Salvar assim** se tiver certeza.

#### Foto do item

Depois de salvar o material:
- **Do ConsultaCA**: clique em **Abrir no ConsultaCA** e **arraste a foto** do equipamento para o quadro. Ou clique com o botão direito na foto, **Copiar endereço da imagem**, cole no campo e clique em **Usar link**.
- **Enviar arquivo** ou **Tirar foto** (câmera).

### 8.3 Perfis por cargo

1. Vá em **Materiais e EPIs › Perfis por cargo** e clique em **Novo perfil**.
2. Informe **Código** e **Nome do perfil** (ex.: OPERACIONAL / PRODUÇÃO).
3. Em **Itens**, adicione os materiais e ajuste **Qtd** e **Troca (dias)**.
4. Em **Cargos que usam este perfil**, marque os cargos.
5. Clique em **Salvar**.

<!-- print -->
<figure class="print"><figcaption>Perfis por cargo (botão Exportar itens por cargo no topo)</figcaption></figure>
<figure class="print"><figcaption>Editor do perfil: itens, quantidade, troca e cargos</figcaption></figure>
<!-- /print -->


- A tabela **Cargos** mostra quais ainda estão **sem perfil**.
- **Exportar itens por cargo** gera uma planilha (CSV, abre no Excel) com uma linha por cargo × item.

### 8.4 Estoque: dar entrada

1. Vá em **Materiais e EPIs › Estoque** e clique em **Entrada**.
2. Escolha o **Almoxarifado**, informe a quantidade (e o valor unitário, se quiser) de cada item.
3. Em **Observação**, anote nota fiscal ou fornecedor.
4. Clique em **Dar entrada**.

**Exportar o estoque:** em **Materiais e EPIs › Estoque**, clique no botão de baixar e escolha Excel ou PDF. Depois escolha o que exportar:
- **Completo:** todos os almoxarifados;
- **Este estoque:** o almoxarifado escolhido na tela;
- **Selecionar estoques:** marque quais.

Cada linha traz o código e o nome do almoxarifado, o item, a quantidade, o valor unitário cadastrado e o valor total, com subtotal por almoxarifado e total geral.

<!-- print -->
<figure class="print"><figcaption>Estoque: entrada, inventário, descarte, transporte e o histórico</figcaption></figure>
<!-- /print -->


**Almoxarifados:** clique em **Almoxarifados** para cadastrar ou alterar (Código e Nome).

### 8.5 Entregar EPI

1. Vá em **Materiais e EPIs › Entregar e devolver** e busque o colaborador por nome ou crachá.
2. Os itens do perfil do cargo aparecem já **marcados** quando a pessoa nunca recebeu ou a troca venceu (ou vence em 7 dias).
3. Ajuste as quantidades. Para item fora do perfil, use **Adicionar outro item**.
4. Escolha o **Motivo** e o **Almoxarifado**. Os dois começam vazios: se faltar algum, aparece o aviso e o campo fica vermelho.
5. Clique em **Entregar selecionados** e escolha como confirmar:
   - **Leitura facial** — foto do colaborador (conferida com o cadastro) e foto do item (opcional: **Pular foto do item**).
   - **Senha do almoxarifado** — você confirma com a sua senha do site.
6. Na mensagem de sucesso, clique em **Abrir o termo** (PDF).

<!-- print -->
<figure class="print"><figcaption>Busque a pessoa pelo nome ou crachá</figcaption></figure>
<figure class="print"><figcaption>Os itens do cargo aparecem prontos: confira e clique em Entregar selecionados</figcaption></figure>
<!-- /print -->


> **Dica:** **Só montar a requisição** grava o pedido para entregar depois. Ele aparece em **Requisições aguardando entrega** com o botão **Entregar agora**.
>
> **Aviso:** se a pessoa estiver **sem face cadastrada**, o termo sai com a foto, mas sem a conferência do rosto.

### 8.6 Devolver EPI

1. Em **Entregar e devolver**, abra o colaborador e clique em **Devolver**.
2. Marque os itens, a quantidade e o motivo de cada um.
3. Escolha o **Almoxarifado** e clique em **Devolver selecionados**.
4. Confirme (leitura facial ou senha). Sai o termo de devolução.

A aba **Histórico** do colaborador mostra todos os movimentos com o botão **Termo**.

### 8.7 Transporte entre almoxarifados

1. Em **Materiais e EPIs › Estoque**, clique em **Transporte** (precisa ter pelo menos dois almoxarifados).
2. Escolha **Origem**, **Destino**, o **Transportador** e as quantidades.
3. Clique em **Tirar foto e registrar** e confirme.
4. Quando o material chegar, em **Movimentos e termos**, clique em **Chegou**.

<!-- print -->
<figure class="print"><figcaption>Transporte: origem, destino, transportador e itens</figcaption></figure>
<!-- /print -->


### 8.8 Inventário (por almoxarifado)

1. Em **Materiais e EPIs › Estoque**, clique em **Inventário** e escolha o **Almoxarifado**.
2. Digite a quantidade **Contado** de cada item. Item em branco não entra na contagem.
3. **Preencher vazios com o do sistema** ajuda quando a maioria confere.
4. Clique em **Concluir inventário** → **Concluir e gerar o termo**. O estoque daquele almoxarifado passa a ser o contado.
5. O histórico mostra cada inventário com o botão **Termo**.

<!-- print -->
<figure class="print"><figcaption>Inventário de um almoxarifado: digite o contado e veja a diferença na hora</figcaption></figure>
<!-- /print -->


### 8.9 Descarte

1. Em **Materiais e EPIs › Estoque**, clique em **Descarte**.
2. Escolha o **Almoxarifado**, o **Responsável pelo descarte**, as quantidades e o motivo de cada item.
3. Clique em **Tirar foto e registrar** e confirme (foto do responsável e do item, ou senha). Sai o termo de descarte.

<!-- print -->
<figure class="print"><figcaption>Descarte: almoxarifado, responsável, quantidade e motivo de cada item</figcaption></figure>
<!-- /print -->


### 8.10 Movimentos e termos

**Filtrar:**

1. Vá em **Materiais e EPIs › Movimentos e termos**. A tela abre com os últimos 30 dias.
2. Use os filtros do topo: **Pessoa ou código** (nome, crachá ou o código, ex.: ENT-000012), **De** / **Até**, **Tipo** (entregas, devoluções, transportes, descartes) e **Situação**.
3. Clique em **Filtrar** (ou tecle Enter no campo da pessoa). O botão com o funil riscado limpa os filtros.

**Baixar termos em lote:**

1. Marque as caixinhas dos movimentos (só os concluídos têm termo) — ou a caixinha do cabeçalho para marcar todos da lista filtrada.
2. Clique em **Baixar termos (ZIP)** para receber um arquivo com um PDF por termo (nome = código + colaborador), ou em **PDF único** para um só PDF com todos os termos em sequência (bom para imprimir).
3. Até 300 termos por vez — para mais, filtre um período menor.

**Nos pendentes:** **Concluir** (foto ou senha) ou cancelar. **Em trânsito:** **Chegou** confirma a chegada no destino.
<!-- print -->
<figure class="print"><figcaption>Movimentos e termos (abra o PDF do termo de cada um)</figcaption></figure>
<!-- /print -->

### 8.11 Painel de EPI

Em **Materiais e EPIs › Painel**, os cartões mostram: **CAs vencidos**, **CAs vencendo**, **Em uso com CA vencido**, **Trocas vencidas**, **Trocas em N dias**, **Itens em circulação**, **Itens em estoque**, **Abaixo do mínimo** e **Pendentes / em trânsito**. Clique num cartão para ir à lista.

- **Quem está com o quê**: filtre por pessoa, cargo ou item. Clique numa pessoa para abrir a entrega.
- **Base oficial de CA**: mostra quando foi atualizada. Ela se atualiza sozinha todo dia às 03:15, direto da base do governo.

### 8.12 Configurações de EPI

Em **Materiais e EPIs › Configurações**:
- **Avisar CA vencendo com (dias)** e **Avisar troca com (dias)**.
- **Impedir entrega sem estoque** (desligado = o estoque pode ficar negativo).
- Textos dos termos: **Termo de entrega**, **de devolução**, **de transporte** e **de descarte** (use {EMPRESA}, {ORIGEM} e {DESTINO}).
- Lista dos **Gestores de materiais** e dos **Motivos**.

<!-- print -->
<figure class="print"><figcaption>Configurações: alertas, textos dos termos, gestores e motivos</figcaption></figure>
<!-- /print -->


Clique em **Salvar**.

### 8.13 Gestor de materiais

1. Marque a pessoa como **Gestor de materiais (EPI)** no cadastro (bloco **Trabalho**).
2. No app, o gestor abre **Meus EPIs**, confirma o rosto e toca em **Almoxarifado (gestor de materiais)**.
3. Ele usa as mesmas abas do almoxarifado do app (seção 9.8), sem precisar do login do site.

---

### 8.14 Assinatura nos termos

Todos os termos (entrega, devolução, transporte e descarte) levam a **assinatura desenhada** da pessoa, além das fotos:

1. Depois da confirmação (leitura facial ou senha do almoxarifado), abre o quadro **assinatura**.
2. A pessoa assina com o dedo, a caneta ou o mouse, acima da linha. **Limpar** apaga para assinar de novo.
3. **Confirmar assinatura** conclui o movimento. A assinatura aparece no PDF do termo com o nome, o crachá e a data — e entra no código de verificação (hash).
4. Sem a assinatura o termo não é concluído.

<!-- print -->
<figure class="print"><figcaption>Quadro de assinatura do termo (site)</figcaption></figure>
<!-- /print -->
### 8.15 Baixar relatórios (Excel ou PDF com fotos)

Nas telas **Painel**, **Estoque** e **Movimentos e termos** há o botão de **download** (⤓) no canto de cima:

1. Clique no ⤓ e escolha **Excel (.xlsx)** ou **PDF com as fotos dos itens**.
2. O relatório sai com o que está na tela:
   - **Painel:** resumo dos indicadores, validade dos CAs, trocas vencidas e próximas, quem está com o quê e itens abaixo do mínimo;
   - **Estoque:** saldo de cada material (do almoxarifado escolhido ou de todos) e as últimas movimentações;
   - **Movimentos:** a lista com os **mesmos filtros** aplicados (pessoa, período, tipo e situação).
3. No **Excel**, cada parte vira uma aba, com cabeçalho, filtros e datas no formato do Excel. No **PDF**, cada linha traz a **foto do item** (as fotos do cadastro do material, até 4 por movimento).

<!-- print -->
<figure class="print"><figcaption>Botão de download: Excel ou PDF com as fotos dos itens</figcaption></figure>
<!-- /print -->
## 9. App de ponto

### 9.1 Instalação do APK

1. Peça ao RH ou à TI o arquivo de instalação do app (APK) da sua empresa.
2. Copie para o celular/tablet Android e toque no arquivo.
3. Se o Android pedir, permita a instalação de apps desta fonte.
4. Abra o app e permita o uso da **câmera** e da **localização**.

> **Aviso:** instale o APK apenas a partir do arquivo entregue pela sua empresa.

### 9.2 Conectar o aparelho

1. No site, gere o QR em **Configurações › Dispositivos (QR)** (seção 6.5).
2. No app, em **Como este aparelho vai ser usado?**, escolha:
   - **Celular pessoal** — uma pessoa; fica logada até tocar em Sair.
   - **Quiosque** — aparelho da empresa, usado por todos.
3. Toque em **Ler QR code** e aponte para o QR na tela do computador.
4. Sem câmera? Toque em **Digitar manualmente** e preencha **Endereço do servidor** e **Token do dispositivo** (informados pela TI), depois **Conectar**.

> **Dica:** depois de conectado, o app funciona **offline**: baixa as faces com internet e envia os pontos quando a rede voltar.

### 9.3 Tela inicial

Mostra o nome da empresa e do aparelho, **ONLINE/OFFLINE**, relógio, GPS e quem está logado. Botões:
- **Marcação de Ponto** (reconhecimento facial)
- **Espelho** (horas do período)
- **Comprovantes** (pontos batidos)
- **Documentos** (assinar)
- **Meus EPIs** — toque no botão ou **arraste o dedo da direita para a esquerda** na tela inicial
- **Mais opções**

<!-- print -->
<div class="cels"><figure class="cel"><figcaption>Tela inicial do app</figcaption></figure><figure class="cel"><figcaption>Mais opções</figcaption></figure></div>
<!-- /print -->


No rodapé aparece **MODO PESSOAL** ou **MODO QUIOSQUE**.

### 9.4 Marcar o ponto

1. Toque em **Marcação de Ponto**.
2. Olhe para a câmera e aproxime o rosto.
3. Se houver **Mensagem para você** do RH, leia e toque em **OK, li a mensagem** (ou espere fechar sozinha).
4. Se a pessoa tiver mais de um vínculo, escolha em qual registrar.
5. Abre a confirmação em **tela cheia** com seu nome, foto, relógio, o **último ponto** e uma contagem de **4 segundos**. Continue olhando para a câmera.
   - **Registrar agora** registra sem esperar.
   - **Cancelar** desiste.
6. Ao terminar, toca um **bip** (dois toques) e aparece **Ponto registrado** com a hora.

<!-- print -->
<div class="cels"><figure class="cel"><figcaption>Marcação de ponto (câmera)</figcaption></figure></div>
<!-- /print -->


> **Avisos:**
> - Se o rosto sair da câmera durante a contagem, o ponto **não** é registrado.
> - Se você acabou de bater (menos de 1 minuto), o app mostra "Ponto já registrado" e não repete.
> - O celular precisa estar com **Data e hora automáticas** ligadas. Se não estiver, o app pede para ativar e oferece **Abrir ajustes de data e hora**.
> - Se houver documentos para assinar, a confirmação avisa.

**Modo pessoal x quiosque:**
- **Pessoal**: a pessoa fica logada; para bater o ponto precisa ser reconhecida de novo a cada vez.
- **Quiosque**: reconhece qualquer pessoa, troca sozinho e desloga quando o rosto sai da câmera.

> **Dica:** se o rosto não for confirmado, o app pode pedir o **CPF** para confirmar.

### 9.5 Comprovantes

- Toque em **Comprovantes** e confirme o rosto.
- Cada comprovante mostra hora, data, colaborador, vínculo e situação: **NSR** (gravado no servidor), **ENVIADO**, **PENDENTE** (aguardando internet) ou **FALHA**.

<!-- print -->
<div class="cels"><figure class="cel"><figcaption>Comprovantes</figcaption></figure></div>
<!-- /print -->


### 9.6 Espelho de ponto e PDF

1. Toque em **Espelho** e confirme o rosto (ou **Consultar pelo CPF**).
2. Use as setas para mudar de período ou toque no período para ver a lista (**Atual** e os apurados do histórico).
3. Veja **Banco de horas** (saldo anterior, créditos, débitos, saldo atual), **Totais do período**, férias/afastamentos e o **Dia a dia**.
4. Toque num dia para ver o cálculo (eventos, abono, batidas e origem).
5. Toque em **Ver / baixar em PDF** e depois em **Salvar / compartilhar**.

<!-- print -->
<div class="cels"><figure class="cel"><figcaption>Espelho: banco de horas no topo e o dia a dia</figcaption></figure></div>
<!-- /print -->


### 9.7 Documentos com assinatura

1. Toque em **Documentos** e confirme o rosto (ou **Consultar pelo CPF**).
2. Abra o documento e leia (use + / − para ampliar).
3. Toque em **Assinar**, assine **com o dedo** no quadro (**Limpar** recomeça) e toque em **Continuar: foto**.
4. Olhe para a câmera e toque no botão para tirar a foto e assinar.
5. Depois de assinado, use **Salvar / compartilhar**.

### 9.8 Meus EPIs

1. Toque em **Meus EPIs** ou arraste o dedo para o lado na tela inicial.
2. Confirme o rosto (ou **Entrar pelo CPF**).
3. Veja **Comigo agora** (itens, quantidade, data que recebeu e quando trocar) e **Minhas requisições** (aguardando retirada, entregue, cancelada).

<!-- print -->
<div class="cels"><figure class="cel"><figcaption>Meus EPIs (o gestor vê o botão do almoxarifado)</figcaption></figure></div>
<!-- /print -->


> Para pedir material, fale com o almoxarifado ou com o gestor de materiais. Se você for gestor, aparece o botão **Almoxarifado (gestor de materiais)**.

### 9.9 Mais opções

| Opção | O que faz |
|---|---|
| **Editar fotos (RH)** | Cadastrar, trocar ou remover fotos — pede usuário e senha do site |
| **Almoxarifado (EPI)** | Requisições e entrega de EPI — com o login do site |
| **Sincronizar agora** | Baixa as faces e envia os pontos pendentes |
| **Este aparelho** | Modo quiosque, trocar vínculo, sair, desconectar |

<!-- print -->
<div class="cels"><figure class="cel"><figcaption>Almoxarifado com o login do site</figcaption></figure><figure class="cel"><figcaption>Requisições pendentes</figcaption></figure></div>
<div class="cels"><figure class="cel"><figcaption>Nova entrega: itens da função</figcaption></figure><figure class="cel"><figcaption>Painel (monitorar)</figcaption></figure></div>
<div class="cels"><figure class="cel"><figcaption>Apuração das entregas</figcaption></figure><figure class="cel"><figcaption>Materiais (cadastrar)</figcaption></figure></div>
<div class="cels"><figure class="cel"><figcaption>Inventário</figcaption></figure><figure class="cel"><figcaption>Descarte</figcaption></figure></div>
<!-- /print -->


#### Editar fotos (RH)

1. Entre com usuário e senha do site.
2. Filtre **Todos**, **Com foto** ou **Sem foto** e escolha a pessoa.
3. Siga as poses na tela (de frente, virar para a esquerda, para a direita...) e confira em **Salvar esta foto?**.
4. **Remover foto** apaga (precisa de internet).

> Sem internet, a foto fica guardada e já vale no aparelho; vai para o servidor quando a rede voltar.

#### Almoxarifado (EPI) no app

Entre com o login do site (ou como gestor de materiais). Abas:

| Aba | O que faz |
|---|---|
| **Pendentes** | Requisições aguardando; toque em **Entregar** |
| **Nova entrega** | Busque o colaborador, ajuste os itens (função e outros) e toque em **Entregar agora** ou **Só salvar a requisição** |
| **Painel** | CAs vencidos/vencendo, trocas, estoque, quem está com o quê |
| **Apuração** | Movimentos por período, tipo e pessoa; toque para abrir o termo |
| **Materiais** | **Cadastrar material**, editar e **Tirar foto do item** |
| **Inventário** | Digite o contado e toque em **Concluir inventário** |
| **Descarte** | Itens, responsável e **Descartar com foto** |

A entrega e o descarte são confirmados por **Leitura facial** (foto da pessoa conferida com o cadastro + foto do item) ou **Senha do almoxarifado**.

> **Aviso:** a sessão do almoxarifado **encerra sozinha após 5 minutos parado**.

#### Este aparelho (menu)

- **Modo quiosque: LIGADO/desligado** — troca o modo (pede senha de administrador).
- **Trocar vínculo** — para quem tem mais de um cadastro.
- **Sair** — desloga a pessoa (modo pessoal; pede senha de administrador).
- **Desconectar aparelho** — apaga os dados locais e volta ao login (pede senha de administrador).

> A **senha de administrador** é o login e a senha de qualquer usuário ativo do site desta base.

### 9.10 Inatividade

- Sem toque por **2 minutos** nas telas de ponto, espelho, comprovantes, documentos ou EPIs, o app volta sozinho para a tela inicial.
- No almoxarifado, a sessão encerra após **5 minutos** parado.

---

### 9.11 EPI sem internet

O almoxarifado continua funcionando no celular mesmo sem internet — para o **gestor de materiais** e para o **almoxarife que entra com o login do site**:

1. Com internet, abra **Meus EPIs → Almoxarifado (gestor de materiais)** pelo menos uma vez: o app guarda no aparelho os materiais, as pessoas, os itens de cada cargo, quem está com o quê, o estoque e as requisições pendentes.
2. Sem internet, aparece o aviso **Sem internet** no topo. Continuam funcionando: **Pendentes** (entregar requisições), **Nova entrega**, **Inventário** e **Descarte** — com a foto e a leitura facial normalmente.
3. Cada operação fica guardada no aparelho com a **data e hora reais** de quando aconteceu.
4. Quando a internet volta, tudo é enviado **sozinho**, na ordem. O termo é gerado no servidor com a hora real e a observação "Registrado sem internet".
5. Se o servidor recusar uma operação (por exemplo, uma requisição que já foi cancelada no site), ela vai para a lista de **não aceitas** e **as outras continuam sendo enviadas** — a fila nunca trava.

<!-- print -->
<div class="cels"><figure class="cel"><figcaption>Sem internet: as operações ficam guardadas e sobem quando a conexão voltar</figcaption></figure></div>
<!-- /print -->

**Login do site sem internet:**

- Entre **uma vez com internet** no Almoxarifado do app com seu usuário e senha do site. O celular guarda uma liberação **só deste aparelho** e a sua senha **protegida** (nunca em texto).
- Depois disso, sem internet, a mesma tela de login aceita o usuário e a senha e abre o almoxarifado com os dados guardados. A confirmação por **senha** também funciona offline (conferida no celular).
- A liberação vale **30 dias** e **renova a cada login com internet**. Se vencer, é só entrar de novo com internet — nada do que ficou guardado se perde.
- Se o usuário for desativado no site, a liberação deixa de valer.

> **Dica:** Painel, Apuração e Materiais precisam de internet. O **Meus EPIs** do colaborador mostra a última versão guardada quando o celular está sem conexão.
### 9.12 Devolução pelo celular

No **Almoxarifado** do app (gestor de materiais ou login do site), aba **Devolução**:

1. Busque quem está devolvendo (nome ou crachá). Aparecem os itens que estão com a pessoa.
2. Use **+ / −** em cada item ou **Devolver tudo**.
3. Escolha o **Motivo** (os marcados "não volta ao estoque" vão para descarte/perda) e o **Almoxarifado** que recebe.
4. Toque em **Devolver com foto**: confirme com a leitura facial do colaborador (e a foto do item). No login do site também dá para confirmar com a senha.
5. Sai o **termo de devolução**. Sem internet, a devolução fica guardada e é enviada sozinha depois (ver 9.11).

<!-- print -->
<div class="cels"><figure class="cel"><figcaption>Devolução: itens que estão com a pessoa, motivo e almoxarifado</figcaption></figure></div>
<!-- /print -->
### 9.13 Assinar e compartilhar o termo no celular

- **No almoxarifado do app:** depois das fotos, a pessoa **assina com o dedo** no quadro **Assinatura do termo** e toca em **Confirmar**. No aviso de sucesso aparece **Ver e compartilhar o termo**.
- **Em Meus EPIs:** a lista **Minhas entregas e devoluções** tem o botão **Termo** em cada movimento concluído. Ele abre o PDF no celular com **Salvar / compartilhar** (WhatsApp, e-mail, Arquivos…). Com internet, o app já **guarda os termos** sozinho, e eles abrem **sem internet**.
- **Feito sem internet no almoxarifado:** no aviso de sucesso, **Ver o comprovante (provisório)** mostra na hora os itens, a data e hora, as fotos e a assinatura (e dá para salvar/compartilhar). O termo oficial, com código e verificação, sai quando o celular enviar os dados.

<!-- print -->
<div class="cels"><figure class="cel"><figcaption>Assinatura do termo com o dedo</figcaption></figure><figure class="cel"><figcaption>Meus EPIs: botão Termo em cada entrega e devolução</figcaption></figure></div>
<!-- /print -->
### 9.14 Detalhes do item (foto do ConsultaCA)

Toque na **foto/ícone de um EPI** (em Meus EPIs ou nas telas do Almoxarifado) para ver os **detalhes**: a foto grande do item, o **CA** com validade, situação e fabricante (da base oficial), o tipo, a troca e quanto a pessoa tem ou quanto há em estoque.

A foto é a do **cadastro do material** — no site, em **Materiais e EPIs › Materiais**, arraste a foto do ConsultaCA para o quadro (uma vez por material). Depois de aberta uma vez, a foto fica guardada no celular e aparece até sem internet.

<!-- print -->
<div class="cels"><figure class="cel"><figcaption>Detalhes do item: foto, CA, validade, fabricante e troca</figcaption></figure></div>
<!-- /print -->
### 9.15 Menu do EPI (arrastar para o lado)

No menu do app, **arraste o dedo da direita para a esquerda** (ou toque em **Materiais e EPIs**) para abrir o **menu Materiais e EPIs**, com botões grandes como os do ponto:

- **Meus EPIs** — o que está com você e os seus termos (pede o rosto, como hoje).
- **Almoxarifado:** **Entregar**, **Pendentes**, **Devolução**, **Descarte**, **Inventário**, **Painel**, **Apuração** e **Materiais**. Ao tocar, o app pergunta como entrar: **Login do portal** (usuário e senha do site — funciona sem internet depois do 1º acesso) ou **Sou gestor de materiais** (pelo rosto). Depois de entrar, já abre direto na função escolhida.
- **Fica logado enquanto estiver no EPI:** sair do almoxarifado volta para o menu do EPI sem pedir login de novo, e não há corte por inatividade. O menu mostra quem está logado (🔓) e um botão **Sair**.
- **Ao voltar para a tela de início** (botão voltar ou **arrastar para a direita** no menu do EPI), o acesso do entregador/gestor é **encerrado** — para usar o almoxarifado de novo, entra outra vez.

<!-- print -->
<div class="cels"><figure class="cel"><figcaption>Menu do EPI: botões grandes; os do almoxarifado pedem o login</figcaption></figure></div>
<!-- /print -->
## 10. Perguntas frequentes e solução de problemas

**Esqueci minha senha do site.**
Peça ao usuário master para gerar uma nova senha em **Configurações › Usuários**.

**O app não reconhece meu rosto.**
- Procure um lugar com boa luz e olhe de frente.
- Confira com o RH se a sua foto está cadastrada (filtro **Sem foto** em **Editar fotos (RH)**).
- Toque em **Sincronizar agora** para baixar as faces atualizadas.

**Aparece "Rosto de outra pessoa — use Sair no menu para trocar".**
O aparelho está em modo pessoal com outra pessoa logada. Use **Este aparelho › Sair** (pede senha de administrador) ou ligue o modo quiosque.

**O ponto ficou PENDENTE nos comprovantes.**
O aparelho estava sem internet. O ponto fica guardado e é enviado quando a rede voltar. Para forçar, use **Sincronizar agora**.

**Aparece "Aparelho desativado no painel".**
O dispositivo foi revogado no site. Os pontos continuam guardados no celular. Gere um novo QR, use **Desconectar aparelho** e conecte de novo.

**O app pede para ativar data e hora automáticas.**
Em **Ajustes → Data e hora** do celular, ligue **Data e hora automáticas** e volte ao app.

**Incluí uma batida e caiu no dia errado.**
Dê duplo clique na batida no Tratamento de Ponto e corrija **Pertence a** (Mesmo dia, Dia seguinte ou Dia anterior).

**Mudei um feriado, horário ou parâmetro e o cálculo não mudou.**
Recalcule: aceite o recálculo oferecido, use **Calcular** no Tratamento de Ponto ou **Rotinas › Recálculo**. Se o período estiver fechado, feche de novo.

**Preciso corrigir um mês já fechado.**
Use **Abrir período anterior** (ou **Reabrir** no Histórico), corrija e faça um **novo fechamento**.

**O dashboard aparece vazio.**
Os painéis usam os totais do cálculo/fechamento. Calcule ou feche o período, ou escolha outras datas.

**O AFD importado não trouxe as marcações de alguém.**
O PIS/CPF do arquivo não bate com nenhum cadastro. Corrija o cadastro: as marcações guardadas entram depois.

**O CA aparece como vencido.**
Atualize a base em **Materiais e EPIs › Painel › Atualizar agora**. Se continuar vencido, troque o material por um com CA válido.

**A entrega de EPI deu erro de estoque.**
Se **Impedir entrega sem estoque** estiver ligado, dê **Entrada** no estoque antes de entregar.

**O documento não aparece no app do colaborador.**
Confira se ele foi incluído na publicação e se o documento não foi arquivado. No app, confirme o rosto da pessoa certa (ou consulte pelo CPF).

---

## 11. Glossário

| Termo | Significado |
|---|---|
| **AEJ** | Arquivo Eletrônico de Jornada (Portaria 671): jornadas, marcações, ausências e banco de horas |
| **AFD** | Arquivo Fonte de Dados: arquivo legal com todas as marcações do relógio/REP |
| **Abono** | Lançamento que justifica uma falta ou atraso, transferindo as horas para um evento de abono |
| **Almoxarifado** | Local de estoque dos materiais e EPIs |
| **Apuração (horário)** | Forma de calcular o dia: **Britânico** (horário fixo) ou **Jornada** (carga do dia) |
| **BH** | Banco de horas: saldo de horas a favor ou contra o colaborador |
| **CA** | Certificado de Aprovação do EPI, emitido pelo Ministério do Trabalho, com validade |
| **Cerca virtual** | Área (centro + raio) onde o colaborador deve bater o ponto pelo app |
| **Crachá** | Número de identificação do colaborador no ponto |
| **DSR** | Descanso Semanal Remunerado |
| **Duplo vínculo** | Mesma pessoa com mais de um cadastro (empresas ou folhas diferentes) |
| **EPI** | Equipamento de Proteção Individual |
| **Escala** | Sequência de dias de trabalho e folga que se repete (12x36, 6x1...) |
| **Evento** | Tipo de hora gerada pelo cálculo (hora extra, falta, atraso, adicional noturno...) |
| **F.M.** | Falta de marcação: batida que falta no dia (batidas ímpares) |
| **Fechamento** | Encerramento do período de apuração, com banco de horas e resumo |
| **Folha** | Número do colaborador na folha de pagamento |
| **H. Virada** | Hora em que o dia "vira" para as batidas; batidas antes dela pertencem ao dia anterior |
| **HE** | Hora extra |
| **Inventário** | Contagem física do estoque de um almoxarifado, que ajusta o sistema ao contado |
| **Modo quiosque** | Aparelho compartilhado por todos, que desloga quando a pessoa sai da câmera |
| **NSR** | Número Sequencial de Registro: número único e sem lacunas de cada marcação no REP |
| **Parâmetro** | Conjunto de regras de cálculo (hora extra, banco de horas, compensação) |
| **Perfil por cargo** | Lista de EPIs, quantidades e periodicidade de troca de um cargo |
| **Período de apuração** | Intervalo de datas que a empresa trata e fecha (ex.: de 21 a 20) |
| **PIS** | Número do PIS/PASEP do trabalhador |
| **Quitação (BH)** | Transformar o saldo do banco em hora extra ou atraso, zerando o saldo |
| **REP / REP-P** | Registrador Eletrônico de Ponto. REP-P = REP por programa (app e navegador) |
| **Requisição** | Pedido de EPI montado para entregar depois |
| **Termo** | PDF que comprova entrega, devolução, transporte, descarte ou inventário |
| **Tolerância** | Minutos permitidos antes de gerar atraso ou hora extra |
| **Vigência** | Período em que um horário ou escala vale para o colaborador |
