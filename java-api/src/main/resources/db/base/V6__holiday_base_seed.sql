-- ml-7 (17/11/2026): carga inicial da base de feriados estaduais e municipais (cad_feriados_base). Antes o
-- CalendarsService fazia esta carga na primeira consulta de cada base, só com a tabela vazia; aqui vale a mesma regra
-- (base que já tem linhas não recebe nada). Confira com a legislação estadual/municipal; a tela completa o resto.
DO $d$
BEGIN
    IF EXISTS (SELECT 1 FROM cad_feriados_base) THEN
        RETURN;
    END IF;
    INSERT INTO cad_feriados_base (tipo, uf, cidade, cidade_norm, mes_dia, descricao) VALUES
        ('E', 'AC', NULL, '', '01-23', 'DIA DO EVANGÉLICO'),
        ('E', 'AC', NULL, '', '06-15', 'ANIVERSÁRIO DO ACRE'),
        ('E', 'AC', NULL, '', '09-05', 'DIA DA AMAZÔNIA'),
        ('E', 'AC', NULL, '', '11-17', 'TRATADO DE PETRÓPOLIS'),
        ('E', 'AL', NULL, '', '06-24', 'SÃO JOÃO'),
        ('E', 'AL', NULL, '', '06-29', 'SÃO PEDRO'),
        ('E', 'AL', NULL, '', '09-16', 'EMANCIPAÇÃO POLÍTICA DE ALAGOAS'),
        ('E', 'AP', NULL, '', '03-19', 'SÃO JOSÉ'),
        ('E', 'AP', NULL, '', '09-13', 'CRIAÇÃO DO TERRITÓRIO DO AMAPÁ'),
        ('E', 'AM', NULL, '', '09-05', 'ELEVAÇÃO DO AMAZONAS A PROVÍNCIA'),
        ('E', 'BA', NULL, '', '07-02', 'INDEPENDÊNCIA DA BAHIA'),
        ('E', 'CE', NULL, '', '03-19', 'SÃO JOSÉ'),
        ('E', 'CE', NULL, '', '03-25', 'DATA MAGNA DO CEARÁ'),
        ('E', 'DF', NULL, '', '11-30', 'DIA DO EVANGÉLICO'),
        ('E', 'MA', NULL, '', '07-28', 'ADESÃO DO MARANHÃO À INDEPENDÊNCIA'),
        ('E', 'MS', NULL, '', '10-11', 'CRIAÇÃO DO ESTADO'),
        ('E', 'PA', NULL, '', '08-15', 'ADESÃO DO GRÃO-PARÁ À INDEPENDÊNCIA'),
        ('E', 'PB', NULL, '', '08-05', 'FUNDAÇÃO DO ESTADO'),
        ('E', 'PE', NULL, '', '03-06', 'REVOLUÇÃO PERNAMBUCANA'),
        ('E', 'PI', NULL, '', '10-19', 'DIA DO PIAUÍ'),
        ('E', 'PR', NULL, '', '12-19', 'EMANCIPAÇÃO POLÍTICA DO PARANÁ'),
        ('E', 'RJ', NULL, '', '04-23', 'SÃO JORGE'),
        ('E', 'RN', NULL, '', '10-03', 'MÁRTIRES DE CUNHAÚ E URUAÇU'),
        ('E', 'RO', NULL, '', '01-04', 'CRIAÇÃO DO ESTADO'),
        ('E', 'RO', NULL, '', '06-18', 'DIA DO EVANGÉLICO'),
        ('E', 'RR', NULL, '', '10-05', 'CRIAÇÃO DE RORAIMA'),
        ('E', 'RS', NULL, '', '09-20', 'REVOLUÇÃO FARROUPILHA'),
        ('E', 'SE', NULL, '', '07-08', 'EMANCIPAÇÃO POLÍTICA DE SERGIPE'),
        ('E', 'SP', NULL, '', '07-09', 'REV. CONSTITUC. 1932'),
        ('E', 'TO', NULL, '', '10-05', 'CRIAÇÃO DO ESTADO'),
        ('M', 'SP', 'SAO PAULO', 'SAO PAULO', '01-25', 'ANIVERSÁRIO DE SÃO PAULO'),
        ('M', 'RJ', 'RIO DE JANEIRO', 'RIO DE JANEIRO', '01-20', 'SÃO SEBASTIÃO'),
        ('M', 'MG', 'BELO HORIZONTE', 'BELO HORIZONTE', '08-15', 'ASSUNÇÃO DE NOSSA SENHORA'),
        ('M', 'MG', 'BELO HORIZONTE', 'BELO HORIZONTE', '12-08', 'IMACULADA CONCEIÇÃO'),
        ('M', 'PR', 'CURITIBA', 'CURITIBA', '09-08', 'NOSSA SENHORA DA LUZ'),
        ('M', 'RS', 'PORTO ALEGRE', 'PORTO ALEGRE', '02-02', 'NOSSA SENHORA DOS NAVEGANTES'),
        ('M', 'PE', 'RECIFE', 'RECIFE', '07-16', 'NOSSA SENHORA DO CARMO'),
        ('M', 'PE', 'RECIFE', 'RECIFE', '12-08', 'NOSSA SENHORA DA CONCEIÇÃO'),
        ('M', 'BA', 'SALVADOR', 'SALVADOR', '12-08', 'NOSSA SENHORA DA CONCEIÇÃO DA PRAIA'),
        ('M', 'CE', 'FORTALEZA', 'FORTALEZA', '08-15', 'NOSSA SENHORA DA ASSUNÇÃO'),
        ('M', 'GO', 'GOIANIA', 'GOIANIA', '10-24', 'ANIVERSÁRIO DE GOIÂNIA'),
        ('M', 'AM', 'MANAUS', 'MANAUS', '10-24', 'ANIVERSÁRIO DE MANAUS'),
        ('M', 'SC', 'FLORIANOPOLIS', 'FLORIANOPOLIS', '03-23', 'ANIVERSÁRIO DE FLORIANÓPOLIS'),
        ('M', 'ES', 'VITORIA', 'VITORIA', '09-08', 'ANIVERSÁRIO DE VITÓRIA'),
        ('M', 'RN', 'NATAL', 'NATAL', '01-06', 'SANTOS REIS'),
        ('M', 'RN', 'NATAL', 'NATAL', '11-21', 'NOSSA SENHORA DA APRESENTAÇÃO'),
        ('M', 'MA', 'SAO LUIS', 'SAO LUIS', '09-08', 'ANIVERSÁRIO DE SÃO LUÍS'),
        ('M', 'PI', 'TERESINA', 'TERESINA', '08-16', 'ANIVERSÁRIO DE TERESINA'),
        ('M', 'SE', 'ARACAJU', 'ARACAJU', '03-17', 'ANIVERSÁRIO DE ARACAJU'),
        ('M', 'MT', 'CUIABA', 'CUIABA', '04-08', 'ANIVERSÁRIO DE CUIABÁ'),
        ('M', 'MS', 'CAMPO GRANDE', 'CAMPO GRANDE', '08-26', 'ANIVERSÁRIO DE CAMPO GRANDE'),
        ('M', 'SP', 'MONTE ALTO', 'MONTE ALTO', '05-15', 'ANIVERSÁRIO DA CIDADE'),
        ('M', 'SP', 'MONTE ALTO', 'MONTE ALTO', '08-06', 'SENHOR BOM JESUS')
    ON CONFLICT DO NOTHING;
END $d$;
