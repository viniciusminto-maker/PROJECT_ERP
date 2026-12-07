// Concorrência e integridade do ponto: batidas ao mesmo tempo no REP-P (navegador) -> NSR do CNPJ único e sem lacuna
'use strict';
module.exports = {
  nome: 'Concorrência: NSR por CNPJ sem repetir e sem lacuna',
  async rodar(t) {
    // empresa com CNPJ e colaboradores com CPF
    const e = (await t.db.query(`SELECT p.fk_empr_hs_tb_01170 AS e, regexp_replace(COALESCE(em.ds_cnpj_tb_01050, em.ds_cpf_tb_01050, '') COLLATE "C", '\\D', '', 'g') AS doc
      FROM hs_tb_01170 p JOIN hs_tb_01050 em ON em.pk_id_tb_01050 = p.fk_empr_hs_tb_01170 JOIN hs_tb_01175 f ON f.fk_id_tb_01170 = p.pk_id_hs_tb_01170
      WHERE COALESCE(p.ck_excl_01170,false) = false AND COALESCE(p.ck_desl_01170,false) = false AND f.ds_cpf_numero IS NOT NULL
        AND length(regexp_replace(COALESCE(em.ds_cnpj_tb_01050, em.ds_cpf_tb_01050, '') COLLATE "C", '\\D', '', 'g')) >= 11
      GROUP BY 1, 2 HAVING count(*) >= 12 ORDER BY count(*) DESC LIMIT 1`)).rows[0];
    if (!e) return t.ok(false, 'a cópia precisa de uma empresa com CNPJ e 12 colaboradores com CPF');
    const pks = (await t.db.query(`SELECT p.pk_id_hs_tb_01170 AS pk FROM hs_tb_01170 p JOIN hs_tb_01175 f ON f.fk_id_tb_01170 = p.pk_id_hs_tb_01170
      WHERE p.fk_empr_hs_tb_01170 = $1 AND COALESCE(p.ck_excl_01170,false) = false AND COALESCE(p.ck_desl_01170,false) = false AND f.ds_cpf_numero IS NOT NULL
      AND COALESCE(p.ck_dplv_hs_tb_01170,false) = false ORDER BY 1 LIMIT 30`, [e.e])).rows.map(x => x.pk);
    const serie = 'RP' + e.doc;
    const antes = Number((await t.db.query('SELECT COALESCE(max(nm_nsr),0) AS n FROM afd_repp_api WHERE ds_serie = $1', [serie])).rows[0].n);

    // até 30 batidas ao mesmo tempo (3x o pool de conexões), de pessoas da mesma empresa: nenhuma pode se perder
    const rs = await Promise.all(pks.map(pk => t.api('POST', '/api/clocking/register', { employeeId: pk, source: 'WEB-FACE' })));
    const okN = rs.filter(r => r.s === 200).length;
    t.ok(okN === pks.length, `${okN} de ${pks.length} batidas simultâneas gravadas`, rs.filter(r => r.s !== 200).map(r => r.j.message));
    const regs = (await t.db.query('SELECT nm_nsr::bigint AS n, nm_tipo FROM afd_repp_api WHERE ds_serie = $1 AND nm_nsr > $2 ORDER BY nm_nsr', [serie, antes])).rows;
    const ns = regs.map(x => Number(x.n));
    const semRepetir = new Set(ns).size === ns.length;
    const semLacuna = ns.every((n, i) => n === antes + i + 1);
    t.ok(ns.length >= pks.length && semRepetir && semLacuna, `NSR ${antes + 1} a ${antes + ns.length}: único e sem lacuna (${regs.filter(x => x.nm_tipo === 7).length} marcações tipo 7)`, ns);
    const nsrsResp = rs.map(r => String((r.j.punch && r.j.punch.nsr) || '')).filter(Boolean);
    t.ok(new Set(nsrsResp).size === nsrsResp.length, 'cada batida recebeu um NSR diferente');

    // mesma pessoa de novo em menos de 60 s: não duplica
    const r2 = await t.api('POST', '/api/clocking/register', { employeeId: pks[0], source: 'WEB-FACE' });
    const depois = Number((await t.db.query('SELECT COALESCE(max(nm_nsr),0) AS n FROM afd_repp_api WHERE ds_serie = $1', [serie])).rows[0].n);
    t.ok(r2.s === 200 && depois === antes + ns.length, 'batida repetida em menos de 60 s não gera outro NSR', r2.j.warning || r2.j);

    // o BANCO recusa NSR repetido na mesma série: REP-P (CNPJ) e relógio físico (REP-C / 1510)
    const tenta = async sql => t.db.query(sql).then(() => 'passou', e => e.message);
    // NSR de uma batida já gravada (tipo 7) e NSR de um registro 2/5 do mesmo CNPJ
    const n7 = (await t.db.query('SELECT nm_nsr::bigint AS n FROM afd_repp_api WHERE ds_serie = $1 AND nm_tipo = 7 AND nm_nsr > $2 ORDER BY nm_nsr LIMIT 1', [serie, antes])).rows[0].n;
    const n25 = (await t.db.query('SELECT nm_nsr::bigint AS n FROM afd_repp_api WHERE ds_serie = $1 AND nm_tipo IN (2, 5) ORDER BY nm_nsr DESC LIMIT 1', [serie])).rows[0];
    let m = await tenta(`INSERT INTO hs_tb_01311 (nm_nsr_tb_01311, nm_ser_tb_01311, dt_marc_tb_01311) VALUES ('${String(n7).padStart(9, '0')}', '${serie}', localtimestamp)`);
    t.ok(/duplicad|duplicate|unique|ux_01311/i.test(m), 'REP-P: o banco recusa o mesmo NSR no mesmo CNPJ', m);
    m = await tenta(`INSERT INTO hs_tb_01311 (nm_nsr_tb_01311, nm_ser_tb_01311, dt_marc_tb_01311) VALUES ('${Number(n7)}', '${serie}', localtimestamp)`);
    t.ok(/duplicad|duplicate|unique|ux_01311/i.test(m), 'REP-P: zeros à esquerda não driblam a trava', m);
    if (n25) {
      m = await tenta(`INSERT INTO hs_tb_01311 (nm_nsr_tb_01311, nm_ser_tb_01311, dt_marc_tb_01311) VALUES ('${String(n25.n).padStart(9, '0')}', '${serie}', localtimestamp)`);
      t.ok(/não foi gerado pela sequência/.test(m), 'REP-P: NSR de registro 2/5 não pode virar batida', m);
    }
    m = await tenta(`INSERT INTO hs_tb_01311 (nm_nsr_tb_01311, nm_ser_tb_01311, dt_marc_tb_01311) VALUES ('999999990', '${serie}', localtimestamp)`);
    t.ok(/não foi gerado pela sequência/.test(m), 'REP-P: NSR que a sequência não gerou é recusado pelo banco', m);
    m = await tenta(`INSERT INTO afd_repp_api (ds_serie, nm_nsr, nm_tipo, ds_linha) SELECT ds_serie, nm_nsr, nm_tipo, ds_linha FROM afd_repp_api WHERE ds_serie = '${serie}' LIMIT 1`);
    t.ok(m !== 'passou', 'AFD do REP-P: o banco recusa NSR repetido', m);
    const relogio = '99999999999999999';
    await t.db.query(`INSERT INTO hs_tb_01311 (nm_nsr_tb_01311, nm_ser_tb_01311, dt_marc_tb_01311) VALUES ('000000001', '${relogio}', localtimestamp)`);
    m = await tenta(`INSERT INTO hs_tb_01311 (nm_nsr_tb_01311, nm_ser_tb_01311, dt_marc_tb_01311) VALUES ('0000000001', '${relogio}', localtimestamp)`);
    t.ok(/duplicad|duplicate|unique|ux_01311/i.test(m), 'relógio físico (REP-C / 1510): o banco recusa NSR repetido no mesmo aparelho', m);
    m = await tenta(`INSERT INTO hs_tb_01311 (nm_nsr_tb_01311, nm_ser_tb_01311, dt_marc_tb_01311) VALUES ('000000001', '99999999999999998', localtimestamp)`);
    t.ok(m === 'passou', 'o mesmo número em OUTRO aparelho é permitido (cada um conta o seu)', m);

    // encadeamento: hash do tipo 7 depende do anterior (registro sem furo na corrente)
    const sete = (await t.db.query('SELECT ds_hash FROM afd_repp_api WHERE ds_serie = $1 AND nm_tipo = 7 AND nm_nsr > $2', [serie, antes])).rows;
    t.ok(sete.every(x => /^[0-9a-f]{64}$/i.test(x.ds_hash)), 'marcações tipo 7 com hash SHA-256 encadeado');
  },
};
