# Mapa de telas do SITE (painel web) do PROJECT_ERP

Este arquivo descreve o SITE do PROJECT_ERP: o painel web aberto no navegador do computador, usado pelo RH, pelo gestor e pelo administrador para cadastrar colaboradores, tratar o ponto, fechar o período, tirar relatórios, cuidar dos EPIs e configurar o sistema. O app de ponto do celular (onde o colaborador bate o ponto, vê o espelho e assina documentos) é outro programa e está descrito em MAPA_DE_TELAS_APP.md. Cada seção abaixo começa com "## [Site]" e traz o caminho no menu e o id da tela entre crases. O código do colaborador na folha de pagamento se chama "Folha" (nunca "Matrícula"). REP-P = ponto registrado pelo navegador ou pelo app.

## [Site] Menu e navegação do painel
Onde: barra azul do topo e barra lateral, em todas as telas.
Para que serve: o menu do topo escolhe o grupo e a barra lateral mostra as telas do grupo.
Botões e campos:
- Menu do topo: "Dashboards", "Cadastros", "Rotinas", "Relatórios", "Publicações", "Fiscais", "Materiais e EPIs", "Configurações". Clicar num grupo abre a primeira tela dele (Dashboards abre o Painel gerencial, Cadastros abre Pessoas, Rotinas abre Tratamento de Ponto, Relatórios abre Espelho de ponto, Publicações abre Documentos, Fiscais abre AFD, Materiais e EPIs abre o Painel de EPI, Configurações abre Usuários).
- "Registrar ponto" (Registrar ponto pelo reconhecimento facial): abre a tela de bater ponto pela câmera do computador.
- Etiqueta de situação: "conectando…", "API OK" (verde) ou a mensagem de erro (vermelho) quando o servidor não responde.
- Nome do usuário no canto direito (Minha conta: trocar senha ou sair): abre o menu da conta.
- Ao entrar no site, a primeira tela é sempre Dashboards › Painel gerencial.
- Quando sai uma versão nova do site, aparece "Nova versão disponível. Atualizar agora?".
Grupos da barra lateral: Cadastros (Pessoas, Empresas, Horários, Escalas, Hora-aula, Eventos, Calendários / feriados, Parâmetros e Hora Extra, Justificativas); Rotinas (Tratamento de Ponto, Tratamento coletivo, Ponto diário, Programação de abonos, Fechamento de período, Recálculo, Importar AFD, Limpeza de dias, Exportar para a folha, Manutenção geral); Materiais e EPIs (Painel, Entregar e devolver, Materiais e CAs, Perfis por cargo, Estoque, Movimentos e termos, Configurações); Relatórios (Espelho de ponto, Fechamento, Ocorrências, Banco de horas, Totalizador acumulado, Locais de registro); Dashboards (Painel gerencial, Absenteísmo, Risco NR-1 (psicossocial), Assinaturas); Publicações (Documentos, Buscar e baixar); Fiscais (Portaria 671) (AFD, AEJ); Configurações (Usuários, Dispositivos (QR), Bases de clientes, NR-1 (por base e empresa), Log de alterações).
Regras: "Bases de clientes" e "NR-1 (por base e empresa)" ficam escondidos e só aparecem para o usuário master.
Palavras que o usuário pode usar: menu, onde fica, não acho a tela, tela inicial, página inicial, sistema desconectado, API fora, atualizar versão.

## [Site] Login (entrar no site)
Onde: primeira tela ao abrir o site, título "PROJECT_ERP" e "Acesso restrito".
Para que serve: entrar no painel com usuário e senha (e o código do autenticador, quando o segundo fator está ligado).
Botões e campos:
- "Usuário" e "Senha"; botão "Entrar". Enter no campo Senha também entra.
- "Código do autenticador" (6 dígitos): só aparece quando a conta tem 2 fatores ligado.
- Mensagens de erro aparecem num quadro vermelho (ex.: "Informe usuário e senha").
Como fazer:
### Entrar no site
1. Digite o Usuário e a Senha e clique em "Entrar".
2. Se aparecer "Código do autenticador", abra o aplicativo autenticador no celular, digite os 6 dígitos e clique em "Entrar" de novo.
3. Se aparecer "Troque sua senha para continuar", troque a senha (veja a seção Trocar minha senha).
Palavras que o usuário pode usar: entrar, logar, login, acessar o sistema, senha errada, não consigo entrar, código de 6 dígitos, token, autenticador, dois fatores, 2FA.
Regras: a sessão se renova sozinha; se expirar, o site volta para o login. Senha vencida (90 dias) ou provisória obriga a trocar antes de usar o site. Usuário master pode ser obrigado a cadastrar o autenticador antes de continuar (a janela mostra "Obrigatório para o usuário master." e só tem "Sair" ou "Continuar").

