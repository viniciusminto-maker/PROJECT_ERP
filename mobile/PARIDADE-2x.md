# Paridade com o app 2.x (Capacitor, `ponto-mobile/www/index.html`)

✔ = igual ao 2.x no app 3 · ◐ = igual no uso, com diferença explicada · ✘ = ainda não tem

## Abertura e conexão
| Item do 2.x | App 3 |
| --- | --- |
| Abertura nativa (fundo `#1A2540` + logo) | ✔ expo-splash-screen (fica até a tela de carregamento aparecer) |
| Tela de carregamento `.load-ov`: degradê radial, logo pulsando (1,6 s), "PROJECT_ERP **LITE**", barra verde-água em degradê, mensagens das etapas, some com fade (0,4 s) | ✔ `app/index.tsx` |
| Etapas: "Abrindo os dados do aparelho…", "Rostos no aparelho: N…", "Sincronizando com o servidor…" (máx. 6 s), "Pronto" | ✔ |
| Pareado → abre no **menu** (tela inicial); sem pareamento → conectar | ✔ (antes abria direto na câmera) |
| Conectar: logo redonda, "PROJECT_ERP", texto, escolha Celular pessoal / Quiosque (quiosque laranja) | ✔ fundo com o degradê radial do `.setup` |
| Botão "Ler QR code" (ícone QR) e msg "Conectando em …" / erro / "Aparelho desconectado…" (verde) | ✔ |
| "ou digite": endereço + token, botão **Conectar** `.btn.sec`, Enter no token conecta | ✔ |
| Só https; token começa com `dvc_`; mensagens de erro iguais | ✔ (core/qr) |
| Leitor de QR: topo translúcido, moldura com cantos azuis, fundo escurecido, **linha que varre** (2 s), "Esse QR não é de dispositivo…", vibra 60 ms ao ler, "Digitar manualmente" | ✔ |
| Troca sozinha entre o https da rede interna e o do Tailscale | ◐ o app 3 usa só o endereço do QR (o servidor manda o https certo) |
| Migração automática de http para https | ◐ não precisa (o 3 nunca aceitou http) |

## Menu (tela inicial)
| Item | App 3 |
| --- | --- |
| Fundo radial `#23324f → #141c2e → #0e1422` | ✔ |
| Topo: logo à esquerda, nome da base + nome do aparelho no centro, ⋮ "Este aparelho" | ✔ (nome da base e do aparelho atualizados do servidor a cada 10 min) |
| Rede ONLINE/OFFLINE (verde-água quando ok), relógio 44 px + data, GPS "DISP."/"SEM GPS" | ✔ |
| Quem está logado (nome; empresa no pessoal; "Modo quiosque") | ✔ |
| 4 botões: Marcação de Ponto · Espelho · Comprovantes · Documentos (selo vermelho com os documentos para assinar) | ✔ mesmos ícones SVG do 2.x |
| "Materiais e EPIs" (verde-água) e "Mais opções" (subtítulo à direita) | ✔ |
| Etiqueta MODO PESSOAL / MODO QUIOSQUE (laranja) — toque abre "Este aparelho" | ✔ |
| Arrastar o dedo para a esquerda abre o menu do EPI | ✔ |
| Voltar no menu: "Toque voltar de novo para sair" | ✔ |
| Voltar ao menu no quiosque libera a pessoa | ✔ |
| Tela baixa (≤ 680 px): botões mais baixos, relógio 36 px, sem rodapé | ✔ |
| Botões "Pedidos ao RH", "Almoxarifado", "Cadastro de rostos", "Sincronizar", "Este aparelho" soltos no menu (só existiam no 3) | removidos: voltaram para onde o 2.x põe (espelho, menu do EPI, Mais opções, ⋮) |

