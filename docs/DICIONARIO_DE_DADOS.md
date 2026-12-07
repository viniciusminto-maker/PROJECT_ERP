# Dicionário de dados — PROJECT_ERP

> Gerado automaticamente por `scripts/gerar-dicionario.js` a partir da **estrutura** do banco (schema `project_erp_new`) em 07/10/2026, 10:50:09. Não contém dados de pessoas.
> Para atualizar depois de mudar o banco: `node scripts/gerar-dicionario.js`.

## Como ler

- **Banco**: PostgreSQL. Cada cliente (base) tem o seu *schema* com as mesmas tabelas; o schema **master** guarda as bases, usuários, aparelhos e a base oficial de CA.
- Este dicionário traz **só as tabelas do PROJECT_ERP** (as `*_api` e `faces`). As tabelas `hs_tb_NNNNN` do sistema legado (cadastros, marcações, cálculo) não entram aqui; quando uma coluna aponta para uma delas, a descrição diz qual é.
- **Tabelas `*_api`** (e `faces`): criadas pelo PROJECT_ERP (site, app, documentos, EPI). As do EPI são criadas sozinhas no primeiro uso em cada base.
- **Exclusão lógica**: colunas `ck_excl…` / `ck_excluido` = registro apagado para o sistema, mas mantido no banco.
- **Chave**: PK = chave primária; FK = chave estrangeira declarada no banco. Muitas referências do legado **não** são FK declaradas — a descrição indica a tabela de destino pelo número no nome.

| Prefixo | Significado | | Prefixo | Significado |
|---|---|---|---|---|
| `pk_` | identificador (chave primária) | | `ck_` | sim/não (boolean) |
| `fk_` | referência a outra tabela | | `st_` | situação/tipo (código) |
| `ds_` | texto/descrição | | `dt_` | data ou data/hora |
| `cd_` | código ou valor | | `nm_` / `nr_` | número (NSR, PIS, minutos…) |
| `vl_` | valor | | `bn_` / `bs_` | conteúdo binário / base64 |

## Índice por módulo

### Relógios de ponto (REP) e integração

