// Cálculo de horas com resultado esperado escrito (o mesmo cálculo do espelho/telas: pares de marcações + abonos).
// Cada caso grava marcações num dia de 2030 de um colaborador da cópia e confere /api/clocking/day e /api/clocking/period.
'use strict';
const CASOS = [
  { dia: '2030-01-07', nome: 'jornada normal 08-12 / 13-17', marc: ['08:00', '12:00', '13:00', '17:00'], trab: 480, saldo: 0 },
  { dia: '2030-01-08', nome: 'atraso de 10 min na entrada', marc: ['08:10', '12:00', '13:00', '17:00'], trab: 470, saldo: -10 },
  { dia: '2030-01-09', nome: 'hora extra de 1h30 na saída', marc: ['08:00', '12:00', '13:00', '18:30'], trab: 570, saldo: 90 },
  { dia: '2030-01-10', nome: 'marcação ímpar: o par incompleto não conta', marc: ['08:00', '12:00', '13:00'], trab: 240, saldo: -240 },
  { dia: '2030-01-11', nome: 'marcações fora de ordem são ordenadas', marc: ['13:00', '08:00', '17:00', '12:00'], trab: 480, saldo: 0 },
  { dia: '2030-01-14', nome: 'marcação excluída não conta', marc: ['08:00', '12:00', '13:00', '17:00', 'x15:00'], trab: 480, saldo: 0 },
  { dia: '2030-01-15', nome: 'abono de 2h soma no total', marc: ['08:00', '12:00', '13:00', '15:00'], abono: 120, trab: 360, total: 480, saldo: 0 },
  { dia: '2030-01-16', nome: 'falta o dia inteiro', marc: [], trab: 0, saldo: -480 },
  { dia: '2030-01-17', nome: 'virada: 22:00 até 06:00 do dia seguinte', marc: ['22:00', '+06:00'], virada: true, trab: 480, saldo: 0 },
];
module.exports = {
  nome: 'Cálculo de horas (casos com resultado esperado)',
  async rodar(t) {
    const pk = (await t.db.query('SELECT pk_id_hs_tb_01170 AS pk FROM hs_tb_01170 WHERE COALESCE(ck_excl_01170,false) = false ORDER BY 1 LIMIT 1')).rows[0].pk;
    await t.db.query("DELETE FROM hs_tb_01310 WHERE fk_func_01170 = $1 AND dt_data_01310 >= '2030-01-01' AND dt_data_01310 < '2030-02-01'", [pk]);
    await t.db.query("DELETE FROM hs_tb_01321 WHERE fk_func_tb_01321 = $1 AND dt_marc_tb_01321 >= '2030-01-01' AND dt_marc_tb_01321 < '2030-02-01'", [pk]);
    for (const c of CASOS) {
      for (const m of c.marc) {
        const excl = m.startsWith('x'), seg = m.startsWith('+'), hh = m.replace(/^[x+]/, '');
        const dtm = (seg ? new Date(new Date(c.dia + 'T12:00:00Z').getTime() + 864e5).toISOString().slice(0, 10) : c.dia) + ' ' + hh + ':00';
        await t.db.query(`INSERT INTO hs_tb_01310 (fk_func_01170, cd_rel_01310, nm_nsr_01310, nm_ser_01310, dt_dtm_01310, dt_data_01310, cd_dsm_01310, cd_atv_01310, st_tip_01310, ck_excl_01310, dt_criacao, id_parametro_dia)
          VALUES ($1, 0, NULL, 'TESTE', $2::timestamp, $3::date, EXTRACT(DOW FROM $3::date)::int, 1, 'O', $4, localtimestamp, $5)`, [pk, dtm, c.dia, excl, c.virada ? 1 : 0]);
      }
      if (c.abono) await t.db.query('INSERT INTO hs_tb_01321 (fk_func_tb_01321, dt_marc_tb_01321, cd_total_tb_01321) VALUES ($1, $2::timestamp, $3)', [pk, c.dia + ' 15:00:00', c.abono]);
      const r = await t.api('GET', `/api/clocking/day?employeeId=${pk}&date=${c.dia}`);
      const tot = r.j.totals || {};
      const total = c.total ?? c.trab;
      t.ok(tot.workedMinutes === c.trab && tot.totalMinutes === total && tot.balanceMinutes === c.saldo,
        `${c.nome}: trabalhado ${c.trab}, total ${total}, saldo ${c.saldo}`, tot);
    }
    // o período soma os dias (dias sem marcação contam como falta)
    const r = await t.api('GET', `/api/clocking/period?employeeId=${pk}&start=2030-01-07&end=2030-01-11`);
    const soma = CASOS.filter(c => c.dia <= '2030-01-11').reduce((s, c) => s + c.trab, 0);
    t.ok(r.j.totals && r.j.totals.workedMinutes === soma, `período de 5 dias soma ${soma} min trabalhados`, r.j.totals);
    await t.db.query("DELETE FROM hs_tb_01310 WHERE fk_func_01170 = $1 AND dt_data_01310 >= '2030-01-01' AND dt_data_01310 < '2030-02-01'", [pk]);
    await t.db.query("DELETE FROM hs_tb_01321 WHERE fk_func_tb_01321 = $1 AND dt_marc_tb_01321 >= '2030-01-01' AND dt_marc_tb_01321 < '2030-02-01'", [pk]);
  },
};
