// Comprovante de Registro de Ponto do Trabalhador (Portaria 671, art. 79/80): itens na resposta da batida e PDF só da própria pessoa
'use strict';
module.exports = {
  nome: 'Comprovante do REP-P (art. 79)',
  async rodar(t) {
    const ps = (await t.db.query(`SELECT p.pk_id_hs_tb_01170 AS pk, regexp_replace(f.ds_cpf_numero COLLATE "C", '\\D', '', 'g') AS cpf
      FROM hs_tb_01170 p JOIN hs_tb_01175 f ON f.fk_id_tb_01170 = p.pk_id_hs_tb_01170 JOIN hs_tb_01050 em ON em.pk_id_tb_01050 = p.fk_empr_hs_tb_01170
      WHERE COALESCE(p.ck_excl_01170,false) = false AND COALESCE(p.ck_desl_01170,false) = false AND COALESCE(p.ck_dplv_hs_tb_01170,false) = false
        AND length(regexp_replace(COALESCE(f.ds_cpf_numero,'') COLLATE "C", '\\D', '', 'g')) = 11
        AND length(regexp_replace(COALESCE(em.ds_cnpj_tb_01050, em.ds_cpf_tb_01050, '') COLLATE "C", '\\D', '', 'g')) >= 11
      ORDER BY p.pk_id_hs_tb_01170 DESC LIMIT 2`)).rows;
    if (ps.length < 2) return t.ok(false, 'a cópia precisa de 2 colaboradores com CPF em empresa com CNPJ');
    // 1ª batida (outra pessoa): cria as tabelas do AFD do REP-P se a base ainda não tinha
    await t.api('POST', '/api/clocking/register', { employeeId: ps[1].pk, source: 'WEB-FACE' });
    await t.db.query(`INSERT INTO afd_config_api (pk_id, nm_inpi, ds_local) VALUES (1, 'BR512026000001', 'Rua de Teste, 100 - Centro')
      ON CONFLICT (pk_id) DO UPDATE SET nm_inpi = EXCLUDED.nm_inpi, ds_local = EXCLUDED.ds_local`).catch(() => {});

    const r = await t.api('POST', '/api/clocking/register', { employeeId: ps[0].pk, source: 'WEB-FACE' });
    const c = r.j.receipt;
    t.ok(r.s === 200 && !!c, 'a batida responde com o comprovante', r.j);
    if (!c) return;
    t.ok(c.title === 'Comprovante de Registro de Ponto do Trabalhador', 'I: título');
    t.ok(/^\d{9}$/.test(c.nsr), 'II: NSR com 9 dígitos', c.nsr);
    t.ok(!!c.employer.name && /\d/.test(c.employer.doc), 'III: empregador com nome e CNPJ/CPF', c.employer);
    t.ok(c.location === 'Rua de Teste, 100 - Centro', 'IV: local da prestação do serviço', c.location);
    t.ok(!!c.worker.name && c.worker.doc.replace(/\D/g, '') === ps[0].cpf, 'V: trabalhador com nome e CPF', c.worker);
    t.ok(/^\d{2}\/\d{2}\/\d{4} \d{2}:\d{2}:\d{2}$/.test(c.punchTime), 'VI: data e hora da marcação', c.punchTime);
    t.ok(c.inpi === 'BR512026000001'.replace(/\D/g, ''), 'VII: registro no INPI', c.inpi);
    const h = (await t.db.query('SELECT ds_hash FROM afd_repp_api WHERE ds_serie = $1 AND nm_nsr = $2 AND nm_tipo = 7', [c.serial, Number(c.nsr)])).rows[0];
    t.ok(h && h.ds_hash.trim() === c.hash, 'VIII: hash SHA-256 é o da marcação no AFD', c.hash);

    const p = await t.api('GET', `/api/app/receipt?employeeId=${ps[0].pk}&nsr=${c.nsr}`);
    t.ok(p.s === 200 && Buffer.from(p.j.pdfBase64 || '', 'base64').subarray(0, 5).toString() === '%PDF-', 'PDF do comprovante', p.s);
    const outro = await t.api('GET', `/api/app/receipt?employeeId=${ps[1].pk}&nsr=${c.nsr}&serial=${c.serial}`);
    t.ok(outro.s === 404, 'comprovante de outra pessoa é recusado', outro.s);
  },
};
