// Quem cria quem (03/11/2026): usuário da base cria usuários e aparelhos só na própria base; o restrito só com as empresas
// dele; ninguém além do administrador (master) cria, promove ou mexe em administrador.
'use strict';
const { SENHA_1, SENHA_2 } = require('../senhas');
module.exports = {
  nome: 'Gestão de usuários e aparelhos dentro da própria base (só administrador cria administrador)',
  async rodar(t) {
    const emps = (await t.db.query(`SELECT fk_empr_hs_tb_01170 AS e FROM hs_tb_01170 WHERE COALESCE(ck_excl_01170,false) = false AND fk_empr_hs_tb_01170 IS NOT NULL
      GROUP BY 1 ORDER BY count(*) DESC LIMIT 2`)).rows.map(x => x.e);
    if (emps.length < 2) return t.ok(false, 'a cópia precisa de duas empresas');
    const [A, B] = emps, sufixo = Date.now().toString(36);
    // entra com um usuário novo (troca a senha provisória) e devolve o token
    const entrar = async (login, empresas, gerirUsuarios = true) => {
      await t.api('POST', '/api/users', { login, tenant: 'acme', password: SENHA_1, companyIds: empresas, manageUsers: gerirUsuarios });
      const L = await t.api('POST', '/api/auth/login', { username: login, password: SENHA_1 }, { token: null });
      await t.api('POST', '/api/auth/changePassword', { currentPassword: SENHA_1, newPassword: SENHA_2 }, { token: L.j.token });
      return L.j.token;
    };
    const R = await entrar('restrito.' + sufixo, [A]);       // restrito à empresa A
    const U = await entrar('base.' + sufixo, []);            // todas as empresas da base, mas não é administrador
    const S = await entrar('semperm.' + sufixo, [A], false); // sem a permissão de gerir usuários

    // A1: sem a permissão, não lista nem cria usuário, e (revisão 05/11/2026) também não cadastra celular nem vê o QR dele
    let r0 = await t.api('GET', '/api/users', null, { token: S });
    t.ok(r0.s === 403, 'sem a permissão de gerir usuários: não vê usuários', r0.s);
    r0 = await t.api('POST', '/api/users', { login: 's1.' + sufixo, companyIds: [A] }, { token: S });
    t.ok(r0.s === 403, 'sem a permissão de gerir usuários: não cria usuário', r0.s);
    r0 = await t.api('POST', '/api/devices', { name: 'Celular S ' + sufixo, companyIds: [A] }, { token: S });
    t.ok(r0.s === 403, 'sem a permissão de gerir usuários: NÃO cadastra celular', r0.s);
    const devS = (await t.api('POST', '/api/devices', { name: 'Celular admin S ' + sufixo, tenant: 'acme', companyIds: [A] })).j.id;
    r0 = await t.api('POST', `/api/devices/${devS}/qr`, {}, { token: S });
    t.ok(r0.s === 403, 'sem a permissão de gerir usuários: NÃO vê o QR (token) do celular', r0.s);
    r0 = await t.api('DELETE', `/api/devices/${devS}`, null, { token: S });
    t.ok(r0.s === 403, 'sem a permissão de gerir usuários: NÃO desativa celular', r0.s);

    // usuário restrito
    let r = await t.api('POST', '/api/users', { login: 'r1.' + sufixo, companyIds: [A] }, { token: R });
    t.ok(r.s === 201, 'restrito cria usuário da empresa dele', r.j);
    const idR1 = r.j.id;
    r = await t.api('POST', '/api/users', { login: 'r2.' + sufixo, companyIds: [B] }, { token: R });
    t.ok(r.s === 403, 'restrito NÃO libera empresa que ele não acessa', r.s);
    r = await t.api('POST', '/api/users', { login: 'r3.' + sufixo, companyIds: [] }, { token: R });
    t.ok(r.s === 403, 'restrito NÃO cria usuário com todas as empresas', r.s);
    r = await t.api('POST', '/api/users', { login: 'r4.' + sufixo, companyIds: [A], master: true }, { token: R });
    t.ok(r.s === 403 && /administrador/i.test(r.j.message || ''), 'restrito NÃO cria administrador', r.j);

    // o administrador cria alguém da empresa B: o restrito não vê nem mexe
    r = await t.api('POST', '/api/users', { login: 'b1.' + sufixo, tenant: 'acme', companyIds: [B] });
    const idB1 = r.j.id;
    r = await t.api('GET', '/api/users', null, { token: R });
    const logins = (r.j.items || []).map(u => u.login);
    t.ok(r.s === 200 && logins.includes('r1.' + sufixo) && !logins.includes('b1.' + sufixo) && !(r.j.items || []).some(u => u.master),
      'restrito vê só usuários das empresas dele, sem administradores', [r.s, logins.length]);
    r = await t.api('PUT', `/api/users/${idB1}`, { companyIds: [A] }, { token: R });
    t.ok(r.s === 403, 'restrito NÃO altera usuário de outra empresa', r.s);
    r = await t.api('PUT', `/api/users/${idR1}`, { master: true }, { token: R });
    t.ok(r.s === 403, 'restrito NÃO promove ninguém a administrador', r.s);
    const admin = (await t.db.query(`SELECT pk_id_usuario AS id FROM "${t.schema}".usuarios_api WHERE ds_login = 'admin'`)).rows[0].id;
    r = await t.api('POST', `/api/users/${admin}/newPassword`, {}, { token: R });
    t.ok(r.s === 403, 'restrito NÃO troca a senha do administrador', r.s);
    r = await t.api('POST', `/api/users/${idR1}/newPassword`, { password: 'Provis#Senha9' }, { token: R });
    t.ok(r.s === 403, 'senha de terceiro sem confirmar a própria senha é recusada', r.s);
    r = await t.api('POST', `/api/users/${idR1}/newPassword`, { password: 'Provis#Senha9', myPassword: 'errada' }, { token: R });
    t.ok(r.s === 403, 'senha de terceiro com a própria senha errada é recusada', r.s);
    r = await t.api('POST', `/api/users/${idR1}/newPassword`, { myPassword: SENHA_2 }, { token: R });
    t.ok(r.s === 422, 'quem não é administrador não gera senha de terceiro', r.s);
    r = await t.api('POST', `/api/users/${idR1}/newPassword`, { password: 'Provis#Senha9', myPassword: SENHA_2 }, { token: R });
    t.ok(r.s === 200 && !r.j.password, 'com a própria senha: define a provisória e a API não devolve senha', r.j);
    const idU = (await t.db.query(`SELECT pk_id_usuario AS id FROM "${t.schema}".usuarios_api WHERE ds_login = $1`, ['base.' + sufixo])).rows[0].id;
    r = await t.api('PUT', `/api/users/${idU}`, { companyIds: [] }, { token: R });
    t.ok(r.s === 403, 'quem gerencia usuários não mexe em outro gerente (só o administrador)', r.s);

    // usuário da base sem restrição (não administrador)
    r = await t.api('POST', '/api/users', { login: 'u1.' + sufixo, tenant: 'empresa2', companyIds: [] }, { token: U });
    const u1 = r.s === 201 ? (await t.db.query(`SELECT ds_tenant FROM "${t.schema}".usuarios_api WHERE pk_id_usuario = $1`, [r.j.id])).rows[0] : null;
    t.ok(r.s === 201 && u1 && u1.ds_tenant === 'acme', 'usuário da base cria usuário só na base dele (ignora outra base)', [r.s, u1]);
    r = await t.api('POST', '/api/users', { login: 'u2.' + sufixo, master: true }, { token: U });
    t.ok(r.s === 403, 'usuário da base NÃO cria administrador', r.s);
    r = await t.api('DELETE', `/api/users/${admin}`, null, { token: U });
    t.ok(r.s === 422 || r.s === 403, 'ninguém desativa o administrador', r.s);

    // aparelhos
    r = await t.api('POST', '/api/devices', { name: 'Celular A ' + sufixo, companyIds: [A] }, { token: R });
    t.ok(r.s === 201 && r.j.tenant === 'acme', 'restrito cadastra celular da empresa dele', r.j);
    r = await t.api('POST', '/api/devices', { name: 'Celular B ' + sufixo, companyIds: [B] }, { token: R });
    t.ok(r.s === 403, 'restrito NÃO cadastra celular de outra empresa', r.s);
    r = await t.api('POST', '/api/devices', { name: 'Celular admin B ' + sufixo, tenant: 'acme', companyIds: [B] });
    const devB = r.j.id;
    r = await t.api('GET', '/api/devices', null, { token: R });
    const doR = Array.isArray(r.j) ? r.j : [];
    t.ok(r.s === 200 && doR.length > 0 && doR.every(d => Array.isArray(d.companyIds) && d.companyIds.length > 0 && d.companyIds.every(e => e === A)), 'restrito vê só os celulares da empresa dele', doR.length);
    r = await t.api('DELETE', `/api/devices/${devB}`, null, { token: R });
    t.ok(r.s === 404, 'restrito NÃO desativa celular de outra empresa', r.s);
    r = await t.api('POST', '/api/devices', { name: 'Celular base ' + sufixo, tenant: 'empresa2' }, { token: U });
    t.ok(r.s === 201 && r.j.tenant === 'acme', 'usuário da base cadastra celular só na base dele', r.j);
  },
};
