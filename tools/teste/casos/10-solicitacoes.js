// Pedidos do colaborador pelo app (Espelho) -> aprovação no site; e as rotas do app com o token do APARELHO (não do admin)
'use strict';
module.exports = {
  nome: 'Solicitações do app (marcação, abono, atestado) e rotas do aparelho',
  async rodar(t) {
    let r = await t.api('POST', '/api/devices', { name: 'Celular teste solicitações', tenant: 'acme' });
    const dev = 'Device ' + r.j.qr.deviceToken;
    const ps = (await t.db.query(`SELECT p.pk_id_hs_tb_01170 AS pk FROM hs_tb_01170 p JOIN hs_tb_01175 f ON f.fk_id_tb_01170 = p.pk_id_hs_tb_01170
      JOIN hs_tb_01050 em ON em.pk_id_tb_01050 = p.fk_empr_hs_tb_01170
      WHERE COALESCE(p.ck_excl_01170,false) = false AND COALESCE(p.ck_desl_01170,false) = false AND COALESCE(p.ck_dplv_hs_tb_01170,false) = false
        AND length(regexp_replace(COALESCE(f.ds_cpf_numero,'') COLLATE "C", '\\D', '', 'g')) = 11
        AND length(regexp_replace(COALESCE(em.ds_cnpj_tb_01050, em.ds_cpf_tb_01050, '') COLLATE "C", '\\D', '', 'g')) >= 11
      ORDER BY p.pk_id_hs_tb_01170 LIMIT 2 OFFSET 3`)).rows.map(x => x.pk);
    if (ps.length < 2) return t.ok(false, 'a cópia precisa de colaboradores com CPF em empresa com CNPJ');
    const [pk, outro] = ps;
    // como o app 2.4: token do aparelho + credencial do colaborador (exigida desde 05/11/2026)
    const D = await t.colaborador(dev, pk);
    r = await t.api('GET', `/api/app/solicitations?employeeId=${pk}`, null, { token: dev });
    t.ok(r.s === 403 && r.j.code === 'EMPLOYEE_CREDENTIAL', 'sem a credencial do colaborador o aparelho não lê os pedidos (padrão: exigir)', r.s);

    // comprovante pelo aparelho (antes faltava a rota na lista do dispositivo)
    r = await t.api('POST', '/api/clocking/register', { employeeId: pk, source: 'WEB-FACE' });
    const c = r.j.receipt;
    if (c) {
      // o aparelho mostra o código (hash) do registro que o servidor entregou a ele na batida (revisão de 04/11/2026)
      const p = await t.api('GET', `/api/app/receipt?employeeId=${pk}&nsr=${c.nsr}&serial=${c.serial}&hash=${encodeURIComponent(c.hash || '')}`, null, D);
      t.ok(p.s === 200 && !!p.j.pdfBase64, 'comprovante em PDF pelo token do aparelho (com o código do registro)', p.s + ' ' + (p.j.message || ''));
      if (c.hash) {
        const semCod = await t.api('GET', `/api/app/receipt?employeeId=${pk}&nsr=${c.nsr}&serial=${c.serial}`, null, D);
        t.ok(semCod.s === 404, 'aparelho sem o código do registro não baixa o comprovante (NSR em sequência não basta)', semCod.s);
      }
    } else t.ok(false, 'batida sem comprovante para testar pelo aparelho', r.j);

    const d = new Date(Date.now() - 864e5), ontem = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
    // marcação esquecida: pede pelo app
    r = await t.api('POST', '/api/app/solicitations', { employeeId: pk, type: 'MISSING_PUNCH', day: ontem, hours: ['12:34'], reason: 'esqueci na volta do almoço' }, D);
    t.ok(r.s === 200 && r.j.id, 'app pede inclusão de marcação', r.j);
    const idMarc = r.j.id;
    r = await t.api('POST', '/api/app/solicitations', { employeeId: pk, type: 'MISSING_PUNCH', day: ontem, hours: ['12:34'], reason: 'de novo' }, D);
    t.ok(r.s === 409 && r.j.code === 'DUPLICATED', 'pedido igual pendente não duplica', r.j.message);
    r = await t.api('POST', '/api/app/solicitations', { employeeId: pk, type: 'MISSING_PUNCH', day: '2099-01-01', hours: ['08:00'], reason: 'futuro' }, D);
    t.ok(r.s === 422, 'marcação em dia futuro é recusada', r.j.message);

    // atestado: sem foto não vai; com foto vai e o site mostra a foto
    r = await t.api('POST', '/api/app/solicitations', { employeeId: pk, type: 'MEDICAL_CERTIFICATE', day: ontem, reason: 'consulta médica' }, D);
    t.ok(r.s === 422 && /foto/i.test(r.j.message || ''), 'atestado sem foto é recusado', r.j.message);
    const jpg = 'data:image/jpeg;base64,' + Buffer.from([0xFF, 0xD8, 0xFF, 0xE0, 0, 16, 0x4A, 0x46, 0x49, 0x46, 0, 1, 1, 0, 0, 1, 0, 1, 0, 0, 0xFF, 0xD9]).toString('base64');
    r = await t.api('POST', '/api/app/solicitations', { employeeId: pk, type: 'MEDICAL_CERTIFICATE', day: ontem, until: ontem, reason: 'consulta médica', photo: jpg }, D);
    t.ok(r.s === 200, 'atestado com foto enviado', r.j);
    const idAt = r.j.id;

    // site: lista pendentes e mostra a foto
    r = await t.api('GET', '/api/solicitations?status=PENDING');
    t.ok(r.s === 200 && r.j.items.some(x => x.id === idMarc) && r.j.items.some(x => x.id === idAt && x.hasPhoto), 'site lista os pedidos pendentes', r.j.pending);
    r = await t.api('GET', `/api/solicitations/${idAt}/photo`);
    t.ok(r.s === 200, 'site abre a foto do atestado', r.s);

    // aprovar sem justificativa: o tratamento recusa e o pedido VOLTA para pendente
    r = await t.api('POST', `/api/solicitations/${idMarc}/approve`, {});
    let st = (await t.db.query('SELECT ds_status FROM solicitacoes_api WHERE pk_id = $1', [idMarc])).rows[0].ds_status;
    t.ok(r.s === 422 && st === 'PENDENTE', 'sem justificativa não aprova e o pedido continua pendente', [r.s, r.j.message, st]);
    // aprovar com a justificativa: inclui a batida pelo tratamento
    const op = (await t.api('GET', '/api/timesheet/options')).j;
    const mot = (op.punchReasons || [])[0];
    if (mot) {
      r = await t.api('POST', `/api/solicitations/${idMarc}/approve`, { justificationId: mot.id });
      st = (await t.db.query('SELECT ds_status FROM solicitacoes_api WHERE pk_id = $1', [idMarc])).rows[0].ds_status;
      const bat = (await t.db.query(`SELECT count(*)::int AS n FROM hs_tb_01310 WHERE fk_func_01170 = $1 AND dt_dtm_01310 = $2::date + time '12:34'
        AND st_tip_01310 COLLATE "C" NOT IN ('O','D','X')`, [pk, ontem])).rows[0].n;
      t.ok(r.s === 200 && st === 'APROVADA' && bat >= 1, 'aprovar inclui a batida pelo tratamento', [r.s, r.j.message, st, bat]);
      r = await t.api('POST', `/api/solicitations/${idMarc}/approve`, { justificationId: mot.id });
      t.ok(r.s === 409 || r.s === 422, 'pedido já aprovado não aplica de novo', r.j.message);
    } else t.ok(false, 'a cópia não tem motivo de marcação (hs_tb_01210)');

    // recusar: precisa do motivo; o colaborador vê a resposta no app
    r = await t.api('POST', `/api/solicitations/${idAt}/reject`, { answer: '' });
    t.ok(r.s === 422, 'recusar sem motivo não vai', r.j.message);
    r = await t.api('POST', `/api/solicitations/${idAt}/reject`, { answer: 'atestado ilegível, mande outra foto' });
    const app = await t.api('GET', `/api/app/solicitations?employeeId=${pk}`, null, D);
    const visto = (Array.isArray(app.j) ? app.j : []).find(x => x.id === idAt);
    t.ok(r.s === 200 && visto && visto.status === 'REJECTED' && /ilegível/.test(visto.answer), 'recusa com motivo aparece no app', visto);

    // abono com o evento do dia escolhido no app: vai gravado e o site já recebe preenchido
    const ev = (await t.db.query('SELECT pk_id_01100 AS id, cd_cod_01100 AS c FROM hs_tb_01100 ORDER BY pk_id_01100 LIMIT 1')).rows[0];
    r = await t.api('POST', '/api/app/solicitations', { employeeId: pk, type: 'ALLOWANCE', day: ontem, reason: 'fui ao banco', eventId: 99999999 }, D);
    t.ok(r.s === 422, 'evento que não existe é recusado', r.j.message);
    r = await t.api('POST', '/api/app/solicitations', { employeeId: pk, type: 'ALLOWANCE', day: ontem, reason: 'fui ao banco a pedido do gerente', eventId: ev.id }, D);
    const idAb = r.j.id;
    r = await t.api('GET', '/api/solicitations?status=PENDING');
    const noSite = r.j.items.find(x => x.id === idAb);
    t.ok(noSite && Number(noSite.sourceEventId) === Number(ev.id) && String(noSite.sourceEventDescription).startsWith(String(ev.c)), 'evento escolhido no app chega ao site', noSite);
    const lista = (await t.api('GET', `/api/app/solicitations?employeeId=${pk}`, null, D)).j;
    const noApp = (Array.isArray(lista) ? lista : []).find(x => x.id === idAb);
    t.ok(noApp && noApp.sourceEventDescription, 'app mostra o evento do pedido', noApp);
    r = await t.api('POST', `/api/app/solicitations/${idAb}/cancel`, { employeeId: outro }, D);
    t.ok(r.s === 403, 'não cancela pedido de outra pessoa (a credencial não cobre o outro)', [r.s, r.j.message]);
    r = await t.api('POST', `/api/app/solicitations/${idAb}/cancel`, { employeeId: pk }, D);
    t.ok(r.s === 200, 'colaborador cancela o próprio pedido pendente', r.j);
    r = await t.api('GET', '/api/solicitations', null, { token: dev });
    t.ok(r.s === 403, 'aparelho não acessa a fila do RH', r.s);
  },
};
