// Horário com qualquer combinação de dias (escala 5x2 com dois DSR, 4x3, dois compensados): o cadastro grava o primeiro
// DSR/Compensado como sempre (cd_dsr / cd_compensado) e os outros em cd_dsr_extra / cd_compensado_extra (bit por dia);
// o cálculo (calculo_001, migração V48) marca esses dias como DSR (atividade 5) e Compensado (atividade 6). Sem os dias
// extras, o sábado volta a calcular como antes. O fechamento (calculo_008) roda com a opção "desconta todos os DSR" do
// parâmetro. Tudo num horário e em marcações de teste (2030), devolvidos como estavam no fim.
'use strict';
const DIA = (type, start, mealStart, mealEnd, end) => ({ type, start, mealStart, mealEnd, end, startDay: 1, mealStartDay: 1, mealEndDay: 1, endDay: 1 });
const JORNADA = () => DIA('workday', '08:00', '12:00', '13:00', '17:00');
// tipos de domingo a sábado
const corpo = (id, tipos) => ({
  id, code: 9520, description: 'TESTE DSR 5X2', type: 'workday',
  days: tipos.map((t, index) => ({ index, ...(t === 'workday' ? JORNADA() : DIA(t)) })),
});
const CINCO_DOIS = ['weeklyRest', 'workday', 'workday', 'workday', 'workday', 'workday', 'weeklyRest'];
const SABADO = '2030-03-09', SEXTA = '2030-03-08';