## Janelas "Este aparelho" e "Mais opções" (sheet)
| Item | App 3 |
| --- | --- |
| Sheet que sobe de baixo com pegador, título, subtítulo, opções `.op` | ✔ `ui/Folha.tsx` (mesma API do `abrirSheet`) |
| Este aparelho: Servidor · Sincronizar agora · Cadastro de faces (RH) · Trocar vínculo · 🔒 Modo quiosque LIGADO/desligado · 🔒 Sair · 🔒 Desconectar aparelho · Fechar | ✔ (antes era uma tela separada) |
| Confirmação + **senha de administrador** (login do site; código do autenticador; sem internet só quem já entrou no aparelho, PBKDF2 local) para quiosque, Sair e Desconectar | ✔ (antes o Sair não pedia senha) |
| Desconectar avisa os pontos ainda não enviados | ✔ |
| Mais opções: 🔒 Editar fotos (RH) · 🔒 Almoxarifado · Sincronizar agora · Este aparelho | ✔ |

## Marcação de ponto
| Item | App 3 |
| --- | --- |
| Topo: voltar, "Bater Ponto" + etiqueta PESSOAL/QUIOSQUE, subtítulo de situação, sincronizar (gira) e ⋮ | ✔ |
| Quiosque: linha laranja de 3 px embaixo do topo | ✔ |
| Barra de status: "Verificando rede…", "Online — N pessoa(s) prontas", "Online — sincronizando…", "Offline — N pessoa(s) no aparelho", "Offline — modo local", aparelho desativado | ✔ |
| Câmera ocupando a tela, raio 28, cantos brancos, borda e cantos verde-água quando reconhece, dica em pílula embaixo | ✔ |
| Caixa do rosto desenhada (azul procurando, verde com alguém logado) | ✔ |
| Textos da dica: "Aproxime o rosto…", "Aproxime o rosto da câmera", "Olhe de frente…", "Confirmando… fique parado", "N% — precisa de 75%…", "Não reconhecido — N%", "✓ Nome — N%", "✓ Ponto já registrado hoje às HH:MM", "Rosto de outra pessoa — use Sair no menu para trocar" | ✔ |
| 2 leituras seguidas, 75%, margem para o 2º | ✔ (core/reconhecimento, testado) |
| Rostos parecidos / abaixo de 75%: pede o CPF só depois de insistir (5 leituras, 3,5 s); pausas de 20/5/3/10 s | ✔ (antes pedia na hora) |
| Segunda bateria (média de 3–5 quadros com 416 px antes do CPF) | ✘ (o motor do 3 lê quadro a quadro; o CPF cobre o caso) |
| **Confirmação automática**: recado do RH → vínculo → **contagem de 4 s em tela cheia** (anel, relógio correndo, último ponto, aviso de documentos, Cancelar / Registrar agora) → registra | ✔ (antes era botão "Registrar Ponto") |
| Recado do RH: ✉, barra do tempo, "OK, li a mensagem", "Fecha sozinha em N s", marca como lida | ✔ |
| "Ponto registrado": ✓ com efeito "pop", hora HH:MM:SS, data, nome · vínculo; volta ao menu em 2,3 s | ✔ |
| Cancelar: bipe grave + vibração 250 ms, aviso "Cancelado", volta ao menu em 1,2 s, não repete por 15 s | ✔ |
| Bipe de ponto marcado (880 → 1320 Hz) + vibração [60, 40, 60] | ✔ expo-audio (os mesmos tons gravados em WAV) |
| Não repete se bateu há menos de 60 s | ✔ |
| GPS na batida (até 4 s, sem travar) | ✔ |
| Hora da batida | ◐ 2.x: relógio do celular com "data e hora automáticas" obrigatória (plugin nativo); 3: hora do servidor medida pelo app e recusa se o celular estiver mais de 2 min diferente |
| 5 s sem o rosto: quiosque libera; pessoal destrava e pede o rosto de novo | ✔ |
| Parado 2 min: volta ao menu | ✔ |
| App em segundo plano solta a câmera | ✔ |
| Aprende com a batida (amostra 75%+ guardada no aparelho e enviada em `/api/sync/faces/sample`) | ✔ (não existia no 3) |
| NR-1 medido em silêncio durante a contagem | ✔ |
| Cartão do usuário / "Marcações de hoje" / NR-1 na tela | ◐ o 2.x atual esconde (`#home-content{display:none}`); o 3 também não mostra |

