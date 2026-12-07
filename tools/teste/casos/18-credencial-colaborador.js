// Credencial do colaborador (revisão N2, 04/11/2026): o aparelho só pega dado de um colaborador com a credencial curta
// que o servidor emite quando o rosto lido confere com o cadastro. Rostos SINTÉTICOS (números aleatórios), nada real.
'use strict';
const rosto = semente => { let s = semente; return Array.from({ length: 128 }, () => { s = (s * 16807) % 2147483647; return (s / 2147483647) - 0.5; }); };
const perto = (d, r) => d.map((x, i) => x + Math.sin(i * 7 + r) * 0.004);

module.exports = {
  nome: 'Credencial do colaborador (rosto confere no servidor, credencial curta por aparelho)',
  async rodar(t) {
    const ps = (await t.db.query(`SELECT pk_id_hs_tb_01170 AS pk FROM hs_tb_01170 WHERE COALESCE(ck_excl_01170,false) = false AND COALESCE(ck_desl_01170,false) = false
      ORDER BY pk_id_hs_tb_01170 LIMIT 2`)).rows.map(x => x.pk);
    if (ps.length < 2) return t.ok(false, 'a cópia precisa de dois colaboradores');
    const [pk, outro] = ps;
    // rosto de teste no cadastro (guarda e devolve o que havia, para não mexer na cópia além do teste)
    const antes = (await t.db.query('SELECT face_descriptor FROM faces WHERE fk_id_hs_tb_01170 = $1', [String(pk)])).rows[0];
    const base = rosto(pk * 31 + 7);
    if (antes) await t.db.query('UPDATE faces SET face_descriptor = $2 WHERE fk_id_hs_tb_01170 = $1', [String(pk), JSON.stringify([base, perto(base, 1), perto(base, 2)])]);
    else await t.db.query('INSERT INTO faces (fk_id_hs_tb_01170, face_descriptor) VALUES ($1, $2)', [String(pk), JSON.stringify([base, perto(base, 1), perto(base, 2)])]);
    try {
      let r = await t.api('POST', '/api/devices', { name: 'Aparelho teste credencial', tenant: 'acme' });
      const dev = 'Device ' + r.j.qr.deviceToken;

      r = await t.api('POST', '/api/app/credential', { employeeId: pk, faceDescriptor: rosto(999) }, { token: dev });
      t.ok(r.s === 403 && /não confere/.test(r.j.message || ''), 'rosto de outra pessoa não ganha credencial', [r.s, r.j.message]);
      r = await t.api('POST', '/api/app/credential', { employeeId: outro, faceDescriptor: base }, { token: dev });
      t.ok(r.s === 403, 'colaborador sem rosto cadastrado não ganha credencial', [r.s, r.j.message]);
      r = await t.api('POST', '/api/app/credential', { employeeId: pk, faceDescriptor: perto(base, 3) });
      t.ok(r.s === 403, 'credencial só para o aparelho (usuário do painel não pede)', r.s);

      r = await t.api('POST', '/api/app/credential', { employeeId: pk, linkedEmployeeIds: [outro], faceDescriptor: perto(base, 3) }, { token: dev });
      t.ok(r.s === 200 && r.j.credential && r.j.employeeIds.includes(pk) && !r.j.employeeIds.includes(outro), 'rosto que confere ganha credencial só dos vínculos da mesma pessoa', [r.s, r.j.message, r.j.employeeIds]);
      const cred = r.j.credential;
      const h = c => ({ token: dev, headers: { 'X-Colaborador': c } });

      r = await t.api('GET', `/api/app/solicitations?employeeId=${pk}`, null, h(cred));
      t.ok(r.s === 200, 'com a credencial: lê os pedidos do colaborador', r.s);
      r = await t.api('GET', `/api/app/solicitations?employeeId=${outro}`, null, h(cred));
      t.ok(r.s === 403 && r.j.code === 'EMPLOYEE_CREDENTIAL', 'a credencial de um não abre os pedidos de outro', r.s);
      r = await t.api('GET', `/api/app/messages?personId=${pk}`, null, h(cred.slice(0, -3) + 'abc'));
      t.ok(r.s === 403, 'credencial alterada é recusada', r.s);
      r = await t.api('GET', `/api/app/solicitations?employeeId=${pk}`, null, { token: dev });
      t.ok(r.s === 403 && r.j.code === 'EMPLOYEE_CREDENTIAL', 'sem a credencial (app 2.2): recusado — o padrão agora é "exigir"', r.s);
      const dev2 = 'Device ' + (await t.api('POST', '/api/devices', { name: 'Aparelho teste credencial 2', tenant: 'acme' })).j.qr.deviceToken;
      r = await t.api('GET', `/api/app/solicitations?employeeId=${pk}`, null, { token: dev2, headers: { 'X-Colaborador': cred } });
      t.ok(r.s === 403, 'credencial de outro aparelho é recusada', r.s);
    } finally {
      if (antes) await t.db.query('UPDATE faces SET face_descriptor = $2 WHERE fk_id_hs_tb_01170 = $1', [String(pk), antes.face_descriptor]);
      else await t.db.query('DELETE FROM faces WHERE fk_id_hs_tb_01170 = $1', [String(pk)]);
    }
  },
};