module.exports = {
  nome: 'Horário com qualquer combinação de dias (escala 5x2 com dois DSR)',
  async rodar(t) {
    const pk = (await t.db.query('SELECT pk_id_hs_tb_01170 AS pk, fk_hor_hs_tb_01140 AS hor, fk_prd_hs_tb_01120 AS par FROM hs_tb_01170 WHERE COALESCE(ck_excl_01170,false) = false ORDER BY 1 LIMIT 1')).rows[0];
    // o fechamento precisa de um parâmetro: o do colaborador ou, sem ele, o primeiro da base (ligado só durante o teste)
    const par = pk.par || (await t.db.query('SELECT pk_id_01120 AS pk FROM hs_tb_01120 ORDER BY 1 LIMIT 1')).rows[0]?.pk;
    const parAntes = par ? (await t.db.query('SELECT ck_dsr_desconta_todos AS v FROM hs_tb_01120 WHERE pk_id_01120 = $1', [par])).rows[0] : null;
    let id = null;
    try {
      // cadastro: 5x2 com sábado e domingo como DSR
      let r = await t.api('POST', '/api/registrations/schedules', corpo(null, CINCO_DOIS));
      t.ok(r.s === 200 || r.s === 201, 'horário 5x2 com sábado e domingo como DSR é aceito', [r.s, r.j && r.j.message]);
      id = r.j && r.j.id;
      if (!id) return;
      const linha = async () => (await t.db.query('SELECT cd_dsr, cd_dsr_extra, cd_compensado, cd_compensado_extra FROM hs_tb_01140 WHERE pk_id_01140 = $1', [id])).rows[0];
      let h = await linha();
      t.ok(h.cd_dsr === 0 && h.cd_dsr_extra === 64 && h.cd_compensado === 255 && h.cd_compensado_extra === null,
        'grava domingo em cd_dsr e sábado em cd_dsr_extra (bit 6)', h);
      r = await t.api('GET', '/api/registrations/schedules/' + id);
      t.ok(r.j.days[0].type === 'weeklyRest' && r.j.days[6].type === 'weeklyRest', 'a tela lê os dois dias como DSR', r.j.days.map(d => d.type));

      // qualquer combinação: 4x3 (sexta, sábado e domingo DSR) e dois compensados
      r = await t.api('PUT', '/api/registrations/schedules/' + id, corpo(id, ['weeklyRest', 'workday', 'workday', 'workday', 'workday', 'weeklyRest', 'weeklyRest']));
      h = await linha();
      t.ok(r.s === 200 && h.cd_dsr === 0 && h.cd_dsr_extra === (32 | 64), 'horário 4x3 com três dias de DSR é aceito', [r.s, h]);
      r = await t.api('PUT', '/api/registrations/schedules/' + id, corpo(id, ['weeklyRest', 'workday', 'workday', 'workday', 'compensated', 'workday', 'compensated']));
      h = await linha();
      t.ok(r.s === 200 && h.cd_compensado === 4 && h.cd_compensado_extra === 64, 'horário com dois dias compensados é aceito', [r.s, h]);

      // cálculo: o colaborador no horário de teste, com batidas na sexta e no sábado
      await t.db.query('UPDATE hs_tb_01170 SET fk_hor_hs_tb_01140 = $2 WHERE pk_id_hs_tb_01170 = $1', [pk.pk, id]);
      await t.db.query("DELETE FROM hs_tb_01310 WHERE fk_func_01170 = $1 AND dt_data_01310 >= '2030-03-01' AND dt_data_01310 < '2030-04-01'", [pk.pk]);
      for (const dia of [SEXTA, SABADO])
        for (const hh of ['08:00', '12:00'])
          await t.db.query(`INSERT INTO hs_tb_01310 (fk_func_01170, cd_rel_01310, nm_nsr_01310, nm_ser_01310, dt_dtm_01310, dt_data_01310, cd_dsm_01310, cd_atv_01310, st_tip_01310, ck_excl_01310, dt_criacao, id_parametro_dia)
            VALUES ($1, 0, NULL, 'TESTE', $2::timestamp, $3::date, EXTRACT(DOW FROM $3::date)::int, 1, 'O', false, localtimestamp, 0)`, [pk.pk, dia + ' ' + hh + ':00', dia]);
      const atividade = async dia => {
        await t.db.query('CALL calculo_001($1, $2::timestamp, $2::timestamp, 1, 1, 1, 1, 0)', [pk.pk, dia]);
        return (await t.db.query("SELECT DISTINCT cd_atv_01310 AS a FROM hs_tb_01310 WHERE fk_func_01170 = $1 AND dt_dtm_01310::date = $2::date AND st_tip_01310 = 'O' AND ck_excl_01310 = false", [pk.pk, dia])).rows.map(x => x.a);
      };
      // dois compensados (quinta e sábado): o sábado (dia extra) é Compensado (atividade 6)
      let a = await atividade(SABADO);
      t.ok(a.length === 1 && a[0] === 6, 'com dois compensados, o sábado (dia extra) é calculado como Compensado (atividade 6)', a);

      // 5x2: o sábado (dia extra de DSR) é DSR (atividade 5); a sexta continua jornada
      r = await t.api('PUT', '/api/registrations/schedules/' + id, corpo(id, CINCO_DOIS));
      a = await atividade(SABADO);
      t.ok(a.length === 1 && a[0] === 5, 'com o segundo DSR, o sábado é calculado como DSR (atividade 5)', a);
      a = await atividade(SEXTA);
      t.ok(a.length === 1 && a[0] !== 5 && a[0] !== 6, 'a sexta continua dia de jornada', a);

      // fechamento: calculo_008 roda com os dias extras e com o parâmetro "desconta todos os DSR"
      t.ok(!!par, 'a base tem um parâmetro para o fechamento');
      if (par) {
        await t.db.query('UPDATE hs_tb_01170 SET fk_prd_hs_tb_01120 = $2 WHERE pk_id_hs_tb_01170 = $1', [pk.pk, par]);
        await t.db.query('UPDATE hs_tb_01120 SET ck_dsr_desconta_todos = true WHERE pk_id_01120 = $1', [par]);
        let erro = null;
        try {
          await t.db.query("CALL calculo_008(p_id_funcionario => $1, p_data_inicial => '2030-03-01'::timestamp, p_data_final => '2030-03-31 23:59:59'::timestamp, p_horas_decimal => 'H', p_personalizacao => 'N')", [pk.pk]);
        } catch (e) { erro = e.message; }
        t.ok(erro === null, 'o fechamento (calculo_008) roda com os dias extras de DSR e o "desconta todos"', erro);
      }

      // sem os dias extras, o sábado volta a ser calculado como antes (dia livre, não DSR)
      r = await t.api('PUT', '/api/registrations/schedules/' + id, corpo(id, ['weeklyRest', 'workday', 'workday', 'workday', 'workday', 'workday', 'free']));
      h = await linha();
      t.ok(r.s === 200 && h.cd_dsr === 0 && h.cd_dsr_extra === null, 'sem o segundo DSR, cd_dsr_extra fica vazio', [r.s, h]);
      a = await atividade(SABADO);
      t.ok(a.length === 1 && a[0] !== 5, 'com um DSR só, o sábado não é DSR (cálculo de antes)', a);
    } finally {
      await t.db.query("DELETE FROM hs_tb_01310 WHERE fk_func_01170 = $1 AND dt_data_01310 >= '2030-03-01' AND dt_data_01310 < '2030-04-01'", [pk.pk]);
      await t.db.query("DELETE FROM hs_tb_01900 WHERE fk_id_tb_01170 = $1 AND dt_fecha_tb_01900 >= '2030-03-01' AND dt_fecha_tb_01900 < '2030-04-01'", [pk.pk]).catch(() => {});
      await t.db.query('UPDATE hs_tb_01170 SET fk_hor_hs_tb_01140 = $2, fk_prd_hs_tb_01120 = $3 WHERE pk_id_hs_tb_01170 = $1', [pk.pk, pk.hor, pk.par]);
      if (par) await t.db.query('UPDATE hs_tb_01120 SET ck_dsr_desconta_todos = $2 WHERE pk_id_01120 = $1', [par, parAntes ? parAntes.v : null]);
      if (id) await t.api('DELETE', '/api/registrations/schedules/' + id);
    }
  },
};
