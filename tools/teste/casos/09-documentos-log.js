// Documentos: excluir pelo site só sem assinatura (assinada = prova, só arquiva) e toda operação no log do sistema (hs_tb_01981) com pesquisa
'use strict';
module.exports = {
  nome: 'Documentos (excluir) e log do sistema',
  async rodar(t) {
    await t.api('GET', '/api/documents');   // as tabelas vêm da migração (db/base/V5); confere que a rota responde
    const pes = (await t.db.query('SELECT pk_id_hs_tb_01170 AS pk FROM hs_tb_01170 WHERE COALESCE(ck_excl_01170,false) = false ORDER BY 1 LIMIT 1')).rows[0];
    const novo = async (titulo) => (await t.db.query(`INSERT INTO doc_documentos_api (ds_titulo, ds_tipo, ds_html) VALUES ($1, 'html', '<p>teste</p>') RETURNING pk_id`, [titulo])).rows[0].pk_id;

    // sem assinatura: exclui
    const livre = await novo('Teste automatizado — excluir');
    await t.db.query(`INSERT INTO doc_assinaturas_api (fk_doc, fk_pessoa) VALUES ($1, $2)`, [livre, pes.pk]);
    let r = await t.api('POST', `/api/documents/${livre}/delete`, { title: 'Teste automatizado — excluir' });
    const sobrou = (await t.db.query('SELECT count(*)::int AS n FROM doc_documentos_api WHERE pk_id = $1', [livre])).rows[0].n;
    t.ok(r.s === 200 && sobrou === 0, 'documento sem assinatura é excluído pelo site', r.j);

    // com assinatura: recusa e o documento fica
    const assinado = await novo('Teste automatizado — assinado');
    await t.db.query(`INSERT INTO doc_assinaturas_api (fk_doc, fk_pessoa, ds_status, dt_assinado) VALUES ($1, $2, 'assinado', now())`, [assinado, pes.pk]);
    r = await t.api('POST', `/api/documents/${assinado}/delete`, {});
    const ficou = (await t.db.query('SELECT count(*)::int AS n FROM doc_documentos_api WHERE pk_id = $1', [assinado])).rows[0].n;
    // ml-7: regra de negócio responde 422 { status, message, code: BUSINESS_RULE } (antes 409 { ok:false, error })
    t.ok(r.s === 422 && r.j.code === 'BUSINESS_RULE' && ficou === 1, 'documento assinado não é excluído (as assinaturas são prova)', r.j.message);

    // a exclusão entrou no log do sistema, e a pesquisa por campo acha
    let achou = null;
    for (let i = 0; i < 20 && !achou; i++) {   // o log é gravado em segundo plano
      await t.esperar(300);
      // log do sistema no contrato novo (docs/contrato/log.md)
      const l = await t.api('GET', `/api/log/system?table=API_DOCUMENTOS&observation=${encodeURIComponent('/api/documents/' + livre + '/delete')}&type=D`);
      achou = l.s === 200 && l.j.items.length ? l.j.items[0] : null;
    }
    t.ok(!!achou && /\[API_DOCUMENTOS\] EXCLUIR/.test(achou.observation) && !!achou.login, 'exclusão no log do sistema (tipo, tabela, observação, login)', achou);
    const porLogin = await t.api('GET', `/api/log/system?login=${encodeURIComponent(achou ? achou.login : 'x')}&id=${achou ? achou.id : 0}`);
    t.ok(porLogin.s === 200 && porLogin.j.items.length === 1, 'pesquisa pelo login e pelo número', porLogin.j.total);
    const csv = await t.api('GET', '/api/log/system/csv?table=API_DOCUMENTOS');
    t.ok(csv.s === 200, 'exporta o log do sistema em CSV', csv.s);
  },
};
