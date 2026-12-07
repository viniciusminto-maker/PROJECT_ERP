// Revisão de 04/11/2026: rotas antigas de marcação/abono aposentadas (A2), corpo pequeno antes do login (A4), aparelho só com
// colaboradores das empresas dele (A5), ordenação "constructor" sem 500, saúde sem "degradado".
'use strict';
module.exports = {
  nome: 'Revisão 04/11 (rotas aposentadas, corpo antes do login, aparelho por empresa, saúde)',
  async rodar(t) {
    // A2: incluir/excluir/virar marcação e abono direto não existem mais (só pelo Tratamento, com justificativa e log)
    for (const [m, rota] of [['DELETE', '/api/clocking/punch/1'], ['PUT', '/api/clocking/punch/1/rollover'], ['POST', '/api/clocking/punch'], ['POST', '/api/clocking/allowance'], ['DELETE', '/api/clocking/allowance']]) {
      const r = await t.api(m, rota, m === 'DELETE' ? null : {});
      t.ok(r.s === 404, `${m} ${rota} aposentada (404)`, r.s);
    }

    // A4: sem credencial, corpo acima de 1 MB é recusado antes de ler tudo
    const grande = { username: 'x', password: 'y', lixo: 'a'.repeat(1500 * 1024) };
    let r = await t.api('POST', '/api/auth/login', grande, { token: null });
    t.ok(r.s === 413, 'login com corpo de 1,5 MB é recusado (413)', r.s);
    r = await t.api('POST', '/api/auth/login', { username: 'naoexiste.revisao', password: 'errada' }, { token: null });
    t.ok(r.s === 401 || r.s === 429, 'login normal continua chegando na conferência', r.s);

    // A5: aparelho de uma empresa não lê o dia/período de colaborador de outra
    const emps = (await t.db.query(`SELECT fk_empr_hs_tb_01170 AS e, min(pk_id_hs_tb_01170) AS pk FROM hs_tb_01170 WHERE COALESCE(ck_excl_01170,false) = false AND COALESCE(ck_desl_01170,false) = false
      AND fk_empr_hs_tb_01170 IS NOT NULL GROUP BY 1 ORDER BY count(*) DESC LIMIT 2`)).rows;
    if (emps.length < 2) return t.ok(false, 'a cópia precisa de duas empresas');
    const [A, B] = emps;
    r = await t.api('POST', '/api/devices', { name: 'Aparelho empresa A (rev 04/11)', tenant: 'acme', companyIds: [A.e] });
    const dev = 'Device ' + r.j.qr?.deviceToken;
    const hoje = new Date().toISOString().slice(0, 10);
    r = await t.api('GET', `/api/clocking/day?employeeId=${A.pk}&date=${hoje}`, null, await t.colaborador(dev, A.pk));
    t.ok(r.s === 200, 'aparelho lê o dia de colaborador da empresa dele', r.s);
    r = await t.api('GET', `/api/clocking/day?employeeId=${B.pk}&date=${hoje}`, null, { token: dev });
    t.ok(r.s === 403, 'aparelho NÃO lê o dia de colaborador de outra empresa (403)', r.s);
    r = await t.api('GET', `/api/clocking/period?employeeId=${B.pk}&start=${hoje}&end=${hoje}`, null, { token: dev });
    t.ok(r.s === 403, 'aparelho NÃO lê o período de colaborador de outra empresa (403)', r.s);

    // ordenação herdada do protótipo do JavaScript não quebra mais a lista
    r = await t.api('GET', '/api/persons?page=1&pageSize=5&sort=constructor');
    t.ok(r.s === 200, 'lista de pessoas com sort=constructor responde 200 (antes: 500)', r.s);

    // A6: subida limpa = saúde sem "degradado"
    r = await t.api('GET', '/api/health', null, { token: null });
    t.ok(r.s === 200 && r.j.status === 'ok' && r.j.degraded === false, 'saúde sem falha de subida, migração ou trava', r.j);
  },
};
