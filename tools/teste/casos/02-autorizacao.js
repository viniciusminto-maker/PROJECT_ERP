// Autorização e isolamento: usuário restrito a uma empresa, usuário comum x master, aparelho (QR) e troca de base
'use strict';
const { SENHA_1, SENHA_2 } = require('../senhas');
module.exports = {
  nome: 'Autorização e isolamento entre empresas e clientes',
  async rodar(t) {
    // duas empresas com colaboradores
    const emps = (await t.db.query(`SELECT fk_empr_hs_tb_01170 AS e, min(pk_id_hs_tb_01170) AS pk FROM hs_tb_01170
      WHERE COALESCE(ck_excl_01170,false) = false AND fk_empr_hs_tb_01170 IS NOT NULL GROUP BY 1 ORDER BY count(*) DESC LIMIT 2`)).rows;
    if (emps.length < 2) return t.ok(false, 'a cópia precisa de duas empresas com colaboradores');
    const [minha, outra] = emps;
    const login = 'teste.restrito' + Date.now().toString(36), s1 = SENHA_1, s2 = SENHA_2;
    let r = await t.api('POST', '/api/users', { login, tenant: 'acme', password: s1, companyIds: [minha.e] });
    t.ok(r.s === 201, 'cria usuário restrito a uma empresa', r.j);
    let L = await t.api('POST', '/api/auth/login', { username: login, password: s1 }, { token: null });
    r = await t.api('POST', '/api/auth/changePassword', { currentPassword: s1, newPassword: s2 }, { token: L.j.token });
    t.ok(r.s === 200, 'troca a senha provisória', r.j);
    const tk = L.j.token;

    r = await t.api('GET', `/api/persons/${minha.pk}`, null, { token: tk });
    t.ok(r.s === 200, 'vê colaborador da própria empresa');
    r = await t.api('GET', `/api/persons/${outra.pk}`, null, { token: tk });
    t.ok(r.s === 403, 'NÃO vê colaborador de outra empresa (403)', r.s);
    r = await t.api('PUT', `/api/persons/${outra.pk}`, { name: 'X' }, { token: tk });
    t.ok(r.s === 403, 'NÃO altera colaborador de outra empresa (403)', r.s);
    r = await t.api('GET', '/api/persons?page=1&pageSize=200&status=all', null, { token: tk });
    const lista = r.j.items || [];
    const fora = (await t.db.query('SELECT count(*)::int n FROM hs_tb_01170 WHERE pk_id_hs_tb_01170 = ANY($1::int[]) AND fk_empr_hs_tb_01170 <> $2',
      [lista.map(p => p.id), minha.e])).rows[0].n;
    t.ok(lista.length > 0 && fora === 0, `a lista só traz a própria empresa (${lista.length} pessoas, ${fora} de fora)`);
    // usuários: desde 03/11/2026 o restrito gerencia os da empresa dele (casos/16); bases, log e Maya continuam só do administrador
    for (const [rota, nome] of [['/api/admin/tenants', 'bases de clientes'], ['/api/log', 'log da base inteira'], ['/api/ai/audit', 'auditoria da Maya']]) {
      r = await t.api('GET', rota, null, { token: tk });
      t.ok(r.s === 403, `usuário restrito não abre ${nome} (403)`, r.s);
    }
    r = await t.api('POST', '/api/auth/switchTenant', { tenant: 'empresa2' }, { token: tk });
    t.ok(r.s === 403, 'usuário comum não troca de base (cliente)', r.s);
    r = await t.api('POST', '/api/fiscal/config', { inpi: '1' }, { token: tk });
    t.ok(r.s === 422 || r.s === 403, 'usuário restrito não muda a configuração fiscal', r.s);

    // aparelho (QR): só as rotas do app
    r = await t.api('POST', '/api/devices', { name: 'Tablet teste autorização', tenant: 'acme' });
    const dev = r.j.qr && r.j.qr.deviceToken;
    t.ok(!!dev, 'cria aparelho de teste');
    r = await t.api('GET', '/api/persons?page=1&pageSize=1', null, { token: 'Device ' + dev });
    t.ok(r.s === 403, 'aparelho NÃO lê o cadastro de pessoas (403)', r.s);
    r = await t.api('GET', '/api/users', null, { token: 'Device ' + dev });
    t.ok(r.s === 403, 'aparelho NÃO lê usuários (403)', r.s);
    r = await t.api('GET', '/api/sync/admins', null, { token: 'Device ' + dev });
    const logins = (Array.isArray(r.j) ? r.j : []).map(x => x.login);
    const bases = (await t.db.query(`SELECT DISTINCT ds_tenant FROM "${t.schema}".usuarios_api WHERE ds_login = ANY($1)`, [logins])).rows.map(x => x.ds_tenant);
    t.ok(r.s === 200 && logins.length > 0 && bases.every(x => x === 'acme'), 'login offline do aparelho só traz usuários do próprio cliente', bases);

    // master troca de base (numa sessão só deste teste: a troca encerra a sessão usada)
    const crypto = require('crypto'), tm = crypto.randomBytes(48).toString('hex');
    await t.db.query(`INSERT INTO "${t.schema}".sessoes_api (ds_token, ds_refresh, ds_login, ds_tenant, dt_expira, dt_refresh_exp)
      VALUES ($1, $2, 'admin', 'acme', now() + interval '10 minutes', now() + interval '10 minutes')`, [crypto.createHash('sha256').update(tm).digest('hex'), crypto.randomBytes(32).toString('hex')]);
    r = await t.api('POST', '/api/auth/switchTenant', { tenant: 'empresa2' }, { token: tm });
    t.ok(r.s === 200 && r.j.tenant === 'empresa2', 'master troca de base', r.j);
    r = await t.api('GET', '/api/auth/me', null, { token: tm });
    t.ok(r.s === 401, 'a sessão antiga é encerrada na troca', r.s);
  },
};
