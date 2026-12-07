-- ml-7 (PE-16): valores iniciais do EPI que o PpeService.ensure / PpeDAO.ensureSchema gravava na primeira requisição de
-- cada base. Mesmas regras de antes: o almoxarifado 1 e a linha de parâmetros só entram se não existem; os motivos de
-- entrega/devolução/perda só entram com a tabela vazia; os de descarte (tipo 3) entram se faltar algum código.
-- Os textos padrão do termo ficam como DEFAULT das colunas: salvar um texto vazio volta ao padrão (UPDATE ... = DEFAULT).

INSERT INTO epi_almox_api (codigo, descricao) VALUES ('1', 'ALMOXARIFADO CENTRAL') ON CONFLICT DO NOTHING;

ALTER TABLE epi_param_api ALTER COLUMN texto_entrega SET DEFAULT 'Declaro que recebi de {EMPRESA} os equipamentos e materiais relacionados abaixo, em perfeito estado de conservação e funcionamento, necessários ao exercício das minhas atividades, e que fui orientado(a) e treinado(a) sobre o uso adequado, a guarda e a conservação, conforme a NR-06. Comprometo-me a usá-los apenas para a finalidade a que se destinam, a responsabilizar-me pela guarda e conservação, a comunicar qualquer alteração que os torne impróprios para uso e a devolvê-los quando solicitado ou no meu desligamento.';
ALTER TABLE epi_param_api ALTER COLUMN texto_devolucao SET DEFAULT 'Declaro que devolvi a {EMPRESA} os equipamentos e materiais relacionados abaixo, nas quantidades e pelos motivos indicados.';
ALTER TABLE epi_param_api ALTER COLUMN texto_transporte SET DEFAULT 'Declaro que retirei de {ORIGEM} os materiais relacionados abaixo para transporte até {DESTINO}, responsabilizando-me pela guarda e integridade durante o transporte e pela entrega no destino.';
ALTER TABLE epi_param_api ALTER COLUMN texto_descarte SET DEFAULT 'Declaro que os materiais relacionados abaixo foram retirados do estoque de {ORIGEM} e DESCARTADOS pelos motivos indicados, por não estarem mais em condições de uso, seguindo as orientações de segurança e de destinação de resíduos de {EMPRESA}.';

INSERT INTO epi_param_api (id) VALUES (true) ON CONFLICT DO NOTHING;

-- texto vazio ou nunca gravado (o texto de descarte não entrava no ensure): o padrão, como a API fazia na hora de usar
UPDATE epi_param_api SET texto_entrega = DEFAULT WHERE texto_entrega IS NULL OR texto_entrega = '';
UPDATE epi_param_api SET texto_devolucao = DEFAULT WHERE texto_devolucao IS NULL OR texto_devolucao = '';
UPDATE epi_param_api SET texto_transporte = DEFAULT WHERE texto_transporte IS NULL OR texto_transporte = '';
UPDATE epi_param_api SET texto_descarte = DEFAULT WHERE texto_descarte IS NULL OR texto_descarte = '';

-- tipo: 0 = entrega, 1 = devolução, 2 = perda (como no PontoFace)
INSERT INTO epi_motivo_api (codigo, descricao, tipo, volta_estoque)
SELECT v.codigo, v.descricao, v.tipo, v.volta_estoque
FROM (VALUES
    ('E01', 'ADMISSÃO', 0, true),
    ('E02', 'TROCA PERIÓDICA / SUBSTITUIÇÃO', 0, true),
    ('E03', 'MUDANÇA DE FUNÇÃO', 0, true),
    ('E04', 'RETORNO AO TRABALHO', 0, true),
    ('E05', 'DANO / DESGASTE', 0, true),
    ('E06', 'ENTREGA ANUAL DE UNIFORMES', 0, true),
    ('D01', 'DEVOLUÇÃO EM BOM ESTADO', 1, true),
    ('D02', 'MATERIAL INCORRETO', 1, true),
    ('D03', 'DESLIGAMENTO', 1, true),
    ('D04', 'DESGASTE / FIM DA VIDA ÚTIL (descarte)', 1, false),
    ('P01', 'PERDA / EXTRAVIO', 2, false)
) AS v (codigo, descricao, tipo, volta_estoque)
WHERE NOT EXISTS (SELECT 1 FROM epi_motivo_api)
ON CONFLICT DO NOTHING;

-- tipo 3 = descarte do estoque do almoxarifado (sai do estoque com termo)
INSERT INTO epi_motivo_api (codigo, descricao, tipo, volta_estoque) VALUES
    ('X01', 'CA VENCIDO', 3, false),
    ('X02', 'DANIFICADO / SEM CONDIÇÃO DE USO', 3, false),
    ('X03', 'CONTAMINADO', 3, false),
    ('X04', 'VALIDADE DO PRODUTO VENCIDA', 3, false),
    ('X05', 'FIM DA VIDA ÚTIL', 3, false)
ON CONFLICT DO NOTHING;