## [Site] Minha conta — trocar senha, autenticador e sair
Onde: clique no nome do usuário no canto superior direito.
Botões e campos do menu: "Trocar minha senha", "Autenticador (2 fatores)", "Sair".
Trocar minha senha: campos "Senha atual", "Nova senha", "Repita a nova senha"; botões "Cancelar" e "Salvar".
Como fazer:
### Trocar a minha senha
1. Clique no seu nome no topo e em "Trocar minha senha".
2. Digite a senha atual, a nova e repita a nova.
3. Clique em "Salvar".
Regras da senha: pelo menos 8 caracteres, com letra maiúscula, letra minúscula, número e símbolo (ex.: ! @ # $ %). Não pode repetir as 5 últimas senhas. A senha vale 90 dias. Mensagens: "Preencha a senha atual e a nova.", "A repetição não confere com a nova senha.". Quando a troca é obrigatória, o botão "Cancelar" vira "Sair".
Palavras que o usuário pode usar: mudar senha, alterar senha, senha vencida, senha expirou, senha provisória, sair do sistema, deslogar, logout.

## [Site] Minha conta — autenticador (2 fatores)
Onde: nome do usuário no topo › "Autenticador (2 fatores)".
Para que serve: ligar ou desligar o segundo fator do login, usando um aplicativo autenticador no celular (Google Authenticator, Microsoft Authenticator, Authy…).
Como fazer:
### Ligar o autenticador
1. Abra "Autenticador (2 fatores)", digite "Sua senha" e clique em "Continuar".
2. No aplicativo do celular, leia o QR (ou digite a chave mostrada embaixo).
3. Digite em "2. Código que aparece no aplicativo" os 6 dígitos e clique em "Ligar".
### Desligar o autenticador
1. Abra "Autenticador (2 fatores)" (aparece "Ligado: o login pede a senha e o código de 6 dígitos do aplicativo.").
2. Digite "Sua senha" e o "Código do autenticador" e clique em "Desligar".
Palavras que o usuário pode usar: dois fatores, 2FA, MFA, autenticação em duas etapas, Google Authenticator, código no celular, QR do autenticador, perdi o celular.
Regras: depois de ligado, todo login pede a senha e o código de 6 dígitos.

## [Site] Pessoas (lista de colaboradores)
Onde: Cadastros › Pessoas · tela `pessoas`
Para que serve: lista os colaboradores com crachá, CPF, empresa, situação e se têm rosto (face) cadastrado; daqui se abre o cadastro de cada um.
Botões e campos:
- "Cadastrar": abre o cadastro de colaborador novo.
- "Nome / Crachá / CPF": busca enquanto digita; aceita nome parcial, sem acento ou com erro de digitação.
- "Situação": Todos, Somente ativos, Somente desligados.
- "Atualizar": recarrega a lista.
- Colunas (clique no título para ordenar; 2º clique inverte; 3º volta ao normal): Nome, Crachá, CPF, Empresa, Departamento, Cargo, Admissão, Face ("Com face" ou "Sem face"), Situação ("Ativo" ou "Desligado"), Ações.
- "ícone de lápis (Editar)" ou clique na linha: abre o cadastro da pessoa.
- "Anterior" / "Próxima": páginas de 30 pessoas, com "página X de Y · N registros".
Como fazer:
### Achar um colaborador
1. Digite parte do nome, o crachá ou o CPF em "Nome / Crachá / CPF".
2. Clique na linha para abrir o cadastro.
Palavras que o usuário pode usar: funcionário, colaborador, empregado, lista de funcionários, procurar funcionário, crachá, CPF, quem está sem foto, sem face, desligados, demitidos, ativos.

## [Site] Cadastro de colaborador — visão geral (novo ou editar)
Onde: Cadastros › Pessoas › "Cadastrar" (novo) ou clique numa pessoa (editar) · tela `pessoas`
Para que serve: todo o cadastro numa só tela, em 4 blocos que abrem e recolhem: 1 Pessoa, 2 Trabalho, 3 Jornada, 4 Contato.
Botões e campos do topo:
- Seta "Voltar para a lista" (fecha o cadastro).
- Setas "Cadastro anterior da lista" e "Próximo cadastro da lista".
- Busca "Abrir outro: nome, crachá ou CPF": abre outro cadastro sem voltar à lista.
- "Expandir tudo" / "Recolher tudo" (Abrir ou recolher todos os blocos).
- "Salvar" no topo e "Salvar colaborador" no rodapé (fazem a mesma coisa); "Cancelar" fecha sem salvar.
- Cada bloco recolhido mostra um resumo (ex.: nome, CPF, Crachá, Folha) e um sinal verde ou "falta N" (campos obrigatórios vazios).
- Campos obrigatórios têm * vermelho; legenda "obrigatório não preenchido".
Regras: o bloco Pessoa fica sempre aberto. Ao salvar com algo faltando, abre o bloco com problema, pinta o campo de vermelho e mostra "Falta preencher — ..." numa janela com "Fechar". Trocar de cadastro com alterações não salvas pergunta "Há alterações não salvas neste cadastro. Abrir outro mesmo assim (as alterações serão perdidas)?". Colaborador novo já vem com o próximo crachá livre e os valores mais usados da base. Mudar de tela com o cadastro aberto não perde o que foi digitado.
Palavras que o usuário pode usar: cadastrar funcionário, novo colaborador, admitir, admissão, editar cadastro, alterar dados do funcionário, ficha do funcionário.

## [Site] Cadastro de colaborador — bloco 1 Pessoa
Onde: cadastro de colaborador › bloco "1 Pessoa"
Botões e campos:
- Foto: "Escolher arquivo" (JPG ou PNG, até 8 MB), "Tirar foto" (abre a câmera: "Capturar" ou "Cancelar"), "Remover". A foto também é usada no reconhecimento facial do ponto (é a "face" do colaborador).
- "Nome completo *" (vira MAIÚSCULAS ao sair do campo), "Sexo *" (Masculino/Feminino).
- "CPF": máscara automática; mostra "✓ CPF válido" ou "CPF inválido — confira os números".
- "Duplo vínculo": caixa "Sim" + "Nº" (1 a 9). Para a mesma pessoa com mais de um cadastro (empresas ou folhas diferentes). O CPF na batida e no AFD passa a ter 12 dígitos: nº do vínculo + CPF; o PIS não muda.
- "PIS": máscara; sem PIS tudo bem, a batida vale pelo CPF.
- "Nascimento".
- "Crachá *" (só números) e "Folha *" (código do colaborador na folha de pagamento; se ficar vazia, copia o crachá).
Regras: se o CPF já existe em outro cadastro, aparece "Este CPF já está cadastrado em ..." com o botão "Marcar duplo vínculo nº N"; sem marcar o duplo vínculo, o cadastro não salva. Foto sem rosto detectado é gravada, mas o reconhecimento facial não vai funcionar. Se o rosto for parecido com o de outra pessoa, o sistema bloqueia e pergunta "Salvar esta foto mesmo assim? (só se forem pessoas diferentes, ex.: gêmeos)". A foto só é gravada ao clicar em Salvar.
Palavras que o usuário pode usar: foto, face, rosto, cadastrar rosto, biometria facial, CPF, PIS, crachá, matrícula (no sistema é "Folha"), número da folha, dois vínculos, duas empresas, gêmeos.

## [Site] Cadastro de colaborador — bloco 2 Trabalho
Onde: cadastro de colaborador › bloco "2 Trabalho"
Botões e campos:
- "Admissão *", "Salário (R$)".
- "Tipo de colaborador": Mensalista, Horista, Estagiário, Professor (Professor troca o Horário por Horas-aula; veja a seção do professor).
- "Empresa *", "Departamento *", "Centro de custo *", "Cargo *": cada um com "+" para criar um item novo ali mesmo (janela "Novo(a) ..." com "Código" e "Descrição" e botão "Criar"). Na Empresa o "+" e o lápis abrem o cadastro completo.
- "Gestor de materiais (EPI)": caixa que grava na hora; quem é gestor faz requisições e entregas de EPI pelo app ("Meus EPIs"). Só aparece depois de salvar o cadastro.
Palavras que o usuário pode usar: data de admissão, salário, mensalista, horista, estagiário, professor, setor, departamento, centro de custo, função, cargo, gestor de EPI, almoxarife.

## [Site] Cadastro de colaborador — bloco 3 Jornada
Onde: cadastro de colaborador › bloco "3 Jornada"
Botões e campos:
- "Horário *", "Parâmetros *", "Calendário", "Localização": com "+" (novo) e, em Horário e Parâmetro, lápis (editar o selecionado).
- "Jornada: horário ou escala (histórico)". No cadastro novo: "Tipo de jornada" = "Horário fixo (semanal)" ou "Escala (12x36, 6x1, revezamento...)"; com escala escolha a "Escala *" (+ cadastra nova, lápis edita). Com escala, o Horário fica só como referência e o cálculo segue a escala dia a dia.
- "Tolerância de atrasos *" e "Tolerância de hora extra *": "+" (Nova tolerância (abre a grade)) e lápis (Editar a tolerância selecionada).
- "Base mensal (horas) *" (padrão 220), caixas "Insalubridade" e "Periculosidade".
Regras: na edição, trocar o "Horário" do cadastro troca a jornada a partir de hoje; para outra data use a tabela de vigências (seção abaixo). Cadastro novo com escala: a escala vale desde a admissão.
Palavras que o usuário pode usar: horário de trabalho, jornada, turno, escala, 12x36, 6x1, revezamento, parâmetro, calendário de feriados, tolerância, base mensal, 220 horas, insalubridade, periculosidade.

## [Site] Cadastro de colaborador — troca de horário ou escala com data (vigências)
Onde: cadastro de colaborador (já salvo) › bloco "3 Jornada" › "Jornada: horário ou escala (histórico)"
Para que serve: guardar o histórico de horários e escalas da pessoa, cada um com data "De" e "Até".
Botões e campos:
- Tabela: "Tipo" (Horário ou Escala), "Jornada", "De", "Até" ("em diante" quando não tem fim), "ícone de lápis (Editar)", "ícone de lixeira (Excluir)". Sem histórico: "vale o horário do cadastro desde a admissão".
- "Nova vigência" / "Editar vigência": "Tipo", "Horário" ou "Escala", "De", "Até (vazio = em diante)"; botões "Incluir vigência" / "Salvar alteração" e "Cancelar edição".
Como fazer:
### Trocar o horário a partir de uma data
1. Abra o cadastro e o bloco Jornada.
2. Em "Nova vigência" escolha o Tipo, o Horário (ou a Escala) e a data "De".
3. Clique em "Incluir vigência", confira "Como o histórico vai ficar" e clique em "Confirmar e gravar".
Regras: o sistema ajusta sozinho o resto do histórico (divide, encurta, preenche buracos) e mostra antes de gravar. A data final não pode ser menor que a inicial.
Palavras que o usuário pode usar: troca de horário, mudar horário, mudança de turno, trocar escala, horário retroativo, histórico de horário, vigência.

## [Site] Cadastro de colaborador — grade de tolerância
Onde: cadastro de colaborador › "Tolerância de atrasos" ou "Tolerância de hora extra" › "+" ou lápis
Botões e campos: janela "Nova/Editar tolerância de atrasos" (ou "de hora extra") com "Código", "Descrição" (ex.: 10 MIN DIÁRIO) e uma linha para "Entrada", "Intervalo", "Saída" e "Diária" (total do dia), cada uma com minutos e a caixa "Abater?". Botões "Cancelar" e "Salvar".
Regras: deixe em branco o que não se aplica. "Abater" marcado = ao passar da tolerância conta só o excedente (tolerância 10, fez 15, conta 5); desmarcado = conta tudo (15). Vale para todos que usam essa tolerância.
Palavras que o usuário pode usar: tolerância, minutos de tolerância, 10 minutos, atraso tolerado, hora extra tolerada, abater tolerância.

## [Site] Cadastro de colaborador — bloco 4 Contato, férias, afastamentos e desligamento
Onde: cadastro de colaborador › bloco "4 Contato"
Botões e campos (Contato): "DDD tel *", "Telefone", "DDD celular *", "Celular", "E-mail".
Botões e campos ("Férias, afastamentos e desligamento"): "Tipo" (inclui Férias, Desligado e afastamentos), "Início", "Fim (retorno previsto)" (em Desligado vira "Data do desligamento"), "Observação", botão "Lançar" (ou "Salvar alteração"/"Cancelar" na edição). Mostra a conta de dias e avisa "acima de 30 dias" em férias. Tabela: Tipo, Início, Fim, Dias, Obs., lápis (Editar) e lixeira (Excluir).
Como fazer:
### Lançar férias ou afastamento
1. Abra o cadastro (já salvo) e o bloco Contato.
2. Escolha o Tipo, Início e Fim e clique em "Lançar".
### Desligar um colaborador
1. Em "Tipo" escolha "Desligado" e informe a "Data do desligamento".
2. Clique em "Lançar" e confirme "Confirma o desligamento? A pessoa deixa de aparecer como ativa.".
Regras: só dá para lançar depois de salvar o cadastro. Excluir pede confirmação; excluir um desligamento faz o colaborador voltar a ficar ativo. Neste bloco também ficam "Cerca virtual" e "Mensagens para o app".
Palavras que o usuário pode usar: férias, afastamento, atestado longo, licença, INSS, auxílio-doença, licença maternidade, demissão, demitir, desligar, rescisão, readmitir, telefone, celular, e-mail.

## [Site] Cadastro de colaborador — cerca virtual (local do ponto)
Onde: cadastro de colaborador (já salvo) › bloco "4 Contato" › "Cerca virtual (local do ponto)"
Para que serve: definir onde o colaborador pode bater o ponto pelo app. Pode ter várias cercas (centro + raio em metros); o ponto está dentro se cair em qualquer cerca ativa.
Botões e campos: mapa (toque no mapa marca o centro), botões de cada cerca já salva, "Nova cerca", "Nome do local (opcional)" (ex.: Matriz, Obra Centro), "Raio (metros, sem limite)" (padrão 200), "Cerca ativa", "Usar local da última batida" (usa o GPS da última batida pelo app), "Adicionar cerca" / "Salvar cerca", "Desativar esta cerca".
Como fazer:
### Criar a cerca virtual
1. Abra o cadastro salvo e o bloco Contato.
2. Clique em "Nova cerca", toque no mapa no local (ou "Usar local da última batida").
3. Ajuste o raio e o nome e clique em "Adicionar cerca".
Regras: sem centro marcado: "Toque no mapa para marcar o centro da cerca.". Os pontos fora da cerca aparecem em Relatórios › Locais de registro.
Palavras que o usuário pode usar: cerca virtual, geofence, GPS, localização, raio, bater ponto fora da empresa, local permitido, obra.

## [Site] Cadastro de colaborador — professor e aulas
Onde: cadastro de colaborador › "Tipo de colaborador" = Professor
Para que serve: para professor, o campo "Horário" e a Jornada somem e entram "Horas-aula" e a seção "Aulas do professor" (a agenda de aulas usada no cálculo).
Botões e campos:
- "Horas-aula *": lista "— adicionar hora-aula —", "+" (Cadastrar nova hora-aula), lápis (Editar a hora-aula escolhida na lista); as escolhidas viram etiquetas com "×" (Tirar da lista).
- "Aulas do professor": "Quais aulas" (caixas), calendário "Quando (clique nos dias)" (o número no dia = aulas no dia; clicar marca o dia e mostra as aulas, com "×" (Tirar esta aula)), "Desmarcar".
- "Ou lançar por dias da semana num período": Seg a Dom (Seg a Sex já marcados), "De", "Até" (padrão hoje até 31/12), "Tirar as aulas do período".
- "Substituir as aulas que já estão nesses dias" e "Lançar aulas".
Como fazer:
### Lançar as aulas de um professor
1. Em "Tipo de colaborador" escolha Professor e escolha as horas-aula.
2. Marque os dias no calendário ou use os dias da semana com De/Até.
3. Clique em "Lançar aulas" (cadastro novo: as aulas são lançadas ao salvar).
Regras: professor sem hora-aula não salva ("Professor: escolha pelo menos uma hora-aula no campo Horas-aula."). Dias marcados no calendário têm prioridade sobre os dias da semana. "Tirar as aulas do período" pede confirmação.
Palavras que o usuário pode usar: professor, aula, hora-aula, grade de aulas, agenda de aulas, lançar aulas, tirar aula.

## [Site] Registrar ponto (bater ponto pelo computador)
Onde: botão "Registrar ponto" no topo · tela `ponto` (título "Bater Ponto")
Para que serve: bater o ponto no computador pelo reconhecimento facial com prova de vivacidade (REP-P pelo navegador).
Botões e campos:
- "Ativar" e "Parar": ligam e desligam a câmera.
- Faixa de desafio: "Vire levemente para a ESQUERDA" e depois "Agora vire para a DIREITA"; ao passar mostra "Vivacidade OK" e "Identificando…".
- Quadro do resultado: "Reconhecido — N%", "Não reconhecido — N%" ou "Nenhum rosto cadastrado".
- Janela de confirmação com a foto: "Confirmar" ou "Cancelar". Com duplo vínculo, escolha "Duplo vínculo — registrar em:" a empresa/Folha.
- Depois de confirmar: "Ponto registrado" e o comprovante (NSR, Empregador, CNPJ/CPF, Local, Trabalhador, CPF, Data e hora, Registro INPI, Hash SHA-256) com "PDF assinado" e "Fechar" (fecha sozinho em 60 s).
- "Resumo dos últimos dias" com "↻ Atualizar": dias com marcações, abono, folga/DSR, "sem ponto", horas e saldo.
Como fazer:
### Bater o ponto pelo computador
1. Clique em "Registrar ponto" e em "Ativar".
2. Fique de frente; vire a cabeça para a esquerda e depois para a direita.
3. Confira a foto e clique em "Confirmar"; baixe o comprovante se quiser.
Palavras que o usuário pode usar: bater ponto, marcar ponto, registrar ponto, ponto facial, ponto no computador, webcam, comprovante de ponto, vivacidade.
Regras: o desafio recomeça se o rosto sumir por 2 s ou passar de 9 s. A câmera para ao sair da tela. Com NR-1 ligado, a mensagem mostra também o índice NR-1.

## [Site] Registrar ponto — detalhe do dia (marcações, abonos, virada)
Onde: Registrar ponto › "Resumo dos últimos dias" › clicar num dia
Botões e campos: cartões Trabalhado, Abonos, Previsto, Saldo. "Marcações" com "Nova" (janela "Nova marcação": "Hora", "Atividade" (Dia Normal, Férias, Afastamento, Desligado, Folga, Compensado, Ponte, Descanso, Feriado, Cred. Compensação, Maternidade), "Salvar"); por marcação "ícone de calendário (Mover para outro dia)" e "ícone de lixeira (Excluir)". "Abonos" com "Novo" (janela "Novo abono": "Justificativa", "Tempo (HH:MM)", "Salvar") e lixeira (Excluir). "Virada de dia": caixa "Marcações após 00:00 pertencem ao dia anterior". "Fechar".
Mover marcação: "Marcação atual", "Nova data", botão "Mover"; a hora é preservada e o dia da semana e o horário são recalculados.
Regras: excluir marcação ou abono pede confirmação. Para tratar o ponto de verdade, use Rotinas › Tratamento de Ponto.
Palavras que o usuário pode usar: incluir marcação, apagar batida, mover batida, abono rápido, virada, madrugada, turno noturno.

## [Site] Recursos gerais — listas de cadastro (Empresas, Horários, Escalas, Hora-aula, Eventos, Parâmetros)
Onde: menu Cadastros › Empresas, Horários, Escalas, Hora-aula, Eventos, Parâmetros e Hora Extra
Para que serve: todas essas telas abrem com uma lista no mesmo padrão; clicar numa linha abre a edição.
Botões e campos:
- "Novo": abre o cadastro em branco, já com o próximo código livre.
- "Pesquisar" (Código ou descrição…): filtra a lista enquanto digita.
- Coluna "Pessoas": número de colaboradores ativos que usam o item. Clicar no número (ícone de download) baixa uma planilha com Folha, nome e CPF de quem usa.
- Na edição: seta "Voltar para a lista", "ícone de lixeira (Excluir)" e "Salvar".
- Aviso "alterações não salvas" aparece no topo quando algo foi mudado.
Regras: ao voltar ou sair com alterações não salvas, pergunta "Alterações não salvas" com o botão "Sair sem salvar" (o que não foi salvo se perde). Excluir sempre pede confirmação. Se o servidor recusar ao salvar, abre "Não foi possível salvar", marca os campos com erro em vermelho e pula para a aba do campo.
Palavras que o usuário pode usar: lista, cadastro, pesquisar, buscar, exportar quem usa, baixar planilha, quantas pessoas usam, sair sem salvar.

## [Site] Recursos gerais — campos de hora (HH:MM)
Onde: telas de Horários e Parâmetros e Hora Extra
Para que serve: os campos de hora aceitam digitar só números.
Botões e campos:
- Digite "0800" e o campo vira "08:00". Formato HH:MM.
- Hora inválida fica em vermelho com o aviso "Hora inválida: use HH:MM (ex.: 08:00)". Minutos acima de 59 ou hora acima de 23 não são aceitos (campos de limite em horas, como no banco de horas, aceitam mais de 23 h).
Regras: com hora em vermelho, o Salvar mostra "Corrija as horas marcadas em vermelho antes de salvar."
Palavras que o usuário pode usar: hora inválida, campo vermelho, formato de hora, digitar horário, dois pontos.

## [Site] Empresas
Onde: Cadastros › Empresas · tela `empresas`
Para que serve: cadastro das empresas (empregador): dados, documentos, endereço, logo e período de apuração.
Botões e campos (lista):
- Colunas: "Código", "Razão social" (com nome fantasia abaixo), "Documento", "Cidade", "Período atual", "Pessoas".
- "Novo" abre "Nova empresa"; clicar numa linha abre "Edição de empresa".
Como fazer:
### Cadastrar uma empresa
1. Clique em "Novo".
2. Preencha Código, Razão social, Tipo de documento (CNPJ ou CPF) e Documento (obrigatórios).
3. Digite o CEP para preencher o endereço sozinho; complete Número.
4. Informe o Período de apuração atual (Início e Fim) e clique em "Salvar".
### Mudar o período de apuração
1. Abra a empresa, altere "Início" e "Fim" em "Período de apuração atual" e clique em "Salvar".
Palavras que o usuário pode usar: empresa, empregador, filial, CNPJ, CPF, razão social, período de apuração, competência, fechamento do mês, logo, logotipo.
Regras: Excluir pede confirmação ("Ela deixará de aparecer nas listas"); o botão de excluir não aparece numa empresa nova.

## [Site] Empresas — edição (campos)
Onde: Cadastros › Empresas › clicar na empresa · tela `empresas`
Botões e campos:
- Dados principais: "Código", "Razão social", "Nome fantasia", "Tipo de documento" (CNPJ/CPF), "Documento" (mostra "válido", "número inválido" ou "Incompleto"; aceita CNPJ alfanumérico), "CAEPF (opcional)", "CNO (opcional, obra)", "CEI (antigo)" (só aparece se já tiver, apenas para consulta), "Inscrição estadual", "Telefone".
- "Logo da empresa": arraste a imagem ou clique para selecionar. Só JPG ou PNG, máximo 5 MB. "X" (Remover logo).
- Endereço: "CEP" (busca na internet e preenche Endereço, Bairro, Cidade, UF), "Endereço", "Número", "Complemento", "Bairro", "Cidade", "UF". Sem internet ou CEP não encontrado: preencha à mão.
- Período de apuração atual: "Início" e "Fim". É o período padrão dos relatórios (espelho, fechamento, banco de horas) e dos arquivos AFD/AEJ quando se escolhe "período da empresa".
- Dados adicionais: "Mensagem do recibo de banco de horas" (até 300 caracteres).
Palavras que o usuário pode usar: CEP, endereço, CAEPF, CNO, CEI, inscrição estadual, recibo de banco de horas, trocar logo.

## [Site] Horários
Onde: Cadastros › Horários · tela `horarios`
Para que serve: jornadas de trabalho por dia da semana, com viradas e intervalos.
Botões e campos (lista):
- Colunas: "Código", "Nome" (com resumo), "Tipo" (Jornada, Britânico (horário fixo) ou Compensa atraso com hora extra), "Jornada semanal", "Pessoas".
- "ícone de copiar (Duplicar)": abre uma cópia com o próximo código e o nome terminando em "(cópia)".
Como fazer:
### Cadastrar um horário
1. Clique em "Novo" (vem pronto com Seg a Sex 08:00 12:00 13:00 17:00, Sábado dia livre e Domingo DSR).
2. Preencha "Código", "Nome" e escolha a "Apuração".
3. Ajuste a grade da semana e clique em "Salvar".
### Criar horário parecido com outro
1. Na lista, clique no ícone de copiar (Duplicar) do horário.
2. Mude o nome e as horas e clique em "Salvar".
Palavras que o usuário pode usar: horário, jornada, turno, horário de trabalho, carga horária, expediente, entrada, saída, almoço, intervalo, duplicar horário, copiar horário.
Regras: Excluir pede confirmação.

## [Site] Horários — apuração (tipo do horário)
Onde: Cadastros › Horários › edição, seção "Dados principais"
Botões e campos:
- "Código", "Nome" (ex.: 08:00 12:00 13:00 17:00).
- "Apuração": "Britânico (horário fixo)" compara cada batida com o horário previsto; chegar depois gera atraso, sair antes gera saída antecipada, com as tolerâncias da pessoa. "Jornada" apura pela carga do dia: o que passar é hora extra e o que faltar é atraso/falta, sem olhar o horário exato.
- Caixa "Compensa atraso com hora extra": só no britânico; os atrasos do dia são descontados das horas extras do mesmo dia. Fica desmarcada e bloqueada quando a apuração é Jornada.
- Um quadro azul explica o tipo escolhido.
Palavras que o usuário pode usar: britânico, horário fixo, apuração por jornada, compensar atraso, atraso com hora extra, tolerância.

## [Site] Horários — edição da semana
Onde: Cadastros › Horários › edição, seção "Configuração dos dias"
Botões e campos:
- Uma linha por dia (Seg a Dom). Colunas: "Dia", "Tipo" (Jornada, DSR, Compensado, Dia livre), "Entrada 01", "Saída 01", "Entrada 02", "Saída 02", "H. Virada", "Jornada" (calculada), "H. Desc." (horas descontadas em caso de falta; em branco = igual à jornada), "ícone de copiar (Copiar este dia para outros dias)".
- Número ao lado de cada hora (1, 2 ou 3): dia da marcação. 1 = mesmo dia, 2 = dia seguinte, 3 = dois dias depois. Clique para trocar. Use 2 quando passar da meia-noite (ex.: entra 22:00 e sai 06:00, saída no dia 2).
- "H. Virada": hora em que o dia "vira"; batidas antes dela pertencem ao dia anterior. Padrão 23:59; em turno noturno use algo como 12:00 no dia 2.
- "Jornada semanal" no topo soma os dias. Se a jornada do dia mostra "verificar", confira a ordem das horas ou o dia (1/2/3).
Regras: só um dia DSR e um dia Compensado por horário; ao escolher outro, pergunta se o anterior vira "Dia livre" ("Sim, trocar"). Para duas folgas use DSR + Dia livre. Copiar só funciona a partir de um dia de Jornada e copia para os outros dias que estão como Jornada (pede confirmação).
Palavras que o usuário pode usar: grade da semana, DSR, folga, descanso semanal, dia livre, sábado, domingo, compensado, turno noturno, virada, meia-noite, escala noturna, horas descontadas, falta.

## [Site] Horários — refeição flexível
Onde: Cadastros › Horários › edição, seção "Refeição flexível"
Para que serve: deixar o almoço/refeição em qualquer horário dentro de uma faixa, sem gerar atraso de refeição, desde que respeite o tempo do intervalo.
Botões e campos:
- Colunas: "Dia", "Usa flexível" (caixa), "Pode sair a partir de", "Tem que voltar até" (com o número 1/2/3 do dia; use 2 se a faixa passar da meia-noite).
- Os campos só ficam liberados em dias de Jornada com "Usa flexível" marcado.
- Caixa "Flexível único" (mesma regra do sistema anterior).
Palavras que o usuário pode usar: almoço flexível, refeição livre, intervalo flexível, horário de almoço variável, atraso de refeição.

## [Site] Escalas
Onde: Cadastros › Escalas · tela `escalas`
Para que serve: escalas de revezamento (12x36, 6x1...): uma sequência de dias que se repete a partir do início do ciclo.
Botões e campos (lista):
- Colunas: "Código", "Descrição", "Ciclo" (ex.: 1 trabalho x 1 folga/descanso), "Início do ciclo", "Pessoas".
Botões e campos (edição):
- "Código", "Descrição" (ex.: 12x36 NOTURNO), "Início do ciclo (1º dia da sequência)", "Horas base (min/mês)".
- Caixas: "Gera DSR nas folgas", "Diferenciar folga de descanso", "Calcula adicional noturno na escala", "Domingo trabalhado conta como dia normal", "Feriado trabalhado conta como dia normal", "Considera falta em feriado (escala de revezamento)", "Férias contam como dia normal", "Ponte conta como compensado".
Palavras que o usuário pode usar: escala, revezamento, 12x36, 6x1, 5x2, 4x2, 2x2, plantão, ciclo, folga, turno de revezamento.
Regras: Excluir pede confirmação.

## [Site] Escalas — sequência de dias
Onde: Cadastros › Escalas › edição, seção "Sequência de dias"
Botões e campos:
- Botões de modelo: "12x36", "6x1", "5x2", "4x2", "2x2" (substituem a sequência; pedem confirmação "Aplicar modelo"; se a descrição estiver vazia, recebe o nome do modelo).
- Tabela: "Dia" (1, 2, 3...), "Tipo" (Trabalho, Folga, Descanso), "Horário de trabalho" (só para Trabalho), "ícone de lixeira (Remover dia)".
- "Adicionar dia": inclui um dia de Trabalho no fim.
- Prévia: mostra os próximos 14 dias com bolinha verde (trabalho), roxa (folga) e branca (descanso).
Como fazer:
### Cadastrar uma escala 12x36
1. Clique em "Novo" e depois no modelo "12x36" (confirme "Aplicar").
2. Escolha o "Horário de trabalho" do dia de Trabalho.
3. Informe o "Início do ciclo" (primeiro dia trabalhado) e confira a prévia.
4. Clique em "Salvar".
Regras: a escala precisa ter pelo menos 2 dias.
Palavras que o usuário pode usar: sequência, dia de trabalho, dia de folga, prévia da escala, quando trabalha, início do ciclo errado.

## [Site] Hora-aula
Onde: Cadastros › Hora-aula · tela `horasaula`
Para que serve: períodos de aula dos professores: horário, quanto vale, tolerâncias e eventos de aula dada, não dada e falta.
Botões e campos (lista): "Código", "Descrição", "Horário" (início às fim), "Vale" (min), "Professores" (quantos têm a aula de hoje em diante).
Botões e campos (edição):
- "Código", "Descrição" (ex.: 1ª aula da manhã), "Início", "Fim", "Vale (minutos)" (quanto a aula vale no cálculo, ex.: 50).
- "Tolerância de atraso (min)", "Tolerância de saída (min)", "Presença mínima para contar (%)" (abaixo disso a aula não conta como dada).
- Caixas "Desconta o atraso da aula" e "Atraso único (conta uma vez no dia)".
- Eventos obrigatórios: "Aula dada", "Aula não dada", "Falta na aula".
- Caixa "Prêmio por aula (sobre as faltas)": mostra "Fator do prêmio" e "Evento do prêmio".
Como fazer:
### Cadastrar uma hora-aula
1. Clique em "Novo", preencha código, descrição, início, fim e "Vale (minutos)".
2. Escolha os três eventos (dada, não dada, falta) e clique em "Salvar".
Palavras que o usuário pode usar: hora-aula, aula, professor, faixa de aula, aula dada, aula não dada, falta na aula, prêmio por aula.
Regras: Excluir pede confirmação.

## [Site] Hora-aula — professores
Onde: Cadastros › Hora-aula › abrir uma hora-aula já salva, seção "Professores"
Botões e campos:
- Tabela: "Professor" (com crachá), "Dias", "Período", "Aulas", botão "Desvincular".
- "Vincular professor": "Professor", "De", "Até" (padrão hoje até 31/12), dias Seg a Dom (Seg a Sex marcados), botão "Vincular".
Como fazer:
### Vincular um professor à aula
1. Escolha o "Professor", ajuste "De"/"Até" e os dias da semana.
2. Clique em "Vincular". Se a pessoa não for do tipo Professor, o sistema pergunta "Mudar e vincular" (muda o tipo para Professor).
### Tirar a aula de um professor
1. Clique em "Desvincular" na linha e confirme. Tira de hoje até o fim do período; aulas passadas continuam como estão.
Palavras que o usuário pode usar: vincular professor, atribuir aula, grade de aulas, desvincular, tirar aula.

## [Site] Eventos
Onde: Cadastros › Eventos · tela `eventos`
Para que serve: eventos gerados no cálculo (hora extra, falta, atraso, adicional noturno...): fator, natureza, resumo e folha.
Botões e campos (lista): "Código", "Descrição", "Fator", "Natureza" (+ verde ou - laranja), "Resumo / folha" (com marcas "folha" e "resumo").
Botões e campos (edição):
- "Código", "Descrição" (ex.: HORA EXTRA 60%), "Fator (multiplicador)" (ex.: 1,60; usado nos valores e na tabela de hora extra).
- "Natureza": Positivos (proventos/créditos) ou Negativos (descontos/débitos); usada no dashboard e indicadores.
- Opções: "Mostrar no espelho do colaborador (app/web)", "Texto no espelho" (até 30 letras), "Disponível na web", "Verba monetária (valor em R$, não em horas)", "Evento de atestado (abono por atestado)".
- "Reflexo no DSR para:" Horista, Mensalista, Estagiário, Professor.
Regras: Excluir pede confirmação; valores já calculados continuam no histórico.
Palavras que o usuário pode usar: evento, verba, rubrica, código de folha, fator, HE 50%, HE 100%, provento, desconto, reflexo DSR, atestado, espelho.

## [Site] Eventos — resumo e folha de pagamento
Onde: Cadastros › Eventos › edição, seção "Resumo e folha de pagamento"
Para que serve: o evento de resumo agrupa eventos para o fechamento e define o que vai para a folha.
Botões e campos:
- "Evento de resumo / folha": lista (ou "não gera resumo / não vai para a folha").
- "ícone de mais (Novo evento de resumo/folha)" e "ícone de lápis (Editar o selecionado)": abrem uma janela com "Código", "Descrição", "Gera resumo (espelho e fechamento)", "Vai para a folha de pagamento", "Cancelar" e "Salvar".
Como fazer:
### Fazer um evento ir para a folha
1. Abra o evento e escolha um "Evento de resumo / folha" que tenha "folha".
2. Se precisar, clique no lápis e marque "Vai para a folha de pagamento", depois "Salvar".
3. Clique em "Salvar" no evento.
Palavras que o usuário pode usar: exportar para a folha, integração folha, resumo, fechamento, evento não aparece no espelho.
Regras: o lápis exige um resumo selecionado ("Selecione um evento de resumo.").

## [Site] Parâmetros e Hora Extra
Onde: Cadastros › Parâmetros e Hora Extra · tela `parametros`
Para que serve: regras de cálculo, eventos, banco de horas e tabela de hora extra. Cada colaborador usa um parâmetro.
Botões e campos (lista): "Código", "Descrição", "Pessoas", "ícone de copiar (Duplicar)" (abre a tela completa como cópia).
Clicar na linha abre o assistente simples em 3 passos: "Modalidade", "Regras", "Revisão". No topo: "Configurações avançadas" e "Lista".
Como fazer:
### Escolher a modalidade (assistente)
1. Abra o parâmetro (ou "Novo" e informe "Nome do parâmetro").
2. Passo Modalidade: "Banco de horas", "Hora extra" ou "Compensação mensal". Clique "Continuar".
3. Passo Regras: defina domingos/feriados ou os percentuais. Clique "Continuar".
4. Passo Revisão: confira e clique "Salvar parâmetros".
Palavras que o usuário pode usar: parâmetro, regra de cálculo, hora extra, HE, banco de horas, compensação, percentual, adicional, 50%, 100%.
Regras: "Novo" só funciona se já existir um parâmetro (senão: cadastre a partir de um existente com Duplicar). Depois de salvar: "Recalcule os períodos abertos no tratamento/fechamento."

## [Site] Parâmetros e Hora Extra — passo Regras do assistente
Onde: Cadastros › Parâmetros e Hora Extra › abrir parâmetro › Continuar
Botões e campos:
- Banco de horas (seg a sáb vão para o banco 1:1). Domingos e feriados: "Pagar como hora extra 100%", "Banco de horas 100%" (1h = 2h no banco) ou "Banco de horas 1:1".
- Hora extra: percentual para "Segunda a sexta", "Sábado" e "Domingos e feriados", com botões rápidos (50%, 60%, 70%, 100%, 150%, 200%). Aceita de 50% a 300% (CLT exige no mínimo 50%).
- Compensação mensal (créditos e débitos se compensam no mês). Domingos e feriados: "Pagar 100%" ou "Compensar 1:1".
- "Voltar" volta um passo.
Regras: se o parâmetro tiver configuração personalizada (ex.: cascata), aparece aviso; escolher uma modalidade a substitui. As regras valem para todos os colaboradores do parâmetro.
Palavras que o usuário pode usar: domingo, feriado, pagar em dobro, sábado, porcentagem da hora extra, convenção coletiva.

## [Site] Parâmetros e Hora Extra — configurações avançadas (Eventos e Cálculos)
Onde: Cadastros › Parâmetros e Hora Extra › abrir › "Configurações avançadas"
Botões e campos: "Código", "Descrição" e abas "Eventos", "Cálculos", "Banco de horas", "Mensal", "Tabela de HE diurna", "Tabela de HE noturna". Aba com erro ganha um ponto vermelho.
- Aba Eventos: qual evento recebe cada hora apurada (Horas normais, Horas faltas, Horas atrasos, Adicional noturno, Horas D.S.R, Horas D.S.R descontado são obrigatórios; também atraso refeição, saída antecipada, compensação, horas credoras/devedoras, férias, afastamento, aviso prévio, maternidade, intervalo 11 h e 35 h, in itinere, sobreaviso, reflexo DSR).
- Aba Cálculos: Intervalos (pré-cálculo com falta de marcação, intervalo automático pré-assinalado, pagamento integral do intervalo, "CLT – desconta intervalo acima de"); Hora extra (pelo dia da entrada, da marcação ou dia livre inteiro como extra; "Tabela de HE diurna" obrigatória, "Tabela de HE noturna"); Dias livres; Adicional noturno ("Início" e "Fim" obrigatórios, "Tolerância", desconto de intervalo, sobre HE noturna, até o fim da jornada); Outros (DSR trabalhado, intervalo 11 h interjornada, intervalo 35 h).
Palavras que o usuário pode usar: adicional noturno, interjornada, intervalo de 11 horas, 35 horas, pré-assinalado, configuração avançada.

## [Site] Parâmetros e Hora Extra — banco de horas e mensal
Onde: Configurações avançadas › abas "Banco de horas" e "Mensal"
Botões e campos (Banco de horas):
- "Transferência para o próximo mês": Crédito e Débito com "Transfere", "%" e "Limite (horas)". % vazio = transfere tudo; % menor que 100 manda só essa parte e o resto vai para o excedente.
- "Tolerância (minutos)". Personalização: "Tipo" (Normal ou Banco de horas progressivo), "Data inicial do ciclo", "Validade do crédito"/"Validade do débito" (dias, meses, anos), "Contabilizar vencimento".
- "Créditos" e "Débitos": "Adicionar linha"; cada linha tem "Ordem", "Origem", "%", "Destino", "Excedente", "P" (mostrar na coluna de percentual) e lixeira (Remover linha, pede confirmação).
Botões e campos (Mensal): "Férias", "Afastamento" (Mensal/Período), "Horas cascata" (Mensal/Semanal), "Cálculo de horista / estagiário", "DSR – tolerância de desconto (folga)" e "(feriado)".
Regras: com % abaixo de 100, ao salvar pede confirmação "Salvar assim".
Palavras que o usuário pode usar: saldo do banco, transferir saldo, vencimento do banco, validade das horas, limite do banco, excedente, banco progressivo.

## [Site] Parâmetros e Hora Extra — tabela de hora extra (faixas)
Onde: Configurações avançadas › abas "Tabela de HE diurna" / "Tabela de HE noturna"
Para que serve: define as faixas de hora extra por dia e qual evento (percentual) cada faixa gera.
Botões e campos:
- Sem tabela: botão "Criar tabela diurna/noturna". Sem tabela noturna, a HE noturna usa a diurna.
- "Código", "Descrição"; caixas "Diferenciar descanso do dia da semana", "Diferenciar compensado do dia da semana", "Distribuição noturna concatenada", "Diferenciar refeição em sobreaviso".
- Botões dos dias: Domingo a Sábado, Feriado, Folga, Descanso, Compensado (Descanso e Compensado só com a opção de diferenciar).
- "Horas extras": até 4 intervalos, cada um com "até" (horas), evento, fator e "ícone de borracha (Limpar)". Ex.: 1º até 02:00 = HE 60%; 2º até 99:59 = HE 100%. O último deve ser 99:59.
- "Sobreaviso", "Refeição", "Artigo 71 CLT": um evento cada.
- "Copiar a configuração de outro dia para ..." e "Aplicar ... em": "Seg a Sex" ou "Todos os dias" (pede confirmação).
Regras: dia sem faixa mostra aviso: as horas extras desse dia não serão pagas. Ao duplicar um parâmetro, o Salvar pergunta se cria cópia da tabela ("Criar cópia") ou usa a mesma do original (alterações valem para os dois).
Palavras que o usuário pode usar: faixa de hora extra, HE 60, HE 100, primeiras duas horas, hora extra no feriado, hora extra não paga, tabela de HE.

## [Site] Recursos gerais — atalho de cadastro dentro do cadastro de pessoa
Onde: Cadastros › Pessoas › cadastro do colaborador, campos Empresa, Horário e Parâmetro
Botões e campos:
- "+" (Cadastrar novo): abre o cadastro completo por cima da tela; ao salvar, volta e já seleciona o item novo. Para Parâmetro abre o assistente simples.
- "ícone de lápis (Editar o item selecionado)": edita o item escolhido; sem item escolhido avisa "Selecione primeiro um item para editar."
Regras: pelo atalho não dá para excluir. Clicar fora da janela fecha (pergunta se houver alterações não salvas).
Palavras que o usuário pode usar: criar horário pelo cadastro, novo parâmetro na pessoa, editar empresa do colaborador.

## [Site] Recursos gerais — caixa de seleção com busca
Onde: todas as telas do site
Para que serve: toda lista de escolha (caixa de seleção) abre uma janela com campo "Buscar…".
Botões e campos:
- Busca por código ou descrição, sem precisar de acento; várias palavras filtram juntas. Mostra quantos itens aparecem (ex.: 5/120) e "Nada encontrado".
- Abre com clique, Enter, Espaço, F4, Alt+seta para baixo ou digitando uma letra.
- Setas, PageUp/PageDown para andar; Enter escolhe; Esc ou Tab fecha sem mudar.
Palavras que o usuário pode usar: lista suspensa, combo, procurar na lista, filtro da lista, dropdown.

## [Site] Recursos gerais — menu lateral recolhível
Onde: barra lateral do site
Para que serve: recolher o menu para mostrar só os ícones.
Botões e campos:
- Seta no topo da barra: "Recolher menu" / "Expandir menu". Recolhido, o nome aparece ao passar o mouse no ícone. No computador o navegador lembra a escolha.
- Celular/tablet (tela até 1024 px): a barra fica só com ícones; a seta abre o menu por cima; escolher uma tela ou tocar fora fecha.
Palavras que o usuário pode usar: esconder menu, menu sumiu, só ícones, expandir menu, menu no celular.

## [Site] Recursos gerais — Mensagens para o app
Onde: Cadastros › Pessoas › cadastro do colaborador, seção "Mensagens para o app"
Para que serve: o RH escreve um recado que o colaborador vê no app antes da confirmação do ponto.
Botões e campos:
- "Mensagem" (até 600 caracteres), "Mostrar": "Toda vez que bater o ponto" ou "Só uma vez (até dar OK)", "Fica aberta (segundos)" (3 a 120, padrão 10), "De", "Até" (validade opcional), botão "Adicionar".
- Lista mostra se foi vista (vezes ou data) ou "ainda não vista"; "X" (Desativar) desliga a mensagem.
Regras: só aparece depois de salvar o colaborador; mensagem vazia não é aceita.
Palavras que o usuário pode usar: recado, aviso no app, comunicado, mensagem no ponto, notificar colaborador.

## [Site] Tratamento de Ponto — tela e navegação
Onde: Rotinas › Tratamento de Ponto · tela `tratamento` (o título na tela é "Ponto")
Para que serve: mostra o espelho de ponto de um colaborador, um dia por linha, e permite corrigir batidas, abonar, trocar horário e recalcular.
Botões e campos do topo:
- setas "Colaborador anterior (Alt + ←)" e "Próximo colaborador (Alt + →)": passam para o colaborador anterior ou o próximo da lista.
- "Buscar outros": abre a janela "Buscar colaborador". Digite parte do nome ou o crachá, use as setas ↑ ↓ e tecle Enter.
- "Cadastro": abre o cadastro do colaborador numa janela por cima (dados, jornada, férias). Quando você fecha o cadastro, a grade é recarregada.
- "De" / "Até" + "Carregar": mostra outro período.
- "Período da empresa": volta para o período de apuração da empresa.
- Avisos: "Este período já foi fechado…", com o botão "Abrir período anterior". Se o período da empresa já venceu, aparece o aviso "(vencido)" com o botão "Ir para o fechamento".
- Cartões de totais: "Faltas (dias)", "Dias abonados", "Dias com alerta" e os totais dos eventos do período.
Palavras que o usuário pode usar: espelho, cartão de ponto, folha de ponto, tratar ponto, corrigir ponto, próximo funcionário, trocar colaborador.

## [Site] Tratamento de Ponto — grade dos dias
Onde: Rotinas › Tratamento de Ponto · tela `tratamento`
Colunas: caixinha, "Status", seta "Detalhar", "Data", "Jornada", "Hora" (horário do dia), "Atv" (atividade), "Par" (parâmetro), "1ª E", "1ª S", "2ª E"… (batidas de entrada e saída), colunas dos eventos, "Outros eventos". Embaixo fica a linha "Totais do período".
- Ícone de status (passe o mouse para ver o nome): Dia correto, Batidas ímpares ou falta de marcação (F.M.), Falta, Folga / DSR, Feriado, Férias, Afastamento, Desligado, Dia ainda não calculado, Abonado.
- Batida do relógio, batida "Incluída manualmente", "F.M." (falta de marcação) e batida "Desconsiderada". O sinal +1 / -1 ao lado da hora indica dia seguinte / dia anterior. O alfinete abre no mapa o local da batida feita pelo app.
- Clique em "-" (espaço vazio) ou na faixa (Folga, Feriado, Falta, Abonado…): digite as horas ali mesmo (ex.: 0800 1200) e tecle Enter.
- Clique nas células Hora, Atv ou Par: digite o código ou o nome e tecle Enter para trocar o valor só daquele dia. Se o dia estiver marcado junto com outros, a troca vale para todos os marcados e pede confirmação ("Aplicar").
- O ícone de olho na coluna Hora ("Ver / editar o horário") abre o cadastro do horário. Ao salvar, a tela pergunta "Recalcular" o período.
- Clicar no valor de um evento marca só aquele dia e abre o Abono.
- Seleção de dias: use a caixinha ou clique na data. Shift+clique marca um intervalo.
Palavras que o usuário pode usar: batida, marcação, F.M., esqueceu de bater, batida ímpar, entrada, saída, dia seguinte, madrugada.

## [Site] Tratamento de Ponto — barra de ações
Onde: Rotinas › Tratamento de Ponto · tela `tratamento`
A maioria dos botões só funciona depois de marcar os dias.
- "Marcar todos" / "Desmarcar todos".
- "Incluir batidas": inclui batidas nos dias marcados, sempre com justificativa.
- "Restaurar": abre "Restaurar dias". As opções são "Remover batidas incluídas manualmente", "Voltar o horário do cadastro", "Voltar a atividade padrão", "Voltar o parâmetro do cadastro", "Voltar a virada do horário" e "Remover também os abonos". O botão de confirmar é vermelho.
- "Abono": lança abono nos eventos calculados.
- "Lançamento manual": abre a janela "Lançamento manual de evento", com "Evento" e "Horas (HH:MM)". O valor é somado ao evento do dia.
- "Troca de atividade", "Troca de horário", "Troca de parâmetro": escolha o novo valor e clique em "Aplicar".
- "Sobreaviso": abre um mini calendário com "Início" e "Fim" (padrão 18:00 e 07:00). O mesmo horário é lançado em cada data escolhida. A janela lista os sobreavisos "Já lançados no período", cada um com a lixeira (Excluir).
- "Sugerir inclusões": sugere batidas nos dias com F.M., usando o horário previsto.
- "F.M": mostra ou oculta as F.M. e as batidas desconsideradas.
- "Calcular": recalcula o período mostrado. Os abonos já lançados são mantidos.
Palavras que o usuário pode usar: abonar, atestado, hora extra, troca de horário, trocar escala do dia, folga, sobreaviso, plantão, recalcular, desfazer alteração.

## [Site] Tratamento de Ponto — como fazer
Onde: Rotinas › Tratamento de Ponto · tela `tratamento`
### Incluir batida esquecida
1. Marque o dia (ou vários) e clique em "Incluir batidas". Outra forma: clique no "-" do dia.
2. Escolha a "Justificativa *". O "+" ao lado cria uma justificativa nova.
3. Digite as horas separadas por espaço (ex.: 08:00 12:00 13:00 17:00). Se vários dias estiverem marcados, use "Mesmas horas para todos os dias".
4. Tecle Enter ou clique em "Incluir" / "Incluir em todos". Uma hora menor que a anterior conta como dia seguinte.
### Corrigir ou excluir uma batida
1. Clique uma vez na batida para abrir o menu: "Desconsiderar batida" (do relógio), "Restaurar batida", "Excluir batida incluída", "Remover F.M." ou "Incluir outra batida neste dia".
2. Com duplo clique, a janela mostra "Hora correta", "Pertence a" (Mesmo dia / Dia seguinte / Dia anterior), "O que fazer" e "Justificativa da correção *". Clique em "Aplicar".
### Lançar abono
1. Marque os dias e clique em "Abono".
2. Escolha o "Evento a abonar (ocorridos nos dias marcados)", em "Lançar abono em" escolha o evento de abono e escolha a "Justificativa".
3. Deixe marcado "Abonar o total do evento no dia" ou preencha "Ou só estas horas (HH:MM)". Clique em "Lançar abono".
### Aprovar sugestões
1. Clique em "Sugerir inclusões". As sugestões aparecem em verde.
2. Na barra que aparece, escolha "Aprovar todas", "Aprovar dias marcados" ou "Recusar". Para aprovar, escolha a justificativa.
Regras: a batida do relógio nunca é apagada (Portaria 671). Ela só é desconsiderada e continua guardada. Incluir ou corrigir batida exige justificativa. Excluir pede confirmação. Se o período já foi fechado, a primeira alteração pergunta "Este período JÁ FOI FECHADO… Continuar?" e depois é preciso fazer um novo fechamento. O abono só aceita eventos gerados pelo cálculo; sem eles aparece a mensagem "Não há eventos calculados nos dias marcados".

## [Site] Justificativas
Onde: Cadastros › Justificativas · tela `justificativas`
Para que serve: cadastra os motivos usados nas telas de ponto e de abono.
Botões e campos:
- "Pesquisar (código ou descrição)". A tecla Esc limpa a pesquisa.
- Quadro "De batidas": motivos para incluir ou corrigir batidas (Portaria 671).
- Quadro "De abonos": motivos usados no abono, no tratamento coletivo e na programação de abonos.
- "+ Nova": cria uma justificativa. Se ela já existir, a tela avisa.
- Colunas "Código" e "Descrição": clique no título para ordenar. Um novo clique inverte a ordem.
- "ícone de lápis (Renomear)" e "ícone de lixeira (Excluir)".
Como fazer:
### Criar justificativa
1. Clique em "+ Nova" no quadro certo, digite o texto e confirme.
Palavras que o usuário pode usar: motivo, justificativa, esqueceu de bater, relógio com defeito, atestado, motivo do abono.
Regras: excluir pede confirmação. O que já foi lançado com a justificativa continua mostrando o motivo.

## [Site] Tratamento coletivo
Onde: Rotinas › Tratamento coletivo · tela `coletivo`
Para que serve: procura inconsistências de vários colaboradores e trata em lote.
Botões e campos:
- "Empresa", "Departamento", "Cargo", "De", "Até", "Período da empresa".
- Tipos de inconsistência: "F.M. / batidas ímpares", "Falta", "Atraso", "Saída antecipada". O campo "Atraso/saída a partir de … min" vem com 5 minutos.
- "Buscar inconsistências": gera a lista com as colunas Colaborador, Data, Inconsistência e Detalhe. Os chips do resumo filtram a lista por tipo.
- "ícone de link (Abrir no tratamento individual)": abre o dia no Tratamento de Ponto.
- "Sugestão de inclusão": completa as batidas que faltam com o horário previsto. Vale só para F.M.
- "Abonar": pede "Evento de abono", "Justificativa", "Abonar o valor inteiro de cada ocorrência" ou "…ou só estas horas por dia (HH:MM)".
- "Trocar atividade do dia": pede "Nova atividade".
- "Lançar evento": pede "Evento" e "Horas por dia (HH:MM)".
Como fazer:
### Abonar várias faltas
1. Escolha os filtros e clique em "Buscar inconsistências".
2. Marque as linhas e clique em "Abonar". Escolha o evento de abono e clique em "Aplicar".
Palavras que o usuário pode usar: tratar em lote, vários funcionários, inconsistências, pendências, abonar todos, atrasos da equipe.
Regras: um aviso alerta quando parte do período já foi fechada. Dias sem nenhuma batida não recebem sugestão, porque são falta.

## [Site] Ponto diário
Onde: Rotinas › Ponto diário · tela `rot-diario`
Para que serve: trata um dia de todos os colaboradores na mesma tela.
Botões e campos:
- "Empresa", "Dia" (setas "Dia anterior" / "Próximo dia" e o botão "Hoje"), "Mostrar" (Todos / Com pendência (falta / ímpar / F.M.) / Sem batida / Com batida), "Buscar" (Nome, crachá ou departamento), "Atualizar".
- Colunas: Colaborador, Jornada, Batidas, Eventos, Situação.
- Campo "+ hora" na linha: digite as horas e tecle Enter para incluir.
- Clicar numa batida desconsidera (relógio), restaura ou exclui (incluída).
- "ícone (Abonar)" e "ícone (Recalcular o dia)" em cada linha.
- Com "Selecionar todos" ou as caixinhas, use em lote "Incluir batidas", "Abonar" ou "Recalcular".
Como fazer:
### Incluir a mesma batida para vários
1. Marque os colaboradores e clique em "Incluir batidas".
2. Digite as horas (ex.: 08:00 12:00 13:00 17:00) e clique em "Continuar".
Palavras que o usuário pode usar: ponto do dia, quem não bateu hoje, faltou hoje, conferência diária.
Regras: dia futuro mostra só as batidas, sem cálculo. Período fechado pede "Alterar mesmo assim". Uma batida menor que a anterior abre a pergunta "Batida depois da meia-noite?".

## [Site] Programação de abonos
Onde: Rotinas › Programação de abonos · tela `rot-progabono`
Para que serve: deixa abonos programados por data e colaborador. O cálculo aplica o abono sozinho quando calcula o dia.
Botões e campos:
- A lista tem as colunas Código, Descrição, "Abona → para", Quanto, Datas e Colaboradores. Clique numa linha para editar.
- "Nova programação", "Lista" (voltar), "Excluir", "Salvar".
- "Código *", "Descrição *", "Evento a abonar *", "Evento de abono (destino) *", "Justificativa", "Quanto abonar" (Todo o evento do dia / Até uma quantidade de horas), "Horas a abonar", "Só se o evento tiver no mínimo", "e no máximo".
- Quadro "Datas": use "Data" + "Adicionar", ou "De"/"Até" + "Só seg. a sex." + "Adicionar intervalo". O × tira a data.
- Quadro "Colaboradores": "Empresa", "Filtrar" e "Marcar / desmarcar todos da lista".
Como fazer:
### Programar abono
1. Clique em "Nova programação", preencha os eventos e as datas e marque os colaboradores.
2. Clique em "Salvar". Se houver datas que já passaram, a tela oferece recalcular para todos ou para quem você selecionar.
Palavras que o usuário pode usar: abono programado, acordo sindical, ponte de feriado, abonar data futura.
Regras: a exclusão pede confirmação.

## [Site] Fechamento de período
Onde: Rotinas › Fechamento de período · tela `fechamento-periodo`
Para que serve: fecha o período de apuração de cada empresa, transfere ou quita o banco de horas e reabre períodos.
Botões e campos (aba "Períodos abertos", um cartão por empresa):
- As etiquetas mostram "período aberto", "período vencido: feche para começar o próximo" ou "reaberto para consulta".
- "Fechar período". Com várias empresas, use "Selecionar todas" + "Fechar selecionadas".
- "Banco de horas": só consulta os saldos. O botão "Ir para o fechamento" leva ao fechamento.
- "Desfazer quitação": tira os pagamentos e descontos da quitação de um mês ("Ver quantos" e depois "Desfazer quitação").
- "Alterar período": muda as datas do período aberto.
- "Abrir período anterior" e "Voltar ao período aberto (…)" (volta sem recalcular nada).
- Aba "Histórico de fechamentos": escolha a "Empresa". A tabela mostra Período, Colaboradores, Banco de horas, Fechado em e Situação. O botão "Reabrir" abre o período só para consulta.
- "Atualizar".
Palavras que o usuário pode usar: fechar a folha, fechar o mês, fechar ponto, reabrir mês, banco de horas, zerar banco, pagar banco, período vencido.

## [Site] Fechamento de período — como fazer
Onde: Rotinas › Fechamento de período · tela `fechamento-periodo`
### Fechar o período
1. No cartão da empresa, clique em "Fechar período". Confira ou mude o "De" e o "Até".
2. Se quiser, marque "Quitar saldos positivos (vira hora extra)" e/ou "Quitar saldos negativos (vira atraso)". Elas vêm desmarcadas: sem quitar, o saldo segue como verba de banco.
3. Se quiser, deixe marcado "Espelho de ponto do período de cada colaborador" para publicar, e anexe documentos (PDF, .docx, imagem ou HTML, até 15 MB cada).
4. Marque "Conferi o tratamento de ponto e quero fechar" e clique em "Fechar período". Acompanhe a barra no cartão.
### Corrigir um mês já fechado
1. Clique em "Abrir período anterior" (ou em "Reabrir" no Histórico), trate o ponto e feche de novo.
Regras: o próximo período começa no dia seguinte à data final. Começar depois do período aberto deixa dias sem cálculo e pede "Entendi e quero fechar mesmo assim". Depois de alterar um período reaberto, é obrigatório fazer um novo fechamento, que substitui o anterior. Se existirem períodos fechados depois dele, feche-os de novo em ordem.

## [Site] Aviso de período vencido (ao entrar)
Onde: aparece sozinho logo depois do login no painel.
Para que serve: ao entrar, o sistema atualiza em segundo plano o resumo do período (fechamento automático). Se o período de alguma empresa já terminou, aparece a janela "Período de apuração vencido", com o nome da empresa e as datas: "O período terminou. Trate o ponto e faça o fechamento para iniciar o próximo período."
- "Ir para o fechamento": abre Rotinas › Fechamento de período. "Cancelar" fecha o aviso.
Palavras que o usuário pode usar: aviso ao entrar, período vencido, mensagem de fechamento, mês não fechado.
Regras: se o usuário não tiver permissão, o aviso não aparece. O aviso não fecha nada sozinho: quem fecha o período é o usuário.

## [Site] Recálculo
Onde: Rotinas › Recálculo · tela `rot-recalculo`
Para que serve: recalcula as marcações e os eventos de qualquer período, inclusive datas antigas. Dia futuro nunca é calculado.
Botões e campos: "Empresa", "De", "Até", "Quem" (Todos os colaboradores ativos / Escolher colaboradores…), "Recalcular". Uma barra mostra o progresso e, no fim, quantos deram erro.
Como fazer:
### Recalcular um período
1. Escolha a empresa e as datas.
2. Em "Quem", escolha todos ou "Escolher colaboradores…". Com "Escolher colaboradores…", a janela tem filtro e "Marcar / desmarcar todos"; clique em "Recalcular selecionados".
3. Confirme em "Recalcular".
Palavras que o usuário pode usar: recalcular, reprocessar, refazer cálculo, atualizar horas.
Regras: a data inicial não pode ser maior que a final. Se o período já foi fechado, reabra e feche de novo para o resumo e o banco refletirem o recálculo.

## [Site] Importar AFD
Onde: Rotinas › Importar AFD · tela `rot-afd`
Para que serve: importa o arquivo do relógio de ponto (Portaria 1510 ou 671) e leva cada marcação ao colaborador pelo PIS/CPF.
Botões e campos: "Arquivo AFD (.txt)" (máx. 45 MB), "Importar a partir de (opcional)", "Recalcular os dias importados", "Conferir arquivo". A conferência mostra Relógio (nº REP), Empregador, Marcações no arquivo, Já importadas antes, Novas para importar e Sem colaborador com esse PIS/CPF. Depois aparece o botão "Importar N marcação(ões)".
Como fazer:
### Importar o arquivo do relógio
1. Escolha o arquivo e clique em "Conferir arquivo".
2. Confira o resumo e clique em "Importar … marcação(ões)".
Palavras que o usuário pode usar: AFD, arquivo do relógio, importar batidas, pendrive do relógio, coletar marcações.
Regras: marcações já importadas (mesmo relógio e NSR) não entram de novo. Datas futuras e datas antes do corte ficam de fora. As marcações sem colaborador ficam guardadas e entram quando o cadastro for corrigido.

## [Site] Limpeza de dias
Onde: Rotinas › Limpeza de dias · tela `rot-limpeza`
Para que serve: apaga de vez tudo dos dias escolhidos.
Botões e campos: modo "Dias" (de uma data até outra) ou "Antes da admissão". Campos "Empresa", "De (vazio = desde o começo)", "Até" e "Quem" (Todos da empresa / Escolher colaboradores…). Os botões são "Ver quanto será apagado" e depois "Apagar N registro(s)".
Como fazer:
### Apagar dias
1. Escolha o modo, a empresa e as datas e clique em "Ver quanto será apagado".
2. Clique em "Apagar … registro(s)", digite LIMPAR (maiúsculas) e clique em "Apagar de vez".
Palavras que o usuário pode usar: apagar dias, limpar ponto, zerar dias, excluir marcações, apagar antes da admissão.
Regras: somente o usuário master pode usar. Não tem volta: apaga marcações, eventos, abonos, lançamentos, banco de horas, resumo do fechamento e locais. Só fica o registro legal do REP-P (AFD do app/navegador).

## [Site] Exportar para a folha
Onde: Rotinas › Exportar para a folha · tela `rot-folha`
Para que serve: gera o arquivo para o sistema de folha de pagamento com os eventos do período de apuração (os mesmos valores do relatório de Fechamento).
Botões e campos: "Empresa", "Data dentro do período", "Arquivo" (CSV separado por ; / TXT em posições fixas), "Horas" (Decimais 8,50 / Horas e minutos 08:30), "Identificar o colaborador por" (Número da Folha / Crachá), "Codificação" (ANSI / UTF-8), "Incluir desligados no período", "CSV com linha de cabeçalho", "Prévia", "Gerar arquivo".
Como fazer:
### Gerar o arquivo da folha
1. Feche o período antes de exportar.
2. Escolha a empresa e uma data do período e clique em "Prévia" para conferir.
3. Clique em "Gerar arquivo": o arquivo é baixado.
Palavras que o usuário pode usar: exportar folha, integração folha, arquivo para contabilidade, mandar horas para a folha.
Regras: só vão para o arquivo os eventos de resumo marcados "Vai para a folha" (Cadastros › Eventos). Colaborador sem número de Folha (ou sem crachá) fica fora e é listado num aviso. O TXT tem identificação (15) + evento (5) + quantidade (11) + tipo (H, D, V).

## [Site] Manutenção geral
Onde: Rotinas › Manutenção geral · tela `rot-manutencao`
Para que serve: altera vários colaboradores de uma vez. Cada manutenção ganha um número e guarda o valor anterior.
Botões e campos (aba "Nova manutenção"):
- "1 Colaboradores": filtros "Empresa", "Departamento", "Cargo", "Centro de custo", "Horário", "Escala", "Parâmetro", "Situação" (Ativos / Desligados / Todos), "Lote salvo" e "Nome, crachá ou Folha". Depois vêm "Marcar todos da lista", "Salvar lote" e "Excluir lote".
- "2 O que alterar": em "Campo", os grupos são Cadastro, Jornada, Tolerâncias e cálculo, Salário, Situação e Aparelhos. O valor depende do campo: novo horário ou escala com "A partir de", tipo (Mensalista/Horista/Estagiário/Professor), "Reajuste (%)", "Somar ao salário (R$)", férias ou afastamento (Tipo, Início, Fim) ou "Data do desligamento".
- "Aplicar em N colaborador(es)": pede confirmação.
- Aba "Histórico": colunas Nº, Quando, Quem, Alteração, Colaboradores (clique para ver "Antes" e "Depois") e o botão "Desfazer".
Como fazer:
### Trocar o horário de vários
1. Filtre e marque os colaboradores.
2. Em "Campo", escolha o horário, escolha o novo e a data "A partir de" e clique em "Aplicar".
Palavras que o usuário pode usar: alterar em massa, alteração em lote, férias coletivas, reajuste salarial, trocar horário de todos, desligar vários.
Regras: desfazer volta o valor anterior. As férias, os afastamentos e os desligamentos lançados ficam como excluídos. Quem já tem férias ou afastamento nas datas fica de fora, e o motivo aparece no resultado.

## [Site] Calendários / feriados
Onde: Cadastros › Calendários / feriados · tela `calendarios`
Para que serve: cadastra os feriados nacionais, estaduais e municipais usados no cálculo. Cada colaborador usa o calendário do seu cadastro.
Botões e campos: lista com Código, Calendário, Feriados e Colaboradores. Os botões são "Novo calendário", "Lista" e "Salvar". Campos "Nome do calendário *", "Cidade" e "Incluir Carnaval (ponto facultativo)". O botão "Buscar feriados da cidade" abre "Feriados encontrados"; marque os dias e clique em "Aprovar marcados". "+ Adicionar feriado" inclui uma linha com as colunas Data, "Repete todo ano", "Descrição (até 21 letras)", Origem e "Base da cidade". A "ícone de lixeira (Remover)" tira a linha.
Como fazer:
### Cadastrar feriados da cidade
1. Clique em "Novo calendário" e digite a cidade. Escolha a cidade na lista.
2. Clique em "Buscar feriados da cidade", marque os dias e clique em "Aprovar marcados".
3. Clique em "Salvar".
Palavras que o usuário pode usar: feriado, feriado municipal, ponto facultativo, carnaval, calendário, dia santo.
Regras: nada é gravado até salvar. Um feriado móvel (Sexta-feira Santa, Carnaval, Corpus Christi, Páscoa, Cinzas) não pode ser "repete todo ano": cadastre a data de cada ano. Se o feriado mudar em data que já passou, a tela oferece recalcular para todos ou para quem você escolher. Sair sem salvar pede confirmação.

## [Site] EPI — Painel
Onde: Materiais e EPIs › Painel · tela `epi-painel`
Para que serve: resumo de materiais e EPIs: validade dos CAs, trocas pela periodicidade, quem está com o quê, estoque e circulação.
Botões e campos:
- "Entregar": abre a tela Entregar e devolver.
- ícone de download (Baixar relatório (Excel ou PDF)): menu "Excel (.xlsx)" ou "PDF com as fotos dos itens".
- Cartões (clicáveis): "CAs vencidos", "CAs vencendo (N d)", "Em uso com CA vencido", "Trocas vencidas", "Trocas em N dias", "Itens em circulação", "Itens em estoque", "Abaixo do mínimo", "Pendentes / em trânsito". O cartão rola até o bloco certo; "Pendentes / em trânsito" abre Movimentos e termos já filtrado em Pendente; "Abaixo do mínimo" abre Estoque se não houver bloco de estoque baixo.
- Blocos: "Validade dos CAs" (mostra também quando a base oficial de CA foi atualizada; atualiza sozinha todo dia às 03:15), "Trocas pela periodicidade", "Quem está com o quê" (colunas Colaborador, Item, Qtd, Recebeu, Próxima troca; campo "Filtrar por pessoa, cargo ou item"), "Abaixo do estoque mínimo".
- Clicar numa pessoa (em Trocas ou Quem está com o quê) abre essa pessoa em Entregar e devolver.
Palavras que o usuário pode usar: painel de EPI, dashboard de EPI, CA vencido, CA vencendo, troca vencida, quem está com EPI, itens em uso, estoque baixo, estoque mínimo, relatório de EPI.
Regras: os dias de aviso de CA e de troca vêm de EPI — Configurações.

## [Site] EPI — Entregar e devolver — buscar a pessoa
Onde: Materiais e EPIs › Entregar e devolver · tela `epi-entrega`
Para que serve: tela principal de EPI. Busque a pessoa: os itens do cargo dela já aparecem; tire a foto e o termo sai sozinho.
Botões e campos:
- Campo "Nome ou crachá do colaborador": a partir de 2 letras mostra a lista (nome, crachá, cargo; avisa "sem face"). Enter escolhe o primeiro.
- "Pelo rosto" (Buscar a pessoa pelo rosto (câmera)): tira foto e acha a pessoa pelo reconhecimento facial. Se houver dúvida ou mais de um vínculo, mostra "Escolha o vínculo:" ou "Rostos mais parecidos — confira e toque na pessoa:" com o % parecido e a Folha/crachá.
- Cabeçalho da pessoa: nome, crachá, cargo, empresa e etiqueta "face cadastrada" ou "sem face cadastrada" (sem face o termo sai com a foto, mas sem a conferência do rosto).
- Abas: "Entregar", "Devolver", "Histórico".
- Histórico: colunas Quando, Movimento, Itens, Rosto (% de semelhança) e botão "Termo" (abre o PDF).
Palavras que o usuário pode usar: entregar EPI, ficha de EPI, buscar colaborador, achar pelo rosto, histórico de EPI, termo de entrega, reimprimir termo.
Regras: mensagens "Rosto não lido: de frente, com boa luz, e tente de novo." e "Ninguém parecido entre os rostos cadastrados. Busque pelo nome ou crachá."

## [Site] EPI — Entregar e devolver — aba Entregar
Onde: Materiais e EPIs › Entregar e devolver › aba Entregar · tela `epi-entrega`
Botões e campos:
- "De qual estoque sai?" (no alto): um botão por almoxarifado. Escolha de qual estoque o material sai; cada botão mostra quantos dos itens marcados ele atende ("atende 2 de 3 item(ns)"). Com um só almoxarifado, ele já vem escolhido.
- Lista de itens do perfil do cargo, cada um com caixa de marcar, foto, CA (verde, "vence em N d" laranja ou "vencido" vermelho), situação ("nunca recebeu", "troca vencida em...", "próxima troca..."), saldo e quantidade. O saldo mostra "neste estoque: N" (verde se dá, vermelho se falta) do estoque escolhido; antes de escolher mostra o total (passe o mouse para ver o saldo de cada estoque). Vem marcado o item que nunca foi recebido ou cuja troca venceu ou vence em 7 dias.
- "Adicionar outro item (nome, código ou CA)": inclui item fora do perfil.
- "Motivo": começa em "— escolha o motivo —" e é obrigatório; o estoque também é obrigatório (sem ele o botão avisa "Escolha de qual estoque sai").
- "Só montar a requisição": grava a requisição para entregar depois (aparece aqui e em Movimentos).
- "Entregar selecionados": registra a entrega com confirmação, assinatura e termo.
- Bloco "Requisições aguardando entrega": "Entregar agora" e ícone X (Cancelar), que pede "Cancelar esta requisição pendente?".
Como fazer:
### Entregar um EPI
1. Busque a pessoa e fique na aba Entregar.
2. Confira os itens marcados e as quantidades; adicione outro item se precisar.
3. Escolha de qual estoque sai (botões no alto: confira o saldo verde/vermelho de cada item) e o Motivo, e clique em "Entregar selecionados".
4. Confirme (leitura facial ou senha), colete a assinatura e clique em "Abrir o termo".
### Montar requisição para entregar depois
1. Marque os itens, escolha o estoque e o Motivo e clique em "Só montar a requisição".
2. Quando a pessoa vier, clique em "Entregar agora" na requisição: abre "De qual estoque sai?" com o saldo de cada item em cada estoque; escolha e confirme.
Palavras que o usuário pode usar: entregar EPI, dar luva, bota, capacete, uniforme, requisição, pedido de EPI, retirada, item fora do perfil, de qual estoque, almoxarifado da entrega, saldo do estoque.
Regras: se o cargo não tem perfil aparece aviso para montar em Perfis por cargo. Se a conclusão falhar, a entrega fica como requisição pendente em Movimentos e termos.

## [Site] EPI — Entregar e devolver — aba Devolver
Onde: Materiais e EPIs › Entregar e devolver › aba Devolver · tela `epi-entrega`
Botões e campos:
- Lista do que a pessoa tem "em mãos", com data de recebimento, quantidade devolvida e motivo (obrigatório para cada item marcado).
- "Almoxarifado" (obrigatório) e botão "Devolver selecionados".
Como fazer:
### Devolver um EPI
1. Busque a pessoa e abra a aba Devolver.
2. Marque os itens, ajuste a quantidade e escolha o motivo de cada um.
3. Escolha o Almoxarifado e clique em "Devolver selecionados".
4. Confirme (fotos ou senha), assine e abra o termo.
Palavras que o usuário pode usar: devolução de EPI, devolver uniforme, baixa de EPI, perda, desligamento, troca de EPI.
Regras: se a pessoa não tem nada: "Esta pessoa não está com nenhum item." Se a confirmação falhar na devolução, nada é registrado ("corrija e faça de novo").

## [Site] EPI — Confirmação, fotos e assinatura
Onde: diálogo que abre ao entregar, devolver, descartar, transportar ou concluir um movimento.
Botões e campos:
- Escolha: "Leitura facial" (foto do colaborador conferida com o cadastro e foto do item) ou "Senha do almoxarifado" (você confirma com a sua senha do site). Botão "Continuar".
- Senha: campo "Sua senha do site" e "Confirmar entrega".
- Câmera: passos "1 · Foto da pessoa" e "2 · Foto do item (opcional)"; botões "Tirar foto da pessoa", "Tirar foto do item", "Pular foto do item", ícone (Trocar câmera (frente/trás)), "Cancelar". Se o rosto não for lido, segue assim mesmo.
- Assinatura: quadro para assinar com dedo, caneta ou mouse; botões "Limpar", "Confirmar assinatura", "Cancelar".
- Ao final: mensagem "... registrada" e botão "Abrir o termo" (PDF).
Palavras que o usuário pode usar: assinatura do termo, assinar EPI, foto do EPI, reconhecimento facial EPI, confirmar com senha, termo de responsabilidade.
Regras: sem assinatura o termo não é concluído. A localização (GPS) é pega se o navegador permitir.

## [Site] EPI — Materiais e CAs
Onde: Materiais e EPIs › Materiais e CAs · tela `epi-materiais`
Para que serve: cadastro de materiais e EPIs. Material e CA no mesmo cadastro; com CA, validade e fabricante vêm da base oficial do Ministério do Trabalho.
Botões e campos:
- "Novo material"; campo "Filtrar por nome, código ou CA".
- Colunas: Código, Material (tipo e fabricante), CA (verde, vencendo ou vencido, ou "sem CA"), Troca, Estoque (vermelho se abaixo do mínimo), Em uso. Clique na linha para editar. Inativos aparecem apagados.
- No cadastro: "Código *", "Descrição *", "Tipo" (EPI, UNIFORME, FERRAMENTA, MATERIAL), "CA (se tiver)", "Troca a cada (dias)", "Estoque mínimo", "Valor unitário (R$)", "Controla estoque", "Ativo"; botões "Lista" e "Salvar".
- Ao digitar o CA, mostra o cartão da base oficial (equipamento, situação, validade, fabricante) e preenche a Descrição se vazia.
Como fazer:
### Cadastrar um material com CA
1. Clique em "Novo material" (o código é sugerido).
2. Digite o CA; confira o cartão da base oficial.
3. Ajuste troca, estoque mínimo e valor e clique em "Salvar".
Palavras que o usuário pode usar: cadastrar EPI, novo EPI, certificado de aprovação, CA vencido, validade do CA, desativar material, luva, bota, capacete.
Regras: CA fora da base oficial pede "Salvar mesmo assim, com o CA informado?" (botão "Salvar assim"). Para desativar, desmarque "Ativo".

## [Site] EPI — Materiais e CAs — foto do item
Onde: Materiais e EPIs › Materiais e CAs › abrir material › "Foto do item"
Botões e campos:
- Área para arrastar a foto do ConsultaCA; campo de link e "Usar link".
- "Abrir no ConsultaCA" (aparece com CA).
- "Enviar arquivo" (imagem do computador) e "Tirar foto" (câmera).
Como fazer:
### Colocar foto no material
1. Salve o material primeiro ("Salve o material para anexar a foto.").
2. Arraste a foto do ConsultaCA, cole o endereço da imagem e clique em "Usar link", ou use "Enviar arquivo" ou "Tirar foto".
Palavras que o usuário pode usar: foto do EPI, imagem do material, ConsultaCA.
Regras: arraste a foto do equipamento, não o link da página.

## [Site] EPI — Perfis por cargo
Onde: Materiais e EPIs › Perfis por cargo · tela `epi-perfis`
Para que serve: cada perfil diz quais itens o cargo usa, quantos e de quanto em quanto tempo trocar. Na entrega, os itens do cargo já aparecem marcados.
Botões e campos:
- "Exportar itens por cargo": baixa planilha (CSV que abre no Excel) com cargo, perfil, item, CA, quantidade, troca e estoque.
- "Novo perfil"; tabela de perfis (Perfil, Itens, Cargos) — clique para editar.
- Bloco "Cargos": Cargo, Pessoas, Perfil (etiqueta "sem perfil").
- No perfil: "Código", "Nome do perfil", "Adicionar item (nome, código ou CA)", por item "Qtd", "Troca (dias)" e lixeira (Tirar); "Cargos que usam este perfil" com "Filtrar cargos"; botões "Lista" e "Salvar".
Como fazer:
### Montar o perfil de um cargo
1. Clique em "Novo perfil" e dê o nome.
2. Adicione os itens, com quantidade e troca em dias.
3. Marque os cargos e clique em "Salvar".
Palavras que o usuário pode usar: kit de EPI por função, EPI do cargo, perfil de materiais, periodicidade de troca, itens obrigatórios.

## [Site] EPI — Estoque
Onde: Materiais e EPIs › Estoque · tela `epi-estoque`
Para que serve: entrada de materiais, inventário de cada almoxarifado, descarte, transporte entre almoxarifados e o histórico.
Botões e campos:
- "Entrada", "Inventário", "Descarte", "Transporte", "Almoxarifados" e ícone de download (Baixar relatório).
- Filtro "Almoxarifado" (Todos ou um).
- Tabela: Material, Quantidade (vermelho se negativa ou abaixo do mínimo), Mínimo, Por almoxarifado.
- "Últimas movimentações": Quando, Material, Tipo, Qtd, Almox., Por.
- Download: diálogo "Exportar estoque" com "Completo", "Este estoque" ou "Selecionar estoques"; botão "Exportar". Traz valor unitário e totais.
- "Almoxarifados": lista os existentes e campos "Código" e "Nome" para novo ou alterar; "Salvar".
Como fazer:
### Dar entrada no estoque
1. Clique em "Entrada" e escolha o Almoxarifado.
2. Digite a quantidade (e "R$ un.") de cada item.
3. Preencha "Observação (nota fiscal, fornecedor…)" e clique em "Dar entrada".
Palavras que o usuário pode usar: entrada de estoque, compra de EPI, nota fiscal, almoxarifado, saldo, estoque negativo, cadastrar almoxarifado.
Regras: só aparecem materiais com "Controla estoque".

## [Site] EPI — Estoque — inventário, descarte e transporte
Onde: Materiais e EPIs › Estoque › botões Inventário, Descarte, Transporte
Botões e campos:
- Inventário: "Almoxarifado", "Observação", "Filtrar item", "Preencher vazios com o do sistema", colunas No sistema, Contado, Diferença; "Concluir inventário"; histórico com botão "Termo"; "Estoque" volta.
- Descarte: "Almoxarifado", "Responsável pelo descarte (nome ou crachá)", quantidade e motivo por item, "Observação"; botão "Tirar foto e registrar".
- Transporte: "Origem", "Destino", "Transportador (nome ou crachá)", quantidades; "Tirar foto e registrar".
Como fazer:
### Fazer inventário
1. Clique em "Inventário" e escolha o almoxarifado.
2. Digite o contado de cada item (em branco não entra).
3. Clique em "Concluir inventário" e "Concluir e gerar o termo".
### Descartar ou transportar
1. Clique em "Descarte" ou "Transporte", escolha a pessoa na lista e as quantidades.
2. Clique em "Tirar foto e registrar", confirme e assine.
Palavras que o usuário pode usar: contagem, balanço, ajuste de estoque, descarte de EPI, jogar fora, transferência entre almoxarifados.
Regras: o inventário deixa o estoque do almoxarifado igual ao contado. Transporte exige ao menos dois almoxarifados e fica "Em trânsito" até confirmar a chegada.

## [Site] EPI — Movimentos e termos
Onde: Materiais e EPIs › Movimentos e termos · tela `epi-movs`
Para que serve: lista entregas, devoluções, transportes e descartes; abre termo, conclui pendentes, confirma chegada e baixa termos em lote.
Botões e campos:
- Filtros: "Pessoa ou código" (nome, crachá ou ENT-000001), "De", "Até" (padrão últimos 30 dias), "Tipo", "Situação" (Pendente, Em trânsito, Concluído, Cancelado); "Filtrar" e ícone (Limpar filtros).
- Colunas: Código (tipo e situação), Quem, Itens, Quando, Rosto.
- Por linha: "Termo" (PDF), "Concluir" e ícone X em pendentes, "Chegou" em trânsito.
- Lote: marcar linhas com termo e "Baixar termos (ZIP)" ou "PDF único". Ícone de download: Excel ou PDF.
Como fazer:
### Baixar vários termos
1. Filtre o período; marque os movimentos.
2. Clique em "Baixar termos (ZIP)" ou "PDF único".
### Confirmar chegada de transporte
1. Filtre Situação "Em trânsito" e clique em "Chegou".
Palavras que o usuário pode usar: termo de EPI, segunda via, requisição pendente, cancelar requisição, transporte em trânsito, baixar termos.
Regras: cancelar pede "Cancelar este movimento pendente?". Mostra no máximo 500 movimentos. Data inicial não pode ser maior que a final.

## [Site] EPI — Configurações
Onde: Materiais e EPIs › Configurações · tela `epi-config`
Para que serve: textos dos termos, alertas e motivos.
Botões e campos:
- "Avisar CA vencendo com (dias)" (padrão 30), "Avisar troca com (dias)" (padrão 7).
- "Impedir entrega sem estoque" (desligado = estoque pode ficar negativo).
- Textos: "Termo de entrega", "Termo de devolução", "Termo de transporte", "Termo de descarte". Use {EMPRESA}; transporte também {ORIGEM} e {DESTINO}; descarte {ORIGEM}.
- "Gestores de materiais": mostra quem é gestor.
- "Motivos": lista com tipo (entrega, devolução, perda, descarte) e se volta ao estoque.
- "Salvar".
Como fazer:
### Marcar um gestor de materiais
1. Vá em Cadastros > Pessoas e abra a pessoa.
2. No bloco Trabalho marque "Gestor de materiais (EPI)" (grava na hora).
Palavras que o usuário pode usar: configurar EPI, texto do termo, alerta de CA, estoque negativo, gestor de EPI, almoxarife, Meus EPIs no app.
Regras: só o site e os gestores fazem requisições; o gestor usa o app em "Meus EPIs".

## [Site] Relatórios — filtros comuns
Onde: Relatórios › Espelho de ponto, Fechamento, Ocorrências, Banco de horas, Totalizador acumulado
Para que serve: os cinco relatórios usam a mesma barra de filtros e os mesmos botões de saída.
Botões e campos:
- "Empresa" (Todas), "Departamento" (Todos), "Cargo" (Todos): filtram os colaboradores. Trocar a empresa preenche o período de apuração dela.
- "Colaboradores": lista com busca "Buscar nome ou crachá…" e "Marcar/desmarcar todos os filtrados". Nada marcado = "Todos os filtrados (N)".
- "De" / "Até" (no Fechamento é "Mês de referência").
- "Período da empresa": usa o período de apuração da empresa selecionada.
- "Incluir desligados": mostra também colaboradores desligados.
- "Gerar": monta o relatório na tela.
- "Imprimir / PDF": abre uma janela de impressão (salve como PDF por ela). Só liga depois de Gerar.
- "Excel (CSV)": baixa planilha CSV (separador ponto e vírgula).
Regras: sem colaborador nos filtros aparece "Nenhum colaborador nos filtros escolhidos."; "A data inicial não pode ser maior que a final."; se o navegador bloquear, aparece "O navegador bloqueou a janela de impressão. Permita pop-ups para este site."
Palavras que o usuário pode usar: relatório, imprimir, PDF, Excel, planilha, CSV, filtro, período, desligados, demitidos.

## [Site] Espelho de ponto
Onde: Relatórios › Espelho de ponto · tela `rel-espelho`
Para que serve: folha de ponto de cada colaborador no período: batidas, eventos do dia, totais, resumo, banco de horas e justificativas, com campo para assinatura do empregador e do colaborador.
Botões e campos: os filtros comuns de Relatórios. Colunas: Data, Dia, Jornada, 1ª E, 1ª S, 2ª E, 2ª S, 3ª E, 3ª S e uma coluna por evento. Rodapé "Totais do período". Blocos "Totais", "Resumo do período", "Banco de horas" (Saldo anterior, Créditos, Débitos, Saldo atual) e "Justificativas".
Legenda: Falta, Feriado, Férias, Afastamento, Abonado, Fim de semana; "08:00*" = batida incluída; "F.M." = falta de marcação. Dias sem batida mostram FOLGA / DSR, FERIADO, FÉRIAS, AFASTAMENTO, DESLIGADO, FALTA ou ABONADO.
Cabeçalho: empresa, CNPJ, colaborador, "Crachá / Folha", Admissão, CPF, PIS, Departamento, Cargo, Horário.
Como fazer:
### Gerar o espelho de ponto em PDF
1. Relatórios › Espelho de ponto.
2. Escolha Empresa e, se quiser, os colaboradores; confira De/Até (ou clique "Período da empresa").
3. Clique "Gerar".
4. Clique "Imprimir / PDF" (sai em A4 paisagem) e salve como PDF.
Palavras que o usuário pode usar: folha de ponto, cartão de ponto, espelho, batidas, marcações, imprimir espelho, assinatura do espelho, F.M., falta de marcação, batida incluída.
Regras: mais de 60 colaboradores pede confirmação: "Gerar o espelho de N colaboradores pode demorar. Continuar?".

## [Site] Fechamento (relatório)
Onde: Relatórios › Fechamento · tela `rel-fechamento`
Para que serve: lista os eventos do período de apuração já fechado, por colaborador (o que vai para a folha).
Botões e campos: filtros comuns, com "Mês de referência" no lugar de De/Até. Opções "Somente eventos que geram resumo" (marcada) e "Somente eventos que vão para a folha". Cada colaborador aparece com crachá, cargo, departamento, situação e a tabela código / evento / valor.
Como fazer:
### Ver o fechamento do mês
1. Relatórios › Fechamento.
2. Escolha a Empresa e o "Mês de referência".
3. Clique "Gerar"; use "Excel (CSV)" para levar à folha.
Palavras que o usuário pode usar: fechamento, apuração, eventos da folha, resumo do mês, mandar para a folha, holerite, contracheque.
Regras: sem dados aparece "Nenhum fechamento encontrado para o período. Verifique se o período já foi fechado." O CSV traz as colunas Empresa, Departamento, Crachá, Folha, Nome, Cargo, Situação, Código, Evento, Valor.

## [Site] Ocorrências
Onde: Relatórios › Ocorrências · tela `rel-ocorrencias`
Para que serve: lista faltas, falta de marcação (F.M.), atrasos, horas extras, batida em dia sem jornada e divergência de horário no período.
Botões e campos: filtros comuns e caixas de tipo: "Faltas", "Falta de marcação (F.M.)", "Atrasos", "Horas extras", "Batida em dia sem jornada", "Divergência de horário" (marcadas) e "Folga", "Descanso", "Feriado", "Férias", "Afastado", "Desligado" (desmarcadas). "Atraso a partir de __ min" e "Hora extra a partir de __ min" (padrão 0). Resultado: contagem por tipo e tabela Data, Dia, Crachá, Nome, Departamento, Ocorrência, Horas.
Como fazer:
### Listar só os atrasos acima de 10 minutos
1. Relatórios › Ocorrências.
2. Deixe marcado só "Atrasos" e preencha "Atraso a partir de" 10.
3. Clique "Gerar"; depois "Imprimir / PDF" ou "Excel (CSV)".
Palavras que o usuário pode usar: ocorrências, faltas, atrasos, hora extra, quem faltou, quem chegou atrasado, esqueceu de bater, F.M., divergência.

## [Site] Banco de horas (relatório)
Onde: Relatórios › Banco de horas · tela `rel-bh`
Para que serve: mostra por colaborador o saldo anterior, créditos, débitos e saldo atual no período.
Botões e campos: filtros comuns. Colunas: Empresa, Crachá, Nome, Departamento, Saldo anterior, Créditos, Débitos, Saldo atual (negativo em vermelho, positivo em verde).
Como fazer:
### Ver o saldo do banco de horas
1. Relatórios › Banco de horas.
2. Escolha filtros e período; clique "Gerar".
3. Exporte com "Excel (CSV)" ou imprima.
Palavras que o usuário pode usar: banco de horas, saldo, BH, horas positivas, horas negativas, crédito, débito, compensação.
Regras: sem ninguém com banco aparece "Nenhum colaborador com banco de horas."

## [Site] Totalizador acumulado
Onde: Relatórios › Totalizador acumulado · tela `rel-totalizador`
Para que serve: soma os eventos escolhidos por colaborador em qualquer período (vários meses), com subtotais por departamento e empresa.
Botões e campos: filtros comuns. "Eventos:" atalhos "Horas extras", "Faltas e atrasos", "Banco de horas" (marcam os eventos pelo nome) e "Limpar". Lista de caixas com todos os eventos (código – descrição). "Mostrar colaboradores zerados" e "Subtotais por departamento" (marcada). Linhas "Subtotal <departamento>", "Total <empresa>" e "TOTAL GERAL" (se houver mais de uma empresa).
Como fazer:
### Somar horas extras do ano
1. Relatórios › Totalizador acumulado.
2. Ajuste De/Até para os meses desejados.
3. Clique "Horas extras" (ou marque os eventos à mão).
4. Clique "Gerar" e exporte se quiser.
Palavras que o usuário pode usar: totalizador, acumulado, somar eventos, total de horas extras no ano, soma por departamento.
Regras: sem evento marcado aparece "Marque pelo menos um evento para totalizar."

## [Site] Locais de registro
Onde: Relatórios › Locais de registro · tela `mapa-locais`
Para que serve: mostra no mapa todos os pontos do período por colaborador (GPS das batidas pelo app) e das assinaturas de documentos, com a cerca virtual.
Botões e campos:
- "Colaborador" (Nome, crachá ou folha), "Empresa", "Departamento", "De", "Até".
- "Só fora da cerca": mostra só pontos fora da cerca virtual.
- "Pesquisar".
- "Exportar inconsistências": baixa planilha CSV com os pontos fora da cerca do filtro.
- Lista de colaboradores (Crachá, Folha, contagem de pontos com local, "N fora"). Clique para ver no mapa.
- Legenda: ponto com local, sem local, assinatura, fora da cerca (vermelho), "cerca de N m". Sem cerca: "sem cerca virtual (defina no cadastro do colaborador)".
- Tabela "Dia / Pontos (clique para ver no mapa)": cada horário abre o ponto no mapa; no balão há "Abrir no Google Maps". Pontos cinza: "Sem local (relógio / web / GPS desligado)".
Como fazer:
### Ver onde o colaborador bateu o ponto
1. Relatórios › Locais de registro.
2. Preencha De/Até (e Colaborador se quiser) e clique "Pesquisar".
3. Clique no nome na lista; clique num horário para centralizar no mapa.
### Exportar batidas fora da cerca
1. Ajuste os filtros e clique "Exportar inconsistências".
Palavras que o usuário pode usar: mapa, GPS, localização, onde bateu, cerca virtual, geolocalização, fora do local, inconsistências.
Regras: a cerca virtual é definida no cadastro do colaborador. Sem nada fora: "Nenhum ponto fora da cerca no período."

## [Site] Painel gerencial
Onde: Dashboards › Painel gerencial · tela `dash-geral` (é a tela que abre ao entrar no site)
Para que serve: mostra hora extra, adicional noturno, crédito de banco de horas, positivos e negativos por empresa, departamento, cargo ou colaborador.
Botões e campos:
- "De" / "Até"; atalhos "Período da empresa", "Mês atual", "Mês anterior", "90 dias"; "Atualizar" (aplica as datas digitadas).
- "Empresa", "Departamento", "Cargo", "Colaborador", "Agrupar por" (Empresa, Departamento, Cargo, Colaborador); ícone de funil (Limpar filtros).
- Cartões: Horas normais, Hora extra (com valor estimado em R$), Adicional noturno, Crédito banco de horas, Positivos, Negativos, Saldo positivos − negativos.
- Gráficos: "Positivos × negativos por ..." (clique para detalhar: empresa → departamento → colaborador), "Positivos e negativos por evento", "Evolução diária".
- Tabela "Índices por ..." com botão "CSV".
- Filtros ativos aparecem em cima com "×" (Remover filtro).
Como fazer:
### Ver horas extras do mês por departamento
1. Dashboards › Painel gerencial.
2. Clique "Mês atual" e escolha "Agrupar por" Departamento.
3. Clique numa barra para descer ao nível de colaborador; use "CSV" para baixar.
Palavras que o usuário pode usar: dashboard, painel, gráfico, indicadores, hora extra, adicional noturno, custo de hora extra, positivos, negativos, tela inicial.
Regras: os números vêm dos totais gravados pelo cálculo/fechamento; sem eles aparece "Nenhum evento calculado nesse período... rode o fechamento do período ou escolha outras datas." Valor em R$ é estimado (salário ÷ base de horas × horas × fator do evento).

## [Site] Absenteísmo
Onde: Dashboards › Absenteísmo · tela `dash-abs`
Para que serve: mede faltas, atrasos, saídas e afastamentos sobre as horas previstas.
Botões e campos: mesmos filtros do Painel gerencial. "Contar afastamentos e atestados como ausência" (marcado). Cartões: Taxa de absenteísmo (Bom até 2%, Atenção até 4%, Alto acima), Horas perdidas, Dias de falta, Colaboradores com ausência, Afastamentos/atestados. Gráficos: Composição das ausências, Taxa por dia da semana, Taxa diária, Taxa por ... (clique para detalhar). Tabela "Colaboradores com mais ausência" com botão "CSV".
Como fazer:
### Ver quem mais faltou
1. Dashboards › Absenteísmo.
2. Escolha o período (atalhos ou De/Até + "Atualizar").
3. Veja a tabela "Colaboradores com mais ausência" e baixe pelo "CSV".
Palavras que o usuário pode usar: absenteísmo, ausência, faltas, atestados, afastamentos, taxa de faltas, quem mais falta.
Regras: taxa = horas perdidas ÷ horas previstas; férias não entram.

## [Site] Risco NR-1 (psicossocial)
Onde: Dashboards › Risco NR-1 (psicossocial) · tela `nr1`
Para que serve: índice de 0 a 100% pela feição no momento do ponto (100% = padrão calmo e estável). Feição feliz e neutra estável elevam; triste/tensa derruba. É indicador de apoio, não diagnóstico, e não pode ser usado para punir ou avaliar desempenho.
Botões e campos:
- Aviso da chave: "NR-1 ligado em: ..." ou "NR-1 desligado em todas as empresas desta base." Para master: "Ligar / desligar em Configurações".
- "Vendo agora:" e botões "Últimas 24 horas" (padrão) e "Dias do calendário".
- Cartões: Índice NR-1, Em observação (alto/muito alto), Piorando, Estabilidade da equipe, Feições felizes, Leituras na janela, Cobertura.
- Faixas: Favorável, Atenção, Observar, Alto, Muito alto.
- Tabelas "Quem precisa de olhar primeiro", "Leituras mais baixas...", "Dias do período", cartão "Dia de atenção".
- No fim: "Analisar por data ou período": "Últimas 24 horas", "Hoje", "Esta semana", "Este mês", "Este ano", "Últimos 7 dias", "Últimos 30 dias", "Aplicar período"; De, Até, Empresa, Departamento, Cargo, Colaborador; ícone de funil (Limpar filtros).
Como fazer:
### Ver o histórico de um colaborador
1. Dashboards › Risco NR-1.
2. Clique no nome em "Quem precisa de olhar primeiro".
3. Veja tendência, pior dia e "Cada leitura do período" (Tristeza, Tensão, Fadiga, Estresse); "Fechar".
Palavras que o usuário pode usar: NR-1, risco psicossocial, saúde mental, humor, emoção, estresse, feição, clima da equipe.
Regras: dado sensível (LGPD art. 11); o índice só é mostrado ao usuário master e cada consulta é registrada. Só aparecem empresas com NR-1 ligado. Nenhuma foto nova é guardada.

## [Site] NR-1 (por base e empresa)
Onde: Configurações › NR-1 (por base e empresa) · tela `nr1-chaves`
Para que serve: liga ou desliga o NR-1 por empresa em todas as bases. Desligado (padrão) = ponto normal, sem ler nem guardar a feição.
Botões e campos: um quadro por base ("em uso", "NR-1 ligado em X de Y empresa(s)", "Ligar todas"/"Desligar todas"). Colunas: Empresa, NR-1 (Ligado / Desligado · ponto normal), Colaboradores, Com rosto, Batidas hoje (aviso "sem NR-1"), Leituras NR-1, Última leitura, Base legal / alteração, botão "Ligar" ou "Desligar".
Como fazer:
### Ligar o NR-1 numa empresa
1. Configurações › NR-1 (por base e empresa); clique "Ligar".
2. Preencha "Base legal e avaliação de impacto aprovada pela DPO *", "Nome completo do responsável *" e "CPF do responsável *".
3. Marque "Li e aceito o termo..." e clique "Assinar e ligar".
### Desligar
1. Clique "Desligar", preencha nome e CPF e clique "Assinar e desligar".
Palavras que o usuário pode usar: ligar NR-1, desligar NR-1, chave NR-1, LGPD, base legal, DPO, termo de ciência.
Regras: só usuário master. Validações: base legal com mínimo 10 caracteres, nome completo, "CPF inválido.", "É preciso aceitar o termo para ligar." Fica registrado quem, quando e por quê.

## [Site] Assinaturas (painel de documentos)
Onde: Dashboards › Assinaturas · tela `documentos` (aba "Painel")
Para que serve: resumo das assinaturas de documentos feitas no app (com foto conferida pelo rosto cadastrado).
Botões e campos: botão "Publicar documento"; abas "Painel", "Documentos", "Buscar e baixar". Cartões: Documentos publicados, Assinaturas feitas (nos últimos 7 dias), Pendentes (colaboradores, já abriram), Semelhança facial média. Quadros: "Assinado × pendente", "Assinaturas nos últimos 14 dias", "Por período (fechamentos)", "Documentos recentes" (clique abre o detalhe), "Quem mais tem pendência", "Últimas assinaturas" (foto, rosto %, ícone "Ver assinado").
Como fazer:
### Ver quem ainda não assinou
1. Dashboards › Assinaturas.
2. Veja "Quem mais tem pendência" ou clique num item de "Documentos recentes".
Palavras que o usuário pode usar: assinatura, assinatura eletrônica, pendentes, quem assinou, quem não assinou, termo, foto da assinatura.

## [Site] Documentos — lista e detalhe
Onde: Publicações › Documentos · tela `documentos` (aba "Documentos")
Para que serve: lista os documentos publicados para assinatura e o andamento de cada um.
Botões e campos: colunas Documento, Origem (Fechamento ou Manual), Período, Publicado, Assinaturas (assinados/total). Clique na linha abre o detalhe.
Detalhe: seta (voltar), "Ver original", "Arquivar"; "N de M assinaram". Colunas: Foto, Colaborador, Situação (Assinado / Abriu, não assinou / Pendente), Abriu, Assinou, Rosto (%), Local ("mapa"), ícones "Ver assinado" e "Baixar".
Como fazer:
### Arquivar um documento
1. Publicações › Documentos; clique no documento.
2. Clique "Arquivar" e confirme.
Palavras que o usuário pode usar: documentos, publicações, aviso, comunicado, termo, arquivar, apagar documento, baixar assinado.
Regras: "Arquivar" pede confirmação: "Arquivar este documento? Ele some das listas e do app (as assinaturas continuam guardadas)." Não apaga nada.

## [Site] Documentos — publicar documento
Onde: Publicações › Documentos › botão "Publicar documento"
Para que serve: envia um documento para os colaboradores assinarem no app, com foto na hora.
Passos na tela: "Conteúdo", "Onde assinar", "Colaboradores"; botões "Voltar", "Continuar", "Publicar para assinar".
- Conteúdo: "Título *", "Descrição (aparece para o colaborador)"; "Enviar arquivo" (PDF, Word .docx, JPG, PNG ou HTML, até 15 MB, clique ou arraste) ou "Escrever o documento" (Negrito, Itálico, Sublinhado, Título, Parágrafo, Lista, Centralizar, "Marcar lugar da assinatura", "HTML").
- Onde assinar: PDF: setas de página, "Sempre na última página", arraste na página para desenhar o quadro. Texto/HTML: "No fim do documento" ou "Onde está o marcador {{ASSINATURA}}".
- Colaboradores: "Buscar" (Nome ou crachá), Empresa, Departamento, Cargo, "Marcar os filtrados", "Desmarcar os filtrados"; à direita "Colaboradores selecionados". "sem rosto" = não consegue assinar até o RH cadastrar o rosto.
Como fazer:
### Publicar um PDF para assinatura
1. Publicações › Documentos › "Publicar documento".
2. Preencha o Título, clique "Enviar arquivo" e escolha o PDF; "Continuar".
3. Arraste para marcar onde fica a assinatura; "Continuar".
4. Marque os colaboradores e clique "Publicar para assinar".
Palavras que o usuário pode usar: publicar, enviar documento, mandar para assinar, comunicado, aviso de férias, holerite, termo, upload.
Regras: "Informe o título do documento.", "Envie o arquivo do documento.", "Escreva o conteúdo do documento.", "Escolha pelo menos um colaborador."

## [Site] Buscar e baixar
Onde: Publicações › Buscar e baixar · tela `documentos` (aba "Buscar e baixar")
Para que serve: procura assinaturas de documentos e baixa em lote (ZIP).
Botões e campos: "Colaborador" (Nome ou crachá), Empresa, Departamento, Cargo, "Documento" (Título), "Situação" (Todas / Assinados / Pendentes, padrão Assinados), "Origem" (Todas / Fechamento / Manual), "Período de", "até", "Buscar", "Limpar". "Incluir pendentes (original sem assinatura)", "Marcar todos", "Baixar selecionados", "Baixar tudo do filtro". Colunas: caixa, Colaborador, Empresa / departamento, Documento, Período, Situação, Assinado em, Rosto, ícones "Ver" e "Baixar".
Como fazer:
### Baixar todos os espelhos assinados de um mês
1. Publicações › Buscar e baixar.
2. Em Documento digite "espelho", escolha Período de/até e clique "Buscar".
3. Clique "Baixar tudo do filtro" (ou marque e use "Baixar selecionados").
Palavras que o usuário pode usar: baixar assinados, ZIP, download em lote, buscar documento, espelho assinado, comprovante de assinatura.
Regras: mostra no máximo 3.000 resultados ("filtre mais para ver o resto"). Pendentes só entram no ZIP com "Incluir pendentes".

## [Site] AFD
Onde: Fiscais (Portaria 671) › AFD · tela `fis-afd`
Para que serve: gera o AFD (Arquivo Fonte de Dados, leiaute 004 da Portaria 671) do REP-P (app e navegador): um arquivo por estabelecimento (CNPJ/CPF), NSR 1 até o último, com assinatura digital .p7s.
Botões e campos:
- "Empresa *"; "Registros do estabelecimento" (marcações, registros, NSR, período).
- "Gerar e baixar": baixa o .txt e a assinatura .p7s; mostra prévia das primeiras linhas e avisos.
- Configuração: "Nº de registro do REP-P no INPI (desta base)", "CPF do responsável (registros 2 e 5)", "Local de prestação de serviços (registro 2)", "Salvar configuração".
- "Relógios físicos — NSR por aparelho": Série, Tipo (REP Portaria 1510 ou REP-C), Marcações, Último NSR, Período, botão "AFD do aparelho".
- Situação do certificado ICP-Brasil (válido até / VENCIDO / sem certificado).
Como fazer:
### Gerar o AFD para o fiscal
1. Fiscais (Portaria 671) › AFD.
2. Escolha a Empresa e confira a configuração (INPI, CPF, local); "Salvar configuração" se mudou.
3. Clique "Gerar e baixar"; o .txt e o .p7s são baixados.
4. Confira no Validador de Arquivos do MTE.
Palavras que o usuário pode usar: AFD, arquivo do fiscal, fiscalização, Portaria 671, MTE, NSR, REP-P, arquivo fonte de dados, assinatura digital, p7s.
Regras: empresa sem CNPJ/CPF não tem AFD. Sem certificado o arquivo sai sem a assinatura exigida. O AFD oficial de REP-C/REP 1510 é o do próprio relógio.

## [Site] AEJ
Onde: Fiscais (Portaria 671) › AEJ · tela `fis-aej`
Para que serve: gera o AEJ (Arquivo Eletrônico de Jornada): jornadas, marcações, ausências e banco de horas no leiaute da Portaria 671, com assinatura .p7s.
Botões e campos: "Empresa *", "Colaboradores (opcional)" (vazio = "Todos da empresa"; busca por nome ou crachá), "De", "Até", "Período da empresa", "Gerar e baixar". Mostra quantas linhas saíram, avisos e prévia.
Como fazer:
### Gerar o AEJ
1. Fiscais (Portaria 671) › AEJ.
2. Escolha a Empresa e o período (ou "Período da empresa").
3. Clique "Gerar e baixar" (baixa o arquivo e o .p7s).
Palavras que o usuário pode usar: AEJ, arquivo eletrônico de jornada, fiscal, Portaria 671, jornada, MTE.

## [Site] Usuários
Onde: Configurações › Usuários · tela `usuarios`
Para que serve: criar usuários do site, definir a base (cliente), se é master e quais empresas cada um acessa.
Botões e campos: "↻ Atualizar"; "Login", "Base (cliente)", "Senha (em branco = gerar)", "Master (todas as bases)", "Criar usuário". "Empresas liberadas (nenhuma marcada = todas as empresas da base)". Tabela: Login, Base, Acesso (Todas as empresas / Master — todas as bases / nomes), Último login, Status (ativo/inativo), Ações: ícone de prédios ("Base, master e empresas liberadas"), ícone de chave ("Definir nova senha (digitar ou gerar)"), ícone de lixeira ("Desativar") ou "Reativar".
Como fazer:
### Criar um usuário
1. Configurações › Usuários.
2. Digite o Login, escolha a Base, deixe a senha em branco para gerar.
3. Marque as empresas liberadas (ou nenhuma = todas) e clique "Criar usuário".
4. Copie a senha mostrada: não aparece de novo.
### Trocar a senha de um usuário
1. Clique no ícone de chave; digite "Nova senha" e "Repita a nova senha" (ou deixe em branco para gerar); "Salvar".
Palavras que o usuário pode usar: usuário, login, senha, acesso, permissão, esqueci a senha, resetar senha, master, bloquear usuário.
Regras: só o master cria usuários e define empresas (os demais veem "Somente o usuário master cria usuários..."). Senha: 8+ caracteres com maiúscula, minúscula, número e símbolo; é provisória (troca no primeiro acesso) e encerra as sessões abertas. Confirmações: "Desativar este usuário? Ele não conseguirá mais entrar." e "Reativar este usuário? Ele volta a entrar com a senha que tinha." O usuário "admin" não pode ser desativado nem perder o master.

## [Site] Dispositivos (QR)
Onde: Configurações › Dispositivos (QR) · tela `usuarios` (quadro de baixo)
Para que serve: cadastra aparelhos (tablet/celular) do ponto e gera o QR que o app lê na primeira execução.
Botões e campos: "↻ Atualizar"; "Nome" (ex.: Tablet Portaria), "Local", "Empresa" (master escolhe a base; os demais só a própria), "Gerar QR". Tabela: Nome, Empresa, Último uso, Status (ativo/revogado), ícone QR ("Ver QR"), ícone de lixeira ("Revogar") ou "Reativar".
Como fazer:
### Liberar um tablet para bater ponto
1. Configurações › Dispositivos (QR).
2. Preencha Nome e Local e clique "Gerar QR".
3. No app, na primeira execução, escaneie o QR.
Palavras que o usuário pode usar: dispositivo, aparelho, tablet, celular, QR code, liberar app, revogar aparelho.
Regras: "Revogar?" pede confirmação. Reativar: "Reativar este aparelho? O QR que ele já tem volta a valer."

## [Site] Bases de clientes
Onde: Configurações › Bases de clientes · tela `bases`
Para que serve: criar e gerenciar bases (um schema por cliente no PostgreSQL), importar do Saturno, entrar numa base, cancelar e reativar clientes.
Botões e campos:
- "Nova base": "Nome do cliente", "Identificador", "Schema no banco", "Conteúdo" (Configuração + dados de exemplo / Só a configuração / Importar TUDO do Saturno), "Criar base". Saturno: "Servidor do SQL Server", "Banco do Saturno a migrar", "Buscar bancos". Ao terminar: "Entrar na base", "Criar usuário para o cliente".
- "Importar do Saturno: empresas, horários e funcionários": Servidor, Banco do Saturno, "Base de destino", "Parâmetro padrão", "Horário padrão", "Simular", "Importar".
- "Bases existentes": totais e tabela Cliente, Identificador, Banco / schema, Funcionários, Com foto, Empresas, Usuários, Aparelhos, Última batida; botões "Usuário", "Entrar", ícone de lixeira ("Cancelar: a base sai do ar").
- "Lixeira" (clientes cancelados) com "Ativar"; "Ativações" com histórico.
- Topo do site (master): seletor da base em uso.
Regras: só usuário master. Criar base e Importar pedem confirmação. "Simular" não grava nada.

## [Site] Bases de clientes — cancelar e ativar
Onde: Configurações › Bases de clientes › Bases existentes / Lixeira
Como fazer:
### Cancelar um cliente
1. Clique no ícone de lixeira da base.
2. Preencha "Data do cancelamento *" e "Motivo *" (mínimo 10 caracteres).
3. Marque o termo e clique "Tirar do ar".
### Reativar um cliente cancelado
1. Na "Lixeira", clique "Ativar".
2. Escolha "Motivo *" (Reversão do cancelamento, Pagamento / liberação de dívida, Outro), descreva a "Documentação *" e, se quiser, "Anexo" (PDF, PNG ou JPG até 8 MB).
3. Clique "Ativar".
Palavras que o usuário pode usar: cancelar cliente, desativar base, tirar do ar, reativar cliente, lixeira, inadimplência, rescisão.
Regras: cancelar só tira a base do ar (usuários, aparelhos e sessões desligados na data); nenhum dado é apagado. Zip e descarte de rosto, NR-1 e GPS são feitos à mão no servidor. A ativação fica registrada e não pode ser alterada. Não aparece lixeira na base em uso.

## [Site] Log de alterações
Onde: Configurações › Log de alterações · tela `log-api`
Para que serve: mostra tudo o que foi alterado na base: quem, quando, de onde (IP) e, na edição de cadastro, só o que mudou (antes → depois).
Botões e campos: "Exportar (CSV)"; "De", "Até" (padrão últimos 7 dias), "Colaborador" (Nome ou crachá, com sugestões), "Módulo", "Usuário", "Ação" (CRIAR, ALTERAR, EXCLUIR, CANCELAR, ATIVAR, REATIVAR, APLICAR, DESFAZER, FECHAR, REABRIR, RECALCULAR, IMPORTAR, LANCAR, CONCLUIR, ASSINAR, PUBLICAR, NOVA_SENHA), "Texto" (campo, valor, rota…), "Filtrar". Colunas: Quando, Usuário, Módulo / ação, Colaborador (clique filtra por ele), O que mudou. Páginas de 100: "‹ Anterior", "Próxima ›".
Como fazer:
### Descobrir quem alterou o cadastro de um colaborador
1. Configurações › Log de alterações.
2. Digite o nome em "Colaborador" e escolha na lista; ajuste De/Até.
3. Clique "Filtrar" e veja a coluna "O que mudou".
Palavras que o usuário pode usar: log, auditoria, histórico, quem alterou, quem mexeu, rastreio, alterações.
Regras: o log não pode ser alterado nem apagado.

## [Site] Solicitações do app (pedidos do colaborador)
Onde: Rotinas › Solicitações do app · tela `solicitacoes` (o número vermelho no menu = pedidos esperando)
Para que serve: aprovar ou recusar o que o colaborador pediu no Espelho do APP: incluir marcação esquecida, abonar o dia ou atestado com foto. Aprovar lança pelo próprio Tratamento de ponto (com justificativa, recálculo e log); recusar avisa o colaborador no app com o motivo.
Botões e campos: filtro "Situação" (Pendentes, Aprovadas, Recusadas, Canceladas, Todas) e "Colaborador"; cada pedido mostra tipo, dia(s), hora(s), motivo e a foto do atestado (clique para ampliar).
- Incluir marcação: "Hora(s) a incluir" (pode corrigir) e "Justificativa da inclusão *".
- Abonar o dia / Atestado: "Evento a abonar *" (ex.: Faltas, Atrasos; já vem com o evento que o colaborador escolheu no app), "Evento de abono *", "Justificativa", "Dia inteiro" ou "Horas".
- Botões "Aprovar e lançar" e "Recusar" (pede o motivo, que o colaborador vê).
Como fazer:
### Aprovar um atestado
1. Abra Rotinas › Solicitações do app e confira a foto.
2. Escolha o evento a abonar, o evento de abono e a justificativa; deixe "Dia inteiro" marcado.
3. Clique em "Aprovar e lançar".
Regras: a foto do atestado fica guardada no pedido. Pedido já respondido não é aplicado de novo. Se o tratamento recusar (ex.: sem justificativa), o pedido continua pendente.
Palavras que o usuário pode usar: solicitação, pedido do app, pedido de abono, atestado pelo celular, foto do atestado, aprovar atestado, aprovar marcação, esqueceu de bater pelo app, justificativa do colaborador.

## [Site] Planilhas de cadastro (importar e exportar)
Onde: Configurações › Planilhas (importar/exportar) · tela `planilhas`
Um cartão por cadastro, em grupos (Cadastros, Materiais e EPIs, Configurações): Empresas, Pessoas (colaboradores), Departamentos, Centros de custo, Cargos, Localizações, Tolerâncias de atraso e de hora extra, Horários, Escalas, Parâmetros, Eventos, Justificativas de marcação e de abono, Calendários e feriados, Hora-aula, Cerca virtual (locais por pessoa), EPI Materiais, EPI Almoxarifados (estoques), EPI Perfis por cargo, EPI Motivos (só exportar) e Usuários (só exportar, só master, só os usuários da base aberta).
Botões de cada cartão:
- "Planilha modelo": baixa o Excel com as colunas do cadastro (aba Dados) e a aba Instruções (o que cada coluna aceita e um exemplo). Colunas com * são obrigatórias para incluir.
- "Exportar": baixa tudo o que já está cadastrado, nas mesmas colunas da planilha modelo.
- "Importar": escolha a planilha (.xlsx ou .csv). Primeiro o sistema CONFERE e mostra cada linha: "Criar", "Alterar" ou "Erro" (com o motivo); nada é gravado ainda. "Importar N linha(s)" grava; "Cancelar" desiste. No fim mostra quantos foram criados e alterados e as linhas com erro.
Como fazer:
### Incluir muitos cadastros de uma vez
1. Configurações › Planilhas, no cartão do cadastro clique em "Planilha modelo".
2. Preencha a aba Dados a partir da linha 2 (não mude os títulos). Veja a aba Instruções.
3. Volte ao cartão, clique em "Importar", escolha o arquivo, confira e clique em "Importar N linha(s)".
### Alterar em massa (ex.: trocar o cargo de muita gente)
1. Clique em "Exportar" no cadastro.
2. Mude no Excel só o que precisa (a coluna da chave — código, crachá — não pode mudar). Coluna vazia mantém o que já está cadastrado.
3. Importe a planilha: as linhas aparecem como "Alterar".
Regras: a chave diz se a linha cria ou altera — Código (empresas, horários, escalas, eventos, hora-aula, tabelas de apoio, materiais, almoxarifados, perfis), Crachá (pessoas), Descrição (justificativas), nome do calendário (calendários) e Crachá + nome do local (cerca virtual). Cada linha passa pelas mesmas regras da tela do cadastro e fica no Log do sistema com o login de quem importou; linha com erro não impede as outras. Pessoas: empresa, departamento, cargo, horário etc. vão pelo CÓDIGO; trocar o horário de quem já existe vale a partir de hoje; desligamento, férias e afastamentos são pela tela da pessoa ou Manutenção geral. Horários: uma linha por horário com as quatro marcações de cada dia (Dom a Sáb); café, flexível e virada ficam como estão. Escalas: Sequência com T + código do horário (dia trabalhado), F (folga) e D (descanso), ex.: "T101 F". Parâmetros: a planilha só cria parâmetros novos pelo modo simples; os que já existem se ajustam na tela. Tabelas de apoio (departamentos, cargos...): só inclui códigos novos. Calendários: uma linha por feriado, e a lista de feriados do calendário passa a ser a da planilha. Perfis por cargo: uma linha por material; os materiais e cargos do perfil passam a ser os da planilha. Até 5.000 linhas por vez.
Palavras que o usuário pode usar: planilha, Excel, importar, exportar, modelo, molde, carga de cadastro, cadastrar em massa, subir planilha, alterar em lote, CSV, migrar cadastro.
