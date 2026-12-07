// Cadastros: hora-aula e aulas do professor, tipo de colaborador, manutenção geral e o log de alterações (só o que mudou)
'use strict';
module.exports = {
  nome: 'Cadastros, professor, manutenção geral e log de alterações',
  async rodar(t) {
    const ev = (await t.api('GET', '/api/registrations/events')).j.slice(0, 3).map(e => e.id); // contrato novo (registrations.md)
    const base = { start: '07:00', end: '07:50', minutes: 50, givenEventId: ev[0], notGivenEventId: ev[1], absenceEventId: ev[2] };
    let r = await t.api('POST', '/api/registrations/classHours', { ...base, code: 971, description: '1ª aula (teste)', lateTolerance: 0, minimumPresence: 0 });
    t.ok(r.s === 201, 'cria hora-aula (com zero na tolerância)', r.j); const a1 = r.j.id;
    r = await t.api('POST', '/api/registrations/classHours', { ...base, code: 971, description: 'dup' });
    t.ok(r.s === 422, 'código repetido recusado');
    r = await t.api('POST', '/api/registrations/classHours', { ...base, code: 972, description: 'invertida', start: '09:00', end: '08:00' });
    t.ok(r.s === 422, 'fim antes do início recusado');
    r = await t.api('PUT', `/api/registrations/classHours/${a1}`, { ...base, code: 971, description: '1ª aula (teste)', minutes: 45, lateTolerance: 5 });
    t.ok(r.s === 200, 'edita hora-aula');
    await t.esperar(800);
    // log de alterações no contrato novo (docs/contrato/log.md)
    let log = (await t.api('GET', '/api/log?q=classHours&action=ALTERAR')).j.items[0];
    t.ok(log && log.user === 'admin' && Object.keys(log.changes || {}).sort().join() === 'tempo,tolerancia_atraso', 'log mostra quem e só o que mudou', log && log.changes);

    // professor: não-professor recusado; vínculo pela hora-aula muda o tipo; datas soltas
    const pk = (await t.db.query("SELECT pk_id_hs_tb_01170 AS pk FROM hs_tb_01170 WHERE COALESCE(ck_excl_01170,false)=false AND COALESCE(ck_desl_01170,false)=false AND COALESCE(cd_tip_catg_tb_01170,0) <> 3 ORDER BY 1 LIMIT 1")).rows[0].pk;
    r = await t.api('POST', `/api/persons/${pk}/classes`, { classHourIds: [a1], dates: ['2030-03-04'] });
    t.ok(r.s === 422 && /Professor/.test(r.j.message), 'aulas só para professor');
    r = await t.api('POST', `/api/persons/${pk}/classes`, { classHourIds: [a1], from: '2030-03-04', until: '2030-03-10', weekDays: [1, 3, 5], makeTeacher: true });
    t.ok(r.s === 200 && r.j.launched === 3, 'vincular pela hora-aula vira professor e lança seg/qua/sex', r.j);
    r = await t.api('POST', `/api/persons/${pk}/classes`, { classHourIds: [a1], dates: ['2030-03-04', '2030-03-12'] });
    t.ok(r.s === 200 && r.j.launched === 1, 'datas do calendário: não duplica o que já tem', r.j);
    r = await t.api('GET', `/api/registrations/classHours/${a1}/teachers`);
    t.ok(r.j.some(x => String(x.personId) === String(pk)), 'aparece na lista de professores da hora-aula');
    r = await t.api('DELETE', `/api/registrations/classHours/${a1}`);
    t.ok(r.s === 422, 'hora-aula em uso não exclui');
    r = await t.api('DELETE', `/api/persons/${pk}/classes?from=2030-03-01&until=2030-03-31&classHourId=${a1}`);
    t.ok(r.s === 200, 'desvincular tira as aulas');
    r = await t.api('DELETE', `/api/registrations/classHours/${a1}`);
    t.ok(r.s === 200, 'sem uso, exclui');

    // manutenção geral: uma recusada antes não pode quebrar as seguintes (bug de 23/10: as colunas eram criadas dentro da transação)
    r = await t.api('POST', '/api/routines/maintenance/apply', { option: 11, personIds: [], value: '1' });
    t.ok(r.s === 400, 'manutenção sem colaborador é recusada', r.j);
    r = await t.api('POST', '/api/routines/maintenance/apply', { option: 11, personIds: [pk], value: '1' });
    t.ok(r.s === 200, 'manutenção geral aplica', r.j); const seq = r.j.sequence;
    t.ok(String((await t.api('GET', `/api/persons/${pk}`)).j.category) === '1', 'cadastro mostra o novo tipo');
    r = await t.api('POST', `/api/routines/maintenance/undo/${seq}`);
    t.ok(r.s === 200, 'desfaz');
    await t.esperar(800);
    log = (await t.api('GET', `/api/log?personId=${pk}`)).j.items;
    t.ok(log.some(x => x.action === 'APLICAR'), 'log por colaborador traz a manutenção');
    t.ok((await t.api('GET', '/api/log/csv?q=horas-aula')).s === 200, 'log exporta CSV');
  },
};
