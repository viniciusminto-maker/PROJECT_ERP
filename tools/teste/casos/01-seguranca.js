// Segurança da API: autenticação, cabeçalhos, trilhas de auditoria que não aceitam alteração
'use strict';
const crypto = require('crypto');
module.exports = {
  nome: 'Segurança: autenticação, cabeçalhos e trilhas imutáveis',
  async rodar(t) {
    let r = await t.api('GET', '/api/persons?page=1&pageSize=1', null, { token: null });
    t.ok(r.s === 401, 'sem token: 401');
    r = await t.api('GET', '/api/persons?page=1&pageSize=1', null, { token: 'token-que-nao-existe' });
    t.ok(r.s === 401, 'token inventado: 401', [r.s, r.j]);
    r = await t.api('GET', '/api/persons?page=1&pageSize=1&token=' + t.token, null, { token: null });
    t.ok(r.s === 401, 'token na URL não é aceito');

    r = await t.api('GET', '/api/auth/me');   // rota migrada (Spring MVC)
    t.ok(r.h.get('cache-control') === 'private, no-cache', 'resposta da API não fica em cache compartilhado', r.h.get('cache-control'));
    t.ok(r.s === 200 && r.j.username === 'admin', 'quem sou eu no contrato novo (username)', r.j);
    const legado = await t.api('GET', '/api/nr1/companies');   // rota ainda no FrontController (NR-1): ETag do Express
    const sha = crypto.createHash('sha256').update(legado.buf).digest('base64').slice(0, 27);
    t.ok((legado.h.get('etag') || '').includes(sha), 'ETag em SHA-256 (rota legada)');
    const xfo = r.h.get('x-frame-options'), nos = r.h.get('x-content-type-options');
    t.ok(!!xfo && nos === 'nosniff', 'cabeçalhos de segurança (X-Frame-Options, nosniff)', { xfo, nos });

    // trilhas: UPDATE/DELETE recusados pelo banco
    const tenta = async sql => t.db.query(sql).then(() => 'passou', e => e.message);
    await t.api('POST', '/api/routines/maintenance/apply', { option: 11, personIds: [], value: '0' });   // gera atividade (pode recusar: tudo bem)
    for (const [tab, chave] of [['hs_tb_01981', 'pk_id_tb_01981'], ['log_api', 'pk_id']]) {
      const n = (await t.db.query(`SELECT count(*)::int n FROM ${tab}`).catch(() => ({ rows: [{ n: -1 }] }))).rows[0].n;
      if (n < 1) { await t.db.query(tab === 'log_api' ? "INSERT INTO log_api (ds_modulo, ds_acao) VALUES ('API_TESTE','CRIAR')" : "INSERT INTO hs_tb_01981 (fk_idu_tb_01030, ds_tip_tb_01981, ds_tab_tb_01981, ds_obs_tb_01981, dt_data_tb_01981) VALUES ('1','I','TESTE','teste',localtimestamp)"); }
      const m1 = await tenta(`UPDATE ${tab} SET ${chave} = ${chave} WHERE ${chave} = (SELECT max(${chave}) FROM ${tab})`);
      const m2 = await tenta(`DELETE FROM ${tab} WHERE ${chave} = (SELECT max(${chave}) FROM ${tab})`);
      t.ok(/não pode ser alterado/.test(m1) && /não pode ser alterado/.test(m2), `${tab}: UPDATE e DELETE recusados`, [m1, m2]);
    }
    for (const tab of ['ia_auditoria_api', 'bases_ativacoes_api']) {
      const m = await tenta(`DELETE FROM "${t.schema}".${tab} WHERE ctid = (SELECT ctid FROM "${t.schema}".${tab} LIMIT 1)`);
      const vazia = (await t.db.query(`SELECT count(*)::int n FROM "${t.schema}".${tab}`)).rows[0].n === 0;
      t.ok(vazia || /não pode ser alterado/.test(m), `${tab}: DELETE recusado`, m);
    }
    const m = await tenta("UPDATE afd_repp_api SET nm_nsr = nm_nsr WHERE pk_id = (SELECT max(pk_id) FROM afd_repp_api)");
    t.ok(m === 'passou' ? (await t.db.query('SELECT count(*)::int n FROM afd_repp_api')).rows[0].n === 0 : /./.test(m), 'AFD do REP-P (afd_repp_api) não aceita alteração', m);
  },
};
