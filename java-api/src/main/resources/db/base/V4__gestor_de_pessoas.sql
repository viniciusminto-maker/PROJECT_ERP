-- PE-13: gestor de pessoas. Colaborador marcado em Cadastros › Pessoas (bloco Trabalho) que altera pessoas pelo app
-- (cadastra, troca ou remove a foto/rosto) autenticado pelo PRÓPRIO rosto, conferido no servidor — sem a senha do site.
-- Mesmo formato do gestor de materiais (epi_gestor_api). IF NOT EXISTS: nas bases em que a tabela já existe, só confere.
CREATE TABLE IF NOT EXISTS pessoas_gestor_api (
    pk     int PRIMARY KEY,
    desde  timestamptz NOT NULL DEFAULT now(),
    por    text
);
