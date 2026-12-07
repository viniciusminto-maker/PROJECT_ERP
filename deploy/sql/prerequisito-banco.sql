-- Pré-requisito do BANCO do PROJECT_ERP (não de cada base/schema). Rodar UMA vez por banco, como superusuário:
--   sudo -u postgres psql -v ON_ERROR_STOP=1 -d <banco> -f deploy/sql/prerequisito-banco.sql
-- O instalador (deploy/linux/instalar.sh) já roda. Reexecutável.
--
-- Por que existe: as rotinas do Saturno (convertidas de T-SQL) gravam 0/1 em colunas BIT -> boolean ("SET ck = 0",
-- INSERT de 0/1). O PostgreSQL só converte integer -> boolean de forma explícita; aqui a conversão passa a valer também
-- em atribuições, NESTE banco (pg_cast é do banco inteiro). Isso exige superusuário, por isso fica fora das migrações
-- versionadas por base (db/structure/V1 só confere que foi feito e para com uma mensagem clara se não foi).
-- Os operadores = / <> entre boolean e integer não são daqui: são criados no schema de cada base pela V1 (sem
-- superusuário).
UPDATE pg_catalog.pg_cast SET castcontext = 'a'
 WHERE castsource = 'integer'::regtype AND casttarget = 'boolean'::regtype
   AND castcontext <> 'a';