## Portão do rosto (Espelho, Comprovantes, Documentos, Meus EPIs)
| Item | App 3 |
| --- | --- |
| Sempre lê o rosto antes (aproveita um reconhecimento dos últimos 5 s) | ✔ (antes os botões ficavam desligados sem reconhecimento) |
| Câmera 220×280, "Confirme sua face", mensagens, "Consultar pelo CPF"/"Entrar pelo CPF", Voltar; fundo claro como no CSS do 2.x | ✔ |
| Pessoal: só o titular consulta ("Rosto de outra pessoa…") | ✔ |
| Duplo vínculo: janela "Qual vínculo você quer consultar?" | ✔ |
| CPF sem internet pelo hash local | ◐ o servidor não manda mais o hash (revisão N6): CPF só com internet |
| Parado 2 min: volta ao menu (Meus EPIs vindo do menu do EPI volta ao menu do EPI) | ✔ |

## Espelho
| Item | App 3 |
| --- | --- |
| Cartão do vínculo com "Trocar" (duplo vínculo) | ✔ |
| Navegação de período (setas) + lista "Períodos" + "Período atual (aberto…)" / "Período apurado — i de n…" | ✔ |
| Meus pedidos ao RH (situação, dia, evento, motivo, resposta, Cancelar pedido) | ✔ |
| Banco de horas: anterior · créditos · débitos · atual + a conta | ✔ degradê 135° |
| Totais: faltas, dias abonados, colunas, outros totais | ✔ |
| Férias, afastamentos e atestados | ✔ |
| Dia a dia: marcações (incluída, F.M., ⁺¹/⁻¹), jornada, eventos, selo, ABONADO; toque abre o cálculo (colunas, eventos, abono, batidas, dia) | ✔ |
| "Pedir ao RH" no dia (Incluir marcação, Abonar o dia, Atestado) | ✔ abre o formulário já com o tipo e o dia |
| "Ver / baixar em PDF" | ✔ |
| Cópia offline | ✔ |

## Comprovantes, Documentos, Meus EPIs
| Item | App 3 |
| --- | --- |
| Comprovantes: faixa colorida, selo NSR/ENVIADO/PENDENTE/FALHA, itens da Portaria 671, PDF | ✔ |
| Documentos: para assinar / assinados, "Tudo assinado. 👍", ler PDF/HTML, assinar com o dedo + foto conferida | ✔ |
| Meus EPIs: comigo agora (troca / trocar já), gestor → almoxarifado, minhas entregas com Termo, cópia offline | ✔ |
| Foto do item / detalhe do item (sheet com CA, validade, fabricante…) | ✘ |

## Materiais e EPIs (menu do EPI) e almoxarifado
| Item | App 3 |
| --- | --- |
| Tela "Materiais e EPIs" (arrastar para voltar), Meus EPIs, 8 botões do almoxarifado, 🔒/🔓 com Sair | ✔ nova |
| Entrar: "Login do portal" ou "Sou gestor de materiais" (pelo rosto) e abrir direto na função | ✔ |
| Pendentes, entrega, devolução, descarte, inventário offline; painel, apuração, materiais | ✔ (já existia) |
| Visual das telas internas do almoxarifado igual ao 2.x | ◐ cores e peças do tema do 2.x; disposição própria |

## Geral
| Item | App 3 |
| --- | --- |
| Topo `.hdr` em degradê 120° + faixa 90° verde-água/azul | ✔ |
| Botão principal em degradê 135° `#1fc3a4 → #0f9f86`; `.btn.sec`, `.btn.lin`, `.btn.dan` com as cores do CSS | ✔ |
| Ícones: os mesmos desenhos SVG do 2.x | ✔ nas telas refeitas (`ui/Ico.tsx`); almoxarifado e RH ainda usam Feather |
| Avisos rápidos (toast) com ícone: "N ponto(s) enviado(s)", "Online", "Offline — os pontos ficam no aparelho", "Sincronizado: N pessoa(s)"… | ✔ |
| Sincroniza a cada 15 s; rostos a cada 60 min | ✔ |
| Aparelho desativado no painel: **não** desconecta, avisa e guarda os pontos | ✔ (antes desconectava) |
| Animações: entrada das janelas, pop do ✓, giro do sincronizar, linha do QR, pulso da abertura | ✔ (a linha de varredura e o brilho do botão da câmera estão desligados no próprio 2.x) |
| Fotos dos colaboradores (avatar) | ◐ o servidor não manda mais foto ao aparelho (N6): iniciais |
