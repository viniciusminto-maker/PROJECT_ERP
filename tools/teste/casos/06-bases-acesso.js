// Bases de clientes (cancelar só tira do ar; ativar com documentação), política de senha, reativar usuário e aparelho
'use strict';
module.exports = {
  nome: 'Bases, senhas e reativação',
  async rodar(t) {
    const hoje = new Date(Date.now() - 3 * 3600e3).toISOString().slice(0, 10);
    // bases de clientes só na porta de administração: na porta normal (e no link público dela) a rota não existe
    let n = await t.api('GET', '/api/admin/tenants', null, { portaNormal: true });
    t.ok(n.s === 404 && n.j.code === 'NOT_FOUND' && !JSON.stringify(n.j).match(/ts\.net|:3100|:10000|portaAdmin/), 'bases não respondem na porta normal e o 404 não entrega o endereço de administração', [n.s, n.j]);
    n = await t.api('POST', '/api/admin/tenants', { id: 'naodeveria', label: 'x' }, { portaNormal: true });
    t.ok(n.s === 404, 'criar base pela porta normal é recusado', n.s);
    const bases = (await t.api('GET', '/api/admin/tenants')).j.items.map(b => b.id);
    t.ok(bases.length > 0, 'bases respondem na porta de administração', bases.length);
    const alvo = bases.find(b => !['acme', 'empresa2'].includes(b));
    if (!alvo) return t.ok(false, 'a cópia precisa de uma terceira base para o teste de cancelamento');
    await t.db.query(`DELETE FROM "${t.schema}".bases_cancelamento_api WHERE ds_tenant = $1`, [alvo]).catch(() => {});
    await t.db.query(`UPDATE "${t.schema}".tenants_api SET ck_ativo = TRUE WHERE ds_tenant = $1`, [alvo]);
    let r = await t.api('POST', `/api/admin/tenants/${alvo}/cancel`, { date: hoje, reason: 'Teste automático de cancelamento' });
    t.ok(r.s === 422, 'cancelar sem marcar o termo é recusado');
    r = await t.api('POST', `/api/admin/tenants/${alvo}/cancel`, { date: hoje, reason: 'Teste automático de cancelamento', acknowledged: true });
    const ativo = (await t.db.query(`SELECT ck_ativo FROM "${t.schema}".tenants_api WHERE ds_tenant = $1`, [alvo])).rows[0].ck_ativo;
    t.ok(r.s === 200 && ativo === false, 'cancelar tira a base do ar', r.j.message);
    r = await t.api('POST', `/api/admin/tenants/${alvo}/activate`, { reason: 'payment', document: 'abc' });
    t.ok(r.s === 422, 'ativar sem documentação suficiente é recusado');
    r = await t.api('POST', `/api/admin/tenants/${alvo}/activate`, { reason: 'payment', document: 'Comprovante de pagamento da fatura (teste automático)',
      attachment: { name: 'comprovante.pdf', type: 'application/pdf', base64: Buffer.from('%PDF-1.4\n%%EOF\n').toString('base64') } });
    const ativo2 = (await t.db.query(`SELECT ck_ativo FROM "${t.schema}".tenants_api WHERE ds_tenant = $1`, [alvo])).rows[0].ck_ativo;
    t.ok(r.s === 200 && ativo2 === true, 'ativar com motivo e documento põe a base no ar', r.j.message);
    const h = (await t.api('GET', '/api/admin/tenants/activations')).j.find(x => x.tenant === alvo);
    r = await t.api('GET', `/api/admin/tenants/activations/${h.id}/attachment`);
    t.ok(r.s === 200 && r.buf.toString().startsWith('%PDF'), 'anexo da ativação baixa');

    // política de senha
    const login = 'teste.pol' + Date.now().toString(36);
    r = await t.api('POST', '/api/users', { login, tenant: 'acme', password: 'senha1234' }); // fraca de propósito: o teste de política espera recusa
    t.ok(r.s === 422, 'senha sem maiúscula/símbolo recusada');
    r = await t.api('POST', '/api/users', { login, tenant: 'acme' }); const uid = r.j.id, s0 = r.j.password;
    t.ok(r.s === 201 && /[A-Z]/.test(s0) && /[^A-Za-z0-9]/.test(s0), 'senha gerada cumpre a regra');
    const L = await t.api('POST', '/api/auth/login', { username: login, password: s0 }, { token: null });
    t.ok(L.j.passwordExpired === true, 'senha criada pelo master é provisória');
    r = await t.api('GET', '/api/persons?page=1&pageSize=1', null, { token: L.j.token });
    t.ok(r.s === 403 && r.j.code === 'PASSWORD_EXPIRED', 'com senha provisória as telas ficam bloqueadas');
    r = await t.api('POST', '/api/auth/changePassword', { currentPassword: s0, newPassword: 'Nova#Senha1' }, { token: L.j.token });
    t.ok(r.s === 200, 'troca a senha');
    r = await t.api('POST', '/api/auth/changePassword', { currentPassword: 'Nova#Senha1', newPassword: s0 }, { token: L.j.token });
    t.ok(r.s === 422 && /já foi usada/.test(r.j.message), 'não repete senha recente');

    // reativar
    await t.api('DELETE', `/api/users/${uid}`);
    r = await t.api('POST', `/api/users/${uid}/reactivate`);
    t.ok(r.s === 200, 'reativa usuário', r.j);
    r = await t.api('POST', '/api/devices', { name: 'Tablet teste reativar', tenant: 'acme' }); const did = r.j.id;
    await t.api('DELETE', `/api/devices/${did}`);
    r = await t.api('POST', `/api/devices/${did}/reactivate`);
    t.ok(r.s === 200, 'reativa aparelho', r.j);
  },
};