| Tabela | Descrição | Colunas |
|---|---|---|
| [`afd_config_api`](#afd_config_api) | Configuração da geração/leitura de AFD por empresa. | 6 |
| [`afd_repp_api`](#afd_repp_api) | Controle do REP-P (app como registrador de ponto por programa): NSR e dados do AFD. | 13 |

### App, acesso e sistema (tabelas *_api)

| Tabela | Descrição | Colunas |
|---|---|---|
| [`cerca_pessoas_api`](#cerca_pessoas_api) | Cerca virtual: locais permitidos por colaborador para bater ponto no app. | 8 |
| [`dispositivos_api`](#dispositivos_api) | Aparelhos (celulares/tablets) conectados: token, base e uso. *(schema master)* | 8 |
| [`faces`](#faces) | Faces cadastradas para o reconhecimento facial: foto (base64) e descritor de 128 números por colaborador. | 6 |
| [`faces_grants_api`](#faces_grants_api) | Liberações temporárias de cadastro de face. | 8 |
| [`loc_batidas_api`](#loc_batidas_api) | Localização (GPS) de cada batida feita pelo app. | 8 |
| [`sessoes_api`](#sessoes_api) | Sessões de login do site (token Bearer). *(schema master)* | 10 |
| [`tenants_api`](#tenants_api) | Bases (clientes): schema, nome e configuração de cada base. *(schema master)* | 6 |
| [`usuarios_api`](#usuarios_api) | Usuários do site (login, senha em hash SHA-256, perfil, ativo). *(schema master)* | 8 |
| [`usuarios_empresas_api`](#usuarios_empresas_api) | Empresas que cada usuário pode ver (escopo). *(schema master)* | 4 |

### Documentos e mensagens

| Tabela | Descrição | Colunas |
|---|---|---|
| [`doc_assinaturas_api`](#doc_assinaturas_api) | Assinaturas dos documentos (rosto, data/hora, IP, localização, hash). | 14 |
| [`doc_documentos_api`](#doc_documentos_api) | Documentos enviados para assinatura (PDF, destinatários, prazos). | 21 |
| [`msg_pessoas_api`](#msg_pessoas_api) | Mensagens para colaboradores (aparecem no app) e leitura. | 12 |

### EPI / materiais

| Tabela | Descrição | Colunas |
|---|---|---|
| [`epi_almox_api`](#epi_almox_api) | Almoxarifados. | 3 |
| [`epi_caepi_api`](#epi_caepi_api) | Base OFICIAL de CAs do Ministério do Trabalho (CAEPI) — schema master, atualizada sozinha a cada 20 h. *(schema master)* | 14 |
| [`epi_estoque_api`](#epi_estoque_api) | Saldo de cada material em cada almoxarifado. | 4 |
| [`epi_gestor_api`](#epi_gestor_api) | Gestores de materiais (marcação no cadastro de pessoas): usam o almoxarifado pelo app. | 3 |
| [`epi_inventario_api`](#epi_inventario_api) | Inventários de cada almoxarifado (código INV-, responsável, hash). | 7 |
| [`epi_inventario_item_api`](#epi_inventario_item_api) | Contagem do inventário: quantidade do sistema × contada. | 4 |
| [`epi_material_api`](#epi_material_api) | Materiais / EPIs (material e CA na mesma tabela), foto, troca em dias, estoque mínimo. | 22 |
| [`epi_motivo_api`](#epi_motivo_api) | Motivos de movimento: 0 entrega, 1 devolução, 2 perda, 3 descarte. | 6 |
| [`epi_mov_api`](#epi_mov_api) | Movimentos (ENTREGA, DEVOLUCAO, TRANSPORTE, DESCARTE): requisição → conclusão com rosto/senha, fotos e termo. | 27 |
| [`epi_mov_item_api`](#epi_mov_item_api) | Itens de cada movimento (quantidade, CA e validade congelados, próxima troca). | 8 |
| [`epi_param_api`](#epi_param_api) | Parâmetros do EPI (textos dos termos, alertas, impedir entrega sem estoque). | 8 |
| [`epi_perfil_api`](#epi_perfil_api) | Perfis de materiais. | 4 |
| [`epi_perfil_cargo_api`](#epi_perfil_cargo_api) | Cargos que usam cada perfil (função = cargo). | 2 |
| [`epi_perfil_material_api`](#epi_perfil_material_api) | Itens de cada perfil (quantidade e troca em dias). | 4 |
| [`epi_transacao_api`](#epi_transacao_api) | Extrato do estoque (entrada, entrega, devolução, transferência, ajuste, inventário, descarte). | 10 |

## Tabelas

### afd_config_api

**Configuração da geração/leitura de AFD por empresa.**

- Módulo: Relógios de ponto (REP) e integração
- Usada em: `afd-repp.js`, `bases.js`, `fiscal.js` — rotas: `POST /api/fiscal/config`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `pk_id` | integer | não | `1` | PK | Referência ao(à) pk (id). |
| 2 | `nm_inpi` | character varying(17) | sim |  |  | Número: inpi. |
| 3 | `ds_cpf_resp` | character varying(11) | sim |  |  | Texto: CPF responsável. |
| 4 | `ds_local` | text | sim |  |  | Texto: local. |
| 5 | `dt_alterado` | timestamp without time zone | sim | `LOCALTIMESTAMP` |  | Data e hora: alterado. |
| 6 | `ds_alterado_por` | text | sim |  |  | Texto: alterado por. |

### afd_repp_api

**Controle do REP-P (app como registrador de ponto por programa): NSR e dados do AFD.**

- Módulo: Relógios de ponto (REP) e integração
- Usada em: `afd-repp.js`, `bases.js`, `fiscal.js` — rotas: `GET /api/fiscal/reps`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `pk_id` | bigint | não | `nextval('afd_repp_api_pk_id_seq'::regcla` | PK | Referência ao(à) pk (id). |
| 2 | `ds_serie` | character varying(20) | não |  |  | Texto: série. |
| 3 | `nm_nsr` | bigint | não |  |  | Número: NSR. |
| 4 | `nm_tipo` | smallint | não |  |  | Número: tipo. |
| 5 | `dt_ref` | timestamp without time zone | não |  |  | Data e hora: referência. |
| 6 | `ds_cpf` | character varying(14) | sim |  |  | Texto: CPF. |
| 7 | `ds_linha` | text | não |  |  | Texto: linha. |
| 8 | `ds_hash` | character(64) | sim |  |  | Texto: hash SHA-256. |
| 9 | `ds_chave` | text | sim |  |  | Texto: chave. |
| 10 | `ds_coletor` | character(2) | sim |  |  | Texto: coletor. |
| 11 | `ck_offline` | boolean | sim |  |  | Sim/não: offline. |
| 12 | `dt_gravado` | timestamp without time zone | não | `LOCALTIMESTAMP` |  | Data e hora: gravado. |
| 13 | `ds_origem` | text | sim |  |  | Texto: origem. |

Índices: `afd_repp_api_ds_serie_nm_nsr_key` (ds_serie, nm_nsr, único); `ix_afd_repp_tipo` (ds_serie, nm_tipo, nm_nsr); `ux_afd_repp_origem` (ds_origem) WHERE (ds_origem IS NOT NULL, único)

### cerca_pessoas_api

**Cerca virtual: locais permitidos por colaborador para bater ponto no app.**

- Módulo: App, acesso e sistema (tabelas *_api)
- Usada em: `bases.js`, `locais.js` — rotas: `POST /api/persons/:pk/geofence`, `DELETE /api/persons/:pk/geofence`, `GET /api/locations/filters`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `fk_pessoa` | integer | não |  | PK | Referência: pessoa. |
| 2 | `nm_lat` | double precision | não |  |  | Número: latitude. |
| 3 | `nm_lng` | double precision | não |  |  | Número: longitude. |
| 4 | `nm_raio` | integer | não | `200` |  | Número: raio (m). |
| 5 | `ds_nome` | text | sim |  |  | Texto: nome. |
| 6 | `ck_ativo` | boolean | não | `true` |  | Sim/não: ativo. |
| 7 | `dt_alterado` | timestamp without time zone | sim | `LOCALTIMESTAMP` |  | Data e hora: alterado. |
| 8 | `ds_alterado_por` | text | sim |  |  | Texto: alterado por. |

### dispositivos_api

**Aparelhos (celulares/tablets) conectados: token, base e uso.**

- Módulo: App, acesso e sistema (tabelas *_api) · fica no schema **master**
- Usada em: `server.js`, `bases.js` — rotas: `POST /api/auth/tenant`, `GET /api/devices`, `POST /api/devices`, `DELETE /api/devices/:id`, `GET /api/admin/tenants/count`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `pk_id_dispositivo` | integer | não | `nextval('dispositivos_api_pk_id_disposit` | PK | Identificador (chave primária). |
| 2 | `ds_token` | character varying(100) | não |  |  | Texto: token. |
| 3 | `ds_nome` | character varying(100) | não |  |  | Texto: nome. |
| 4 | `ds_tenant` | character varying(50) | não |  |  | Texto: base. |
| 5 | `ds_local` | character varying(100) | sim |  |  | Texto: local. |
| 6 | `ck_ativo` | boolean | não | `true` |  | Sim/não: ativo. |
| 7 | `dt_criacao` | timestamp without time zone | não | `now()` |  | Data e hora: data de criação. |
| 8 | `dt_ultimo_uso` | timestamp without time zone | sim |  |  | Data e hora: último uso. |

Índices: `dispositivos_api_ds_token_key` (ds_token, único); `ix_d_token` (ds_token)

### faces

**Faces cadastradas para o reconhecimento facial: foto (base64) e descritor de 128 números por colaborador.**

- Módulo: App, acesso e sistema (tabelas *_api)
- Usada em: `server.js`, `bases.js`, `documentos.js`, `epi.js` — rotas: `POST /api/auth/tenant`, `GET /api/persons`, `GET /api/persons/:pk/image`, `POST /api/app/faces/authorization`, `POST /api/sync/faces/registration`, `DELETE /api/persons/:pk/face`, `GET /api/persons/search`, `POST /api/clocking/recognize`, `GET /api/sync/faces`, `POST /api/sync/faces`, `POST /api/sync/faces/sample`, `GET /api/admin/tenants/count` e mais 6

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `id` | integer | não |  | PK | Identificador (sequencial). |
| 2 | `fk_id_hs_tb_01170` | text | sim |  |  | Referência → hs_tb_01170 (colaboradores). |
| 3 | `img_bs_64` | text | sim |  |  | Foto do rosto em base64 (usada nos termos e documentos). |
| 4 | `dt_cadastro` | timestamp without time zone | não | `LOCALTIMESTAMP(3)` |  | Data e hora: cadastro. |
| 5 | `face_descriptor` | text | sim |  |  | Descritor facial (JSON com 128 números, um ou mais por pessoa). |
| 6 | `nm_amostras_base` | integer | sim |  |  | Número: amostras base. |

Índices: `pk_faces` (id, único)

### faces_grants_api

**Liberações temporárias de cadastro de face.**

- Módulo: App, acesso e sistema (tabelas *_api)
- Usada em: `server.js` — rotas: `POST /api/persons/:pk/face`, `POST /api/app/faces/authorization`, `POST /api/sync/faces/registration`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `pk_id` | integer | não | `nextval('faces_grants_api_pk_id_seq'::re` | PK | Referência ao(à) pk (id). |
| 2 | `ds_hash` | character(64) | não |  |  | Texto: hash SHA-256. |
| 3 | `ds_login` | text | não |  |  | Texto: login. |
| 4 | `ds_tenant` | text | não |  |  | Texto: base. |
| 5 | `ds_empresas` | text | sim |  |  | Texto: empresas. |
| 6 | `dt_criado` | timestamp without time zone | sim | `now()` |  | Data e hora: criado. |
| 7 | `dt_expira` | timestamp without time zone | não |  |  | Data e hora: expira. |
| 8 | `ck_ativo` | boolean | sim | `true` |  | Sim/não: ativo. |

Índices: `faces_grants_api_ds_hash_key` (ds_hash, único)

### loc_batidas_api

**Localização (GPS) de cada batida feita pelo app.**

- Módulo: App, acesso e sistema (tabelas *_api)
- Usada em: `server.js`, `bases.js`, `locais.js`, `rotinas.js`, `tratamento.js` — rotas: `POST /api/sync/faces/sample`, `POST /api/sync/punches`, `GET /api/persons/:pk/geofence`, `GET /api/locations/filters`, `GET /api/locations/employees`, `POST /api/routines/afd/import`, `GET /api/timesheet/grid`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `pk_id` | integer | não | `nextval('loc_batidas_api_pk_id_seq'::reg` | PK | Referência ao(à) pk (id). |
| 2 | `ds_serie` | text | sim |  |  | Texto: série. |
| 3 | `fk_pessoa` | integer | sim |  |  | Referência: pessoa. |
| 4 | `dt_marc` | timestamp without time zone | sim |  |  | Data e hora: marcação. |
| 5 | `nm_lat` | double precision | sim |  |  | Número: latitude. |
| 6 | `nm_lng` | double precision | sim |  |  | Número: longitude. |
| 7 | `nm_precisao` | real | sim |  |  | Número: precisão (m). |
| 8 | `dt_criado` | timestamp without time zone | sim | `now()` |  | Data e hora: criado. |

Índices: `ix_loc_pessoa` (fk_pessoa, dt_marc); `loc_batidas_api_ds_serie_key` (ds_serie, único)

### sessoes_api

**Sessões de login do site (token Bearer).**

- Módulo: App, acesso e sistema (tabelas *_api) · fica no schema **master**
- Usada em: `server.js`, `bases.js` — rotas: `POST /api/auth/password`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `pk_id_sessao` | bigint | não | `nextval('sessoes_api_pk_id_sessao_seq'::` | PK | Identificador (chave primária). |
| 2 | `ds_token` | character varying(100) | não |  |  | Texto: token. |
| 3 | `ds_refresh` | character varying(100) | não |  |  | Texto: renovação. |
| 4 | `ds_login` | character varying(100) | não |  |  | Texto: login. |
| 5 | `ds_tenant` | character varying(50) | não |  |  | Texto: base. |
| 6 | `dt_criacao` | timestamp without time zone | não | `now()` |  | Data e hora: data de criação. |
| 7 | `dt_expira` | timestamp without time zone | não |  |  | Data e hora: expira. |
| 8 | `dt_refresh_exp` | timestamp without time zone | não |  |  | Data e hora: renovação expiração. |
| 9 | `dt_ultimo_uso` | timestamp without time zone | sim |  |  | Data e hora: último uso. |
| 10 | `ck_ativo` | boolean | não | `true` |  | Sim/não: ativo. |

Índices: `ix_s_expira` (dt_expira); `ix_s_refresh` (ds_refresh); `ix_s_token` (ds_token); `sessoes_api_ds_refresh_key` (ds_refresh, único); `sessoes_api_ds_token_key` (ds_token, único)

### tenants_api

**Bases (clientes): schema, nome e configuração de cada base.**

- Módulo: App, acesso e sistema (tabelas *_api) · fica no schema **master**
- Usada em: `server.js`, `bases.js` — rotas: `POST /api/admin/tenants`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `ds_tenant` | character varying(50) | não |  | PK | Texto: base. |
| 2 | `ds_label` | character varying(100) | não |  |  | Texto: rótulo. |
| 3 | `ds_database` | character varying(63) | não |  |  | Texto: banco. |
| 4 | `ds_schema` | character varying(63) | não |  |  | Texto: schema. |
| 5 | `ck_ativo` | boolean | não | `true` |  | Sim/não: ativo. |
| 6 | `dt_criacao` | timestamp without time zone | não | `now()` |  | Data e hora: data de criação. |

### usuarios_api

**Usuários do site (login, senha em hash SHA-256, perfil, ativo).**

- Módulo: App, acesso e sistema (tabelas *_api) · fica no schema **master**
- Usada em: `server.js`, `bases.js`, `epi.js` — rotas: `POST /api/auth/login`, `POST /api/sync/faces/registration`, `GET /api/sync/admins`, `GET /api/users`, `POST /api/users`, `PUT /api/users/:id`, `POST /api/auth/password`, `POST /api/users/:id/new-password`, `DELETE /api/users/:id`, `GET /api/admin/tenants/count`, `POST /api/ppe/movements/:id/complete`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `pk_id_usuario` | integer | não | `nextval('usuarios_api_pk_id_usuario_seq'` | PK | Identificador (chave primária). |
| 2 | `ds_login` | character varying(100) | não |  |  | Texto: login. |
| 3 | `ds_senha` | character varying(200) | não |  |  | Senha em hash SHA-256 (hexadecimal) — nunca em texto. |
| 4 | `ds_tenant` | character varying(50) | não |  |  | Texto: base. |
| 5 | `ck_ativo` | boolean | não | `true` |  | Sim/não: ativo. |
| 6 | `dt_criacao` | timestamp without time zone | não | `now()` |  | Data e hora: data de criação. |
| 7 | `dt_ultimo_login` | timestamp without time zone | sim |  |  | Data e hora: último login. |
| 8 | `ck_master` | boolean | não | `false` |  | Sim/não: master. |

Índices: `usuarios_api_ds_login_key` (ds_login, único)

### usuarios_empresas_api

**Empresas que cada usuário pode ver (escopo).**

- Módulo: App, acesso e sistema (tabelas *_api) · fica no schema **master**
- Usada em: `server.js`, `bases.js` — rotas: `POST /api/sync/punches`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `pk_id` | integer | não | `nextval('usuarios_empresas_api_pk_id_seq` | PK | Referência ao(à) pk (id). |
| 2 | `fk_id_usuario` | integer | não |  | FK → usuarios_api.pk_id_usuario | Referência → usuarios_api (usuários do site). |
| 3 | `ds_tenant` | character varying(50) | não |  |  | Texto: base. |
| 4 | `fk_empresa` | integer | não |  |  | Referência: empresa. |

Índices: `usuarios_empresas_api_fk_id_usuario_ds_tenant_fk_empresa_key` (fk_id_usuario, ds_tenant, fk_empresa, único)

### doc_assinaturas_api

**Assinaturas dos documentos (rosto, data/hora, IP, localização, hash).**

- Módulo: Documentos e mensagens
- Usada em: `bases.js`, `documentos.js`, `locais.js` — rotas: `POST /api/documents/convert`, `GET /api/documents`, `GET /api/documents/panel`, `GET /api/documents/:id`, `DELETE /api/documents/:id`, `GET /api/documents/signatures/:aid/:item(foto|assinatura|arquivo)`, `GET /api/app/documents`, `GET /api/app/documents/:aid`, `POST /api/app/documents/:aid/sign`, `GET /api/locations/person/:pk`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `pk_id` | integer | não | `nextval('doc_assinaturas_api_pk_id_seq':` | PK | Referência ao(à) pk (id). |
| 2 | `fk_doc` | integer | não |  | FK → doc_documentos_api.pk_id | Referência → doc_documentos_api (documentos enviados para assinatura). |
| 3 | `fk_pessoa` | integer | não |  |  | Referência: pessoa. |
| 4 | `ds_html` | text | sim |  |  | Texto: HTML. |
| 5 | `ds_status` | text | não | `'pendente'::text` |  | Texto: situação. |
| 6 | `dt_visto` | timestamp without time zone | sim |  |  | Data e hora: visto. |
| 7 | `dt_assinado` | timestamp without time zone | sim |  |  | Data e hora: assinado. |
| 8 | `bl_assinatura` | bytea | sim |  |  | Bl assinatura. |
| 9 | `bl_foto` | bytea | sim |  |  | Bl foto. |
| 10 | `nm_similaridade` | real | sim |  |  | Número: similaridade (%). |
| 11 | `ds_dispositivo` | text | sim |  |  | Texto: aparelho. |
| 12 | `ds_ip` | text | sim |  |  | Texto: endereço IP. |
| 13 | `ds_geo` | text | sim |  |  | Texto: localização. |
| 14 | `ds_hash` | text | sim |  |  | Texto: hash SHA-256. |

Índices: `doc_assinaturas_api_fk_doc_fk_pessoa_key` (fk_doc, fk_pessoa, único); `ix_doc_ass_pessoa` (fk_pessoa, ds_status)

### doc_documentos_api

**Documentos enviados para assinatura (PDF, destinatários, prazos).**

- Módulo: Documentos e mensagens
- Usada em: `bases.js`, `documentos.js`, `locais.js` — rotas: `POST /api/documents/convert`, `GET /api/documents`, `GET /api/documents/panel`, `GET /api/documents/:id`, `DELETE /api/documents/:id`, `GET /api/documents/:id/original`, `GET /api/documents/signatures/:aid/:item(foto|assinatura|arquivo)`, `GET /api/app/documents`, `GET /api/locations/person/:pk`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `pk_id` | integer | não | `nextval('doc_documentos_api_pk_id_seq'::` | PK | Referência ao(à) pk (id). |
| 2 | `ds_titulo` | text | não |  |  | Texto: título. |
| 3 | `ds_descricao` | text | sim |  |  | Texto: descrição. |
| 4 | `ds_tipo` | text | não |  |  | Texto: tipo. |
| 5 | `ds_origem` | text | não | `'manual'::text` |  | Texto: origem. |
| 6 | `bl_arquivo` | bytea | sim |  |  | Bl arquivo. |
| 7 | `ds_nome_arquivo` | text | sim |  |  | Texto: nome arquivo. |
| 8 | `ds_html` | text | sim |  |  | Texto: HTML. |
| 9 | `nm_pagina` | integer | sim |  |  | Número: página. |
| 10 | `nm_x` | real | sim |  |  | Número: posição X. |
| 11 | `nm_y` | real | sim |  |  | Número: posição Y. |
| 12 | `nm_w` | real | sim |  |  | Número: largura. |
| 13 | `nm_h` | real | sim |  |  | Número: altura. |
| 14 | `ds_pos_html` | text | sim |  |  | Texto: posição HTML. |
| 15 | `dt_periodo_ini` | date | sim |  |  | Data: período início. |
| 16 | `dt_periodo_fim` | date | sim |  |  | Data: período fim. |
| 17 | `fk_empresa` | integer | sim |  |  | Referência: empresa. |
| 18 | `ds_criado_por` | text | sim |  |  | Texto: criado por. |
| 19 | `dt_criado` | timestamp without time zone | sim | `now()` |  | Data e hora: criado. |
| 20 | `ck_ativo` | boolean | sim | `true` |  | Sim/não: ativo. |
| 21 | `ds_hash` | text | sim |  |  | Texto: hash SHA-256. |

### msg_pessoas_api

**Mensagens para colaboradores (aparecem no app) e leitura.**

- Módulo: Documentos e mensagens
- Usada em: `bases.js`, `mensagens.js` — rotas: `GET /api/persons/:pk/messages`, `POST /api/persons/:pk/messages`, `DELETE /api/persons/messages/:id`, `GET /api/app/messages`, `POST /api/app/messages/:id/read`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `pk_id` | integer | não | `nextval('msg_pessoas_api_pk_id_seq'::reg` | PK | Referência ao(à) pk (id). |
| 2 | `fk_pessoa` | integer | não |  |  | Referência: pessoa. |
| 3 | `ds_texto` | text | não |  |  | Texto: texto. |
| 4 | `ds_modo` | text | não | `'sempre'::text` |  | Texto: modo. |
| 5 | `dt_inicio` | date | sim |  |  | Data: início. |
| 6 | `dt_fim` | date | sim |  |  | Data: fim. |
| 7 | `ck_ativo` | boolean | não | `true` |  | Sim/não: ativo. |
| 8 | `dt_criado` | timestamp without time zone | sim | `now()` |  | Data e hora: criado. |
| 9 | `ds_criado_por` | text | sim |  |  | Texto: criado por. |
| 10 | `dt_lida` | timestamp without time zone | sim |  |  | Data e hora: lida. |
| 11 | `nm_exibicoes` | integer | não | `0` |  | Número: exibições. |
| 12 | `nm_duracao` | integer | não | `10` |  | Número: duração. |

Índices: `ix_msg_pessoa` (fk_pessoa, ck_ativo)

### epi_almox_api

**Almoxarifados.**

- Módulo: EPI / materiais
- Usada em: `epi.js` — rotas: `GET /api/ppe/materials/:id`, `GET /api/ppe/support`, `POST /api/ppe/warehouse`, `POST /api/ppe/stock/entry`, `POST /api/ppe/movements`, `GET /api/ppe/movements`, `POST /api/ppe/inventory`, `GET /api/ppe/inventory/:id/term`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `codigo` | text | não |  | PK | Código. |
| 2 | `descricao` | text | não |  |  | Descrição. |
| 3 | `ativo` | boolean | não | `true` |  | Sim/não: ativo. |

### epi_caepi_api

**Base OFICIAL de CAs do Ministério do Trabalho (CAEPI) — schema master, atualizada sozinha a cada 20 h.**

- Módulo: EPI / materiais · fica no schema **master**
- Usada em: `epi.js`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `ca` | text | não |  | PK | CA. |
| 2 | `validade` | date | sim |  |  | Data: validade. |
| 3 | `situacao` | text | sim |  |  | Situação. |
| 4 | `cnpj` | text | sim |  |  | CNPJ. |
| 5 | `fabricante` | text | sim |  |  | Fabricante. |
| 6 | `natureza` | text | sim |  |  | Natureza. |
| 7 | `equipamento` | text | sim |  |  | Equipamento. |
| 8 | `descricao` | text | sim |  |  | Descrição. |
| 9 | `marca` | text | sim |  |  | Marca. |
| 10 | `referencia` | text | sim |  |  | Referência. |
| 11 | `cor` | text | sim |  |  | Cor. |
| 12 | `aprovado_para` | text | sim |  |  | Aprovado para. |
| 13 | `norma` | text | sim |  |  | Norma. |
| 14 | `atualizado_em` | timestamp with time zone | não | `now()` |  | Data e hora: atualizado em. |

### epi_estoque_api

**Saldo de cada material em cada almoxarifado.**

- Módulo: EPI / materiais
- Usada em: `epi.js` — rotas: `POST /api/ppe/ca-registry/update`, `GET /api/ppe/materials/:id`, `GET /api/ppe/stock`, `POST /api/ppe/stock/entry`, `GET /api/ppe/inventory`, `POST /api/ppe/inventory`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `almox` | text | não |  | PK FK → epi_almox_api.codigo | Referência → epi_almox_api (almoxarifados). |
| 2 | `material_id` | integer | não |  | PK FK → epi_material_api.id | Referência → epi_material_api (materiais / epis). |
| 3 | `quantidade` | integer | não | `0` |  | Quantidade. |
| 4 | `localizacao` | text | sim |  |  | Localização. |

### epi_gestor_api

**Gestores de materiais (marcação no cadastro de pessoas): usam o almoxarifado pelo app.**

- Módulo: EPI / materiais
- Usada em: `epi.js` — rotas: `GET /api/app/ppe`, `GET /api/ppe/managers/:pk`, `POST /api/ppe/managers/:pk`, `GET /api/ppe/managers`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `pk` | integer | não |  | PK | Pk. |
| 2 | `desde` | timestamp with time zone | não | `now()` |  | Data e hora: desde. |
| 3 | `por` | text | sim |  |  | Por. |

### epi_inventario_api

**Inventários de cada almoxarifado (código INV-, responsável, hash).**

- Módulo: EPI / materiais
- Usada em: `epi.js` — rotas: `GET /api/ppe/inventory`, `POST /api/ppe/inventory`, `GET /api/ppe/inventory/:id/term`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `id` | integer | não | `nextval('epi_inventario_api_id_seq'::reg` | PK | Identificador (sequencial). |
| 2 | `codigo` | text | sim |  |  | Código. |
| 3 | `almox` | text | não |  | FK → epi_almox_api.codigo | Referência → epi_almox_api (almoxarifados). |
| 4 | `obs` | text | sim |  |  | Observação. |
| 5 | `criado_por` | text | sim |  |  | Criado por. |
| 6 | `criado_em` | timestamp with time zone | não | `now()` |  | Data e hora: criado em. |
| 7 | `hash` | text | sim |  |  | Hash SHA-256. |

### epi_inventario_item_api

**Contagem do inventário: quantidade do sistema × contada.**

- Módulo: EPI / materiais
- Usada em: `epi.js` — rotas: `GET /api/ppe/inventory`, `POST /api/ppe/inventory`, `GET /api/ppe/inventory/:id/term`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `inv_id` | integer | não |  | PK FK → epi_inventario_api.id | Referência → epi_inventario_api (inventários de cada almoxarifado). |
| 2 | `material_id` | integer | não |  | PK FK → epi_material_api.id | Referência → epi_material_api (materiais / epis). |
| 3 | `sistema` | integer | não |  |  | Quantidade que o sistema tinha no almoxarifado na hora da contagem. |
| 4 | `contado` | integer | não |  |  | Quantidade contada (passa a ser o estoque). |

### epi_material_api

**Materiais / EPIs (material e CA na mesma tabela), foto, troca em dias, estoque mínimo.**

- Módulo: EPI / materiais
- Usada em: `epi.js` — rotas: `POST /api/ppe/ca-registry/update`, `GET /api/ppe/materials/:id/photo`, `POST /api/ppe/materials`, `PUT /api/ppe/materials/:id`, `POST /api/ppe/materials/:id/photo`, `GET /api/ppe/profiles`, `GET /api/ppe/stock`, `POST /api/ppe/stock/entry`, `GET /api/ppe/employees/:pk`, `POST /api/ppe/movements`, `GET /api/ppe/movements`, `POST /api/ppe/movements/:id/complete` e mais 7

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `id` | integer | não | `nextval('epi_material_api_id_seq'::regcl` | PK | Identificador (sequencial). |
| 2 | `codigo` | text | não |  |  | Código. |
| 3 | `descricao` | text | não |  |  | Descrição. |
| 4 | `tipo` | text | não | `'EPI'::text` |  | Tipo. |
| 5 | `ca` | text | sim |  |  | Número do CA (opcional). |
| 6 | `ca_validade` | date | sim |  |  | Data: CA validade. |
| 7 | `ca_situacao` | text | sim |  |  | CA situação. |
| 8 | `ca_fabricante` | text | sim |  |  | CA fabricante. |
| 9 | `ca_equipamento` | text | sim |  |  | CA equipamento. |
| 10 | `ca_descricao` | text | sim |  |  | CA descrição. |
| 11 | `ca_conferido_em` | timestamp with time zone | sim |  |  | Data e hora: CA conferido em. |
| 12 | `foto` | bytea | sim |  |  | Foto. |
| 13 | `foto_tipo` | text | sim |  |  | Foto tipo. |
| 14 | `foto_origem` | text | sim |  |  | De onde veio a foto (ConsultaCA, arquivo ou câmera). |
| 15 | `troca_dias` | integer | sim |  |  | Periodicidade de troca em dias (o perfil pode sobrescrever). |
| 16 | `valor_unit` | numeric(12,2) | sim |  |  | Valor unitário. |
| 17 | `estoque_minimo` | integer | não | `0` |  | Estoque mínimo. |
| 18 | `max_requisicao` | integer | sim |  |  | Máximo requisição. |
| 19 | `controla_estoque` | boolean | não | `true` |  | Sim/não: controla estoque. |
| 20 | `ativo` | boolean | não | `true` |  | Sim/não: ativo. |
| 21 | `criado_em` | timestamp with time zone | não | `now()` |  | Data e hora: criado em. |
| 22 | `atualizado_em` | timestamp with time zone | sim |  |  | Data e hora: atualizado em. |

Índices: `epi_material_api_codigo_key` (codigo, único)

### epi_motivo_api

**Motivos de movimento: 0 entrega, 1 devolução, 2 perda, 3 descarte.**

- Módulo: EPI / materiais
- Usada em: `epi.js` — rotas: `GET /api/ppe/support`, `POST /api/ppe/movements`, `GET /api/ppe/movements`, `POST /api/app/ppe/request`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `id` | integer | não | `nextval('epi_motivo_api_id_seq'::regclas` | PK | Identificador (sequencial). |
| 2 | `codigo` | text | não |  |  | Código. |
| 3 | `descricao` | text | não |  |  | Descrição. |
| 4 | `tipo` | integer | não | `0` |  | 0 = entrega, 1 = devolução, 2 = perda, 3 = descarte. |
| 5 | `volta_estoque` | boolean | não | `true` |  | Na devolução: o item volta para o estoque. |
| 6 | `ativo` | boolean | não | `true` |  | Sim/não: ativo. |

Índices: `epi_motivo_api_codigo_key` (codigo, único)

### epi_mov_api

**Movimentos (ENTREGA, DEVOLUCAO, TRANSPORTE, DESCARTE): requisição → conclusão com rosto/senha, fotos e termo.**

- Módulo: EPI / materiais
- Usada em: `epi.js` — rotas: `POST /api/ppe/ca-registry/update`, `POST /api/ppe/stock/entry`, `GET /api/ppe/employees/:pk`, `POST /api/ppe/movements`, `GET /api/ppe/movements`, `POST /api/ppe/movements/:id/cancel`, `POST /api/ppe/movements/:id/complete`, `GET /api/app/ppe`, `POST /api/app/ppe/request`, `GET /api/ppe/panel`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `id` | integer | não | `nextval('epi_mov_api_id_seq'::regclass)` | PK | Identificador (sequencial). |
| 2 | `codigo` | text | sim |  |  | Código do movimento: ENT-, DEV-, TRA-, DES- ou REQ- (requisição do app) + número. |
| 3 | `tipo` | text | não |  |  | ENTREGA, DEVOLUCAO, TRANSPORTE ou DESCARTE. |
| 4 | `status` | text | não | `'PENDENTE'::text` |  | PENDENTE, EM_TRANSITO (transporte retirado), CONCLUIDO ou CANCELADO. |
| 5 | `pessoa` | integer | não |  |  | Colaborador (ou transportador / responsável pelo descarte) → hs_tb_01170. |
| 6 | `almox` | text | sim |  |  | Almoxarifado. |
| 7 | `almox_destino` | text | sim |  |  | Almoxarifado destino. |
| 8 | `motivo_id` | integer | sim |  |  | Referência ao(à) motivo (id). |
| 9 | `obs` | text | sim |  |  | Observação. |
| 10 | `criado_por` | text | sim |  |  | Criado por. |
| 11 | `criado_em` | timestamp with time zone | não | `now()` |  | Data e hora: criado em. |
| 12 | `concluido_em` | timestamp with time zone | sim |  |  | Data e hora: concluído em. |
| 13 | `concluido_por` | text | sim |  |  | Concluído por. |
| 14 | `foto` | bytea | sim |  |  | Foto da pessoa no momento (JPEG). |
| 15 | `similaridade` | numeric(5,1) | sim |  |  | % de semelhança do rosto com o cadastro. |
| 16 | `hash` | text | sim |  |  | SHA-256 do conteúdo do termo + fotos (código de verificação). |
| 17 | `ip` | text | sim |  |  | Endereço IP. |
| 18 | `geo` | text | sim |  |  | Localização. |
| 19 | `texto_termo` | text | sim |  |  | Texto do termo congelado na conclusão. |
| 20 | `chegada_em` | timestamp with time zone | sim |  |  | Data e hora: chegada em. |
| 21 | `chegada_por` | text | sim |  |  | Chegada por. |
| 22 | `cancelado_em` | timestamp with time zone | sim |  |  | Data e hora: cancelado em. |
| 23 | `cancelado_por` | text | sim |  |  | Cancelado por. |
| 24 | `motivo_cancel` | text | sim |  |  | Motivo cancelamento. |
| 25 | `foto_item` | bytea | sim |  |  | Foto do item no momento (JPEG). |
| 26 | `rosto_conferido` | boolean | sim |  |  | Rosto conferido com o cadastro (sem trava: falso também conclui). |
| 27 | `confirmacao` | text | sim |  |  | Como foi confirmado: 'FACE' ou 'SENHA:<login>'. |

Índices: `epi_mov_pessoa_idx` (pessoa, status)

### epi_mov_item_api

**Itens de cada movimento (quantidade, CA e validade congelados, próxima troca).**

- Módulo: EPI / materiais
- Usada em: `epi.js` — rotas: `POST /api/ppe/ca-registry/update`, `POST /api/ppe/stock/entry`, `GET /api/ppe/employees/:pk`, `POST /api/ppe/movements`, `GET /api/ppe/movements`, `POST /api/ppe/movements/:id/complete`, `GET /api/app/ppe`, `POST /api/app/ppe/request`, `GET /api/ppe/panel`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `mov_id` | integer | não |  | PK FK → epi_mov_api.id | Referência → epi_mov_api (movimentos). |
| 2 | `material_id` | integer | não |  | PK FK → epi_material_api.id | Referência → epi_material_api (materiais / epis). |
| 3 | `quantidade` | integer | não |  |  | Quantidade. |
| 4 | `ca` | text | sim |  |  | CA. |
| 5 | `ca_validade` | date | sim |  |  | Data: CA validade. |
| 6 | `valor_unit` | numeric(12,2) | sim |  |  | Valor unitário. |
| 7 | `motivo_id` | integer | sim |  |  | Referência ao(à) motivo (id). |
| 8 | `proxima_troca` | date | sim |  |  | Data da próxima troca calculada na entrega. |

### epi_param_api

**Parâmetros do EPI (textos dos termos, alertas, impedir entrega sem estoque).**

- Módulo: EPI / materiais
- Usada em: `epi.js` — rotas: `GET /api/ppe/support`, `POST /api/ppe/params`, `POST /api/ppe/movements/:id/complete`, `GET /api/ppe/panel`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `id` | boolean | não | `true` | PK | Identificador (sequencial). |
| 2 | `texto_entrega` | text | sim |  |  | Texto entrega. |
| 3 | `texto_devolucao` | text | sim |  |  | Texto devolução. |
| 4 | `texto_transporte` | text | sim |  |  | Texto transporte. |
| 5 | `dias_alerta_ca` | integer | não | `30` |  | Dias alerta CA. |
| 6 | `dias_alerta_troca` | integer | não | `7` |  | Dias alerta troca. |
| 7 | `bloqueia_sem_estoque` | boolean | não | `false` |  | Impede entrega sem estoque (desligado = roda liso; estoque pode ficar negativo). |
| 8 | `texto_descarte` | text | sim |  |  | Texto descarte. |

### epi_perfil_api

**Perfis de materiais.**

- Módulo: EPI / materiais
- Usada em: `epi.js` — rotas: `GET /api/ppe/job-titles`, `GET /api/ppe/profiles`, `POST /api/ppe/profiles`, `POST /api/ppe/stock/entry`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `id` | integer | não | `nextval('epi_perfil_api_id_seq'::regclas` | PK | Identificador (sequencial). |
| 2 | `codigo` | text | não |  |  | Código. |
| 3 | `descricao` | text | não |  |  | Descrição. |
| 4 | `ativo` | boolean | não | `true` |  | Sim/não: ativo. |

Índices: `epi_perfil_api_codigo_key` (codigo, único)

### epi_perfil_cargo_api

**Cargos que usam cada perfil (função = cargo).**

- Módulo: EPI / materiais
- Usada em: `epi.js` — rotas: `GET /api/ppe/job-titles`, `GET /api/ppe/profiles`, `POST /api/ppe/profiles`, `POST /api/ppe/stock/entry`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `perfil_id` | integer | não |  | PK FK → epi_perfil_api.id | Referência → epi_perfil_api (perfis de materiais). |
| 2 | `cargo_id` | integer | não |  | PK | Referência ao(à) cargo (id). |

### epi_perfil_material_api

**Itens de cada perfil (quantidade e troca em dias).**

- Módulo: EPI / materiais
- Usada em: `epi.js` — rotas: `GET /api/ppe/profiles`, `POST /api/ppe/profiles`, `POST /api/ppe/stock/entry`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `perfil_id` | integer | não |  | PK FK → epi_perfil_api.id | Referência → epi_perfil_api (perfis de materiais). |
| 2 | `material_id` | integer | não |  | PK FK → epi_material_api.id | Referência → epi_material_api (materiais / epis). |
| 3 | `quantidade` | integer | não | `1` |  | Quantidade. |
| 4 | `troca_dias` | integer | sim |  |  | Troca dias. |

### epi_transacao_api

**Extrato do estoque (entrada, entrega, devolução, transferência, ajuste, inventário, descarte).**

- Módulo: EPI / materiais
- Usada em: `epi.js` — rotas: `GET /api/ppe/stock`, `POST /api/ppe/movements/:id/complete`

| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |
|---|---|---|---|---|---|---|
| 1 | `id` | bigint | não | `nextval('epi_transacao_api_id_seq'::regc` | PK | Identificador (sequencial). |
| 2 | `material_id` | integer | não |  |  | Referência ao(à) material (id). |
| 3 | `almox` | text | sim |  |  | Almoxarifado. |
| 4 | `almox_destino` | text | sim |  |  | Almoxarifado destino. |
| 5 | `tipo` | text | não |  |  | ENTRADA, ENTREGA, DEVOLUCAO, TRANSFERENCIA_SAIDA, TRANSFERENCIA_ENTRADA, AJUSTE, INVENTARIO ou DESCARTE. |
| 6 | `quantidade` | integer | não |  |  | Quantidade com sinal (+ entra, − sai). |
| 7 | `data` | timestamp with time zone | não | `now()` |  | Data e hora: data. |
| 8 | `usuario` | text | sim |  |  | Usuário. |
| 9 | `mov_id` | integer | sim |  |  | Referência ao(à) movimento (id). |
| 10 | `obs` | text | sim |  |  | Observação. |

Índices: `epi_transacao_mat_idx` (material_id, data)
