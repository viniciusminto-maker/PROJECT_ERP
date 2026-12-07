// EPI (relatórios e exportação do estoque), fiscal (AFD do REP-P e relógios) e feriados (a API só sugere)
'use strict';
module.exports = {
  nome: 'EPI, fiscal e feriados',
  async rodar(t) {
    // ml-7: EPI no contrato novo (docs/contrato/ppe.md): report/{type} panel|stock|movements, format, scope, warehouses
    for (const [qs, nome, magia] of [['panel?format=xlsx', 'painel .xlsx', 'PK'], ['stock?format=pdf', 'estoque .pdf', '%PDF'], ['movements?format=xlsx', 'movimentos .xlsx', 'PK'],
      ['stock?scope=all&format=xlsx', 'estoque completo com valores', 'PK']]) {
      const r = await t.api('GET', '/api/ppe/report/' + qs);
      t.ok(r.s === 200 && r.buf.subarray(0, magia.length).toString() === magia, `EPI ${nome}`, r.s);
    }
    const almox = (await t.db.query('SELECT codigo FROM epi_almox_api ORDER BY codigo').catch(() => ({ rows: [] }))).rows.map(x => x.codigo);
    if (almox.length) {
      let r = await t.api('GET', `/api/ppe/report/stock?scope=selected&warehouses=${almox.join(',')}&format=xlsx`);
      t.ok(r.s === 200, 'estoque dos almoxarifados selecionados');
      r = await t.api('GET', '/api/ppe/report/stock?scope=selected&format=xlsx');
      t.ok(r.s === 422 && r.j.code === 'BUSINESS_RULE' && /almoxarifado/.test(r.j.message), 'selecionados sem almoxarifado é recusado (422)', r.j);
    }
    t.ok((await t.api('GET', '/api/ppe/report/estoque')).s === 404, 'tipo de relatório antigo (em português) não existe mais');
    t.ok((await t.api('POST', '/api/ppe/caRegistry/update')).s === 404, 'base de CA não tem atualização manual (só a diária)');

    // fiscal
    let r = await t.api('GET', '/api/fiscal/reps');
    t.ok(r.s === 200 && Array.isArray(r.j.items), `lista de REPs (${(r.j.items || []).filter(x => x.type === 'repp').length} REP-P por CNPJ)`);
    const rp = (r.j.items || []).find(x => x.type === 'repp' && x.records > 0);
    if (rp) {
      r = await t.api('POST', '/api/fiscal/afd', { companyId: rp.companyId, serial: rp.serial });
      const linhas = (r.j.content || '').split('\r\n').filter(Boolean);
      const nsrs = linhas.slice(1).map(l => l.slice(0, 9)).filter(n => /^\d{9}$/.test(n) && n !== '999999999').map(Number);
      t.ok(r.s === 200 && linhas[0].slice(9, 10) === '1' && nsrs.every((n, i) => n === i + 1), `AFD do REP-P: cabeçalho e NSR 1..${nsrs.length} sem lacuna`, nsrs.slice(0, 5));
      // arquivo gravado em ISO-8859-1: 1 byte por caractere (largura fixa dos registros) e igual ao texto
      const bytes = Buffer.from(r.j.fileBase64 || '', 'base64');
      t.ok(bytes.length === r.j.content.length && bytes.toString('latin1') === r.j.content, 'AFD em ISO-8859-1 (bytes que a assinatura cobre)', [bytes.length, r.j.content.length]);
    }
    r = await t.api('POST', '/api/fiscal/aej', { companyId: rp ? rp.companyId : 1, start: '2026-10-01', end: '2026-10-15' });
    t.ok(r.s === 200 || r.s === 422, 'AEJ responde', r.j.message);

    // feriados: sugestões não mudam nenhum calendário
    const antes = (await t.db.query('SELECT count(*)::int n FROM hs_tb_01131')).rows[0].n;
    const cid = (await t.db.query('SELECT pk_id_tb_01020 AS id FROM hs_tb_01020 LIMIT 1')).rows[0];
    // ml-7: calendários no contrato novo (docs/contrato/calendars.md): cityId/carnival e campos em inglês
    r = await t.api('GET', `/api/registrations/calendars/suggestions${cid ? '?cityId=' + cid.id + '&' : '?'}carnival=false`);
    t.ok(r.s === 200 && (r.j.items || []).length >= 9, `sugestões de feriados (${(r.j.items || []).length})`, r.j);
    t.ok(!(r.j.items || []).some(x => /^CARNAVAL/.test(x.description)), 'sem Carnaval quando não pedido');
    t.ok((await t.db.query('SELECT count(*)::int n FROM hs_tb_01131')).rows[0].n === antes, 'nenhum calendário mudou sozinho');

    // calendário: criar, ler, salvar, erros no formato { status, message, code }
    const nome = 'TESTE ML7 ' + Date.now().toString(36).toUpperCase();
    r = await t.api('POST', '/api/registrations/calendars', { description: nome, holidays: [
      { date: '2026-12-25', description: 'Natal', repeatsYearly: true }, { date: '2026-04-03', description: 'Sexta-feira Santa', repeatsYearly: false }] });
    t.ok(r.s === 201 && r.j.id > 0 && r.j.code > 0 && /2 feriado/.test(r.j.message), 'calendário criado (201, id e código)', r.j);
    const idCal = r.j.id;
    r = await t.api('GET', '/api/registrations/calendars/' + idCal);
    t.ok(r.s === 200 && r.j.calendar.description === nome && r.j.holidays.length === 2 && r.j.holidays[0].date === '2000-12-25'
      && r.j.holidays[1].movable === true, 'calendário lido com os feriados (anual primeiro, móvel marcado)', r.j);
    r = await t.api('GET', '/api/registrations/calendars');
    t.ok(r.s === 200 && Array.isArray(r.j) && r.j.some(c => c.id === idCal && c.holidayCount === 2), 'lista de calendários', r.j);
    r = await t.api('PUT', '/api/registrations/calendars/' + idCal, { description: nome, holidays: [{ date: '2026-02-16', description: 'Carnaval', repeatsYearly: true }] });
    t.ok(r.s === 422 && r.j.status === 422 && /feriado móvel/.test(r.j.message), 'feriado móvel como anual: 422 com a mensagem', r.j);
    r = await t.api('PUT', '/api/registrations/calendars/' + idCal, { description: nome, holidays: [] });
    t.ok(r.s === 200 && /0 feriado/.test(r.j.message), 'calendário salvo', r.j);
    r = await t.api('GET', '/api/registrations/calendars/999999999');
    t.ok(r.s === 404 && r.j.code === 'NOT_FOUND', 'calendário inexistente: 404', r.j);
    r = await t.api('POST', '/api/registrations/calendars', { description: 'X', cityId: -1 });
    t.ok(r.s === 400 && r.j.code === 'INVALID_FIELDS' && r.j.errors.cityId, 'corpo inválido: 400 com o campo', r.j);
    await t.db.query('DELETE FROM hs_tb_01131 WHERE cd_cod_01131 = $1', [idCal]);
    await t.db.query('DELETE FROM hs_tb_01130 WHERE pk_id_01130 = $1', [idCal]);
  },
};
