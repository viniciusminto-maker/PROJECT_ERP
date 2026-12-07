// Gestor de pessoas (PE-13): só quem está marcado como gestor de pessoas altera pessoas pelo app, e só pelo PRÓPRIO rosto
// (credencial que o servidor emite quando o rosto confere com o cadastro). Rostos SINTÉTICOS (números aleatórios), nada real.
'use strict';
const rosto = semente => { let s = semente; return Array.from({ length: 128 }, () => { s = (s * 16807) % 2147483647; return (s / 2147483647) - 0.5; }); };
const perto = (d, r) => d.map((x, i) => x + Math.sin(i * 7 + r) * 0.004);

module.exports = {
  nome: 'Gestor de pessoas (altera fotos pelo app só com o rosto do gestor, sem senha)',
  async rodar(t) {
    const ps = (await t.db.query(`SELECT pk_id_hs_tb_01170 AS pk FROM hs_tb_01170 WHERE COALESCE(ck_excl_01170,false) = false AND COALESCE(ck_desl_01170,false) = false
      ORDER BY pk_id_hs_tb_01170 LIMIT 2`)).rows.map(x => x.pk);
    if (ps.length < 2) return t.ok(false, 'a cópia precisa de dois colaboradores');
    const [gestor, outro] = ps;
    // rosto de teste no cadastro do gestor e cópia do rosto do outro (devolve tudo como estava no fim)
    const faceDe = async pk => (await t.db.query('SELECT img_bs_64, face_descriptor FROM faces WHERE fk_id_hs_tb_01170 = $1', [String(pk)])).rows[0];
    const antesG = await faceDe(gestor), antesO = await faceDe(outro);
    const base = rosto(gestor * 31 + 11);
    const descG = JSON.stringify([base, perto(base, 1), perto(base, 2)]);
    if (antesG) await t.db.query('UPDATE faces SET face_descriptor = $2 WHERE fk_id_hs_tb_01170 = $1', [String(gestor), descG]);
    else await t.db.query('INSERT INTO faces (fk_id_hs_tb_01170, face_descriptor) VALUES ($1, $2)', [String(gestor), descG]);
    if (!antesO) await t.db.query('INSERT INTO faces (fk_id_hs_tb_01170, img_bs_64, face_descriptor) VALUES ($1, $2, $3)', [String(outro), 'eA==', JSON.stringify([rosto(outro * 7 + 3)])]);
    const marcadoAntes = (await t.db.query('SELECT 1 FROM pessoas_gestor_api WHERE pk = $1', [gestor])).rowCount > 0;
    try {
      await t.db.query('DELETE FROM pessoas_gestor_api WHERE pk = $1', [gestor]);
      let r = await t.api('POST', '/api/devices', { name: 'Aparelho teste gestor de pessoas', tenant: 'acme' });
      const dev = 'Device ' + r.j.qr.deviceToken;
      r = await t.api('POST', '/api/app/credential', { employeeId: gestor, faceDescriptor: perto(base, 3) }, { token: dev });
      t.ok(r.s === 200 && r.j.credential, 'rosto do gestor confere e ganha a credencial', [r.s, r.j.message]);
      const cred = r.j.credential;
      const comRosto = { token: dev, headers: { 'X-Colaborador': cred } };

      // painel: marcação
      r = await t.api('GET', `/api/persons/${gestor}/peopleManager`);
      t.ok(r.s === 200 && r.j.manager === false, 'painel: começa sem ser gestor de pessoas', [r.s, r.j]);
      r = await t.api('POST', '/api/app/persons/manager', { employeeId: gestor }, comRosto);
      t.ok(r.s === 403 && !r.j.grant && r.j.code === 'NOT_A_PEOPLE_MANAGER', 'com o rosto, mas sem ser gestor de pessoas: recusado', [r.s, r.j.message]);
      r = await t.api('PUT', `/api/persons/${gestor}/peopleManager`, { manager: true }, { token: dev });
      t.ok(r.s === 403, 'o aparelho não se marca gestor (rota só do painel)', r.s);
      r = await t.api('PUT', `/api/persons/${gestor}/peopleManager`, { manager: true });
      t.ok(r.s === 200 && r.j.manager === true, 'painel marca como gestor de pessoas', [r.s, r.j.message]);
      r = await t.api('GET', `/api/persons/${gestor}/peopleManager`);
      t.ok(r.s === 200 && r.j.manager === true, 'painel: agora é gestor', r.j);

      // aparelho: liberação só com o rosto
      r = await t.api('POST', '/api/app/persons/manager', { employeeId: gestor }, { token: dev });
      t.ok(r.s === 403 && r.j.code === 'EMPLOYEE_CREDENTIAL_REQUIRED', 'sem a credencial do rosto (só o número da pessoa): recusado', [r.s, r.j.message]);
      r = await t.api('POST', '/api/app/persons/manager', { employeeId: outro }, comRosto);
      t.ok(r.s === 403, 'a credencial de um não libera outro como gestor', r.s);
      const dev2 = 'Device ' + (await t.api('POST', '/api/devices', { name: 'Aparelho teste gestor 2', tenant: 'acme' })).j.qr.deviceToken;
      r = await t.api('POST', '/api/app/persons/manager', { employeeId: gestor }, { token: dev2, headers: { 'X-Colaborador': cred } });
      t.ok(r.s === 403, 'credencial de outro aparelho não libera', r.s);
      r = await t.api('POST', '/api/app/persons/manager', { employeeId: gestor }, comRosto);
      t.ok(r.s === 200 && /^fcg_/.test(r.j.grant || '') && r.j.expiresAt, 'gestor reconhecido pelo rosto ganha a liberação', [r.s, r.j.message]);
      const grant = r.j.grant;

      r = await t.api('POST', '/api/app/persons/list', { grant }, { token: dev });
      const lista = Array.isArray(r.j) ? r.j : [];
      const ids = lista.map(x => String(x.id));
      t.ok(r.s === 200 && ids.includes(String(outro)) && !lista.some(x => 'img_bs_64' in x || 'imagem' in x || 'photo' in x), 'lista dos ativos com a liberação (sem foto)', [r.s, r.j.message, ids.length]);
      r = await t.api('POST', '/api/app/persons/list', { grant: 'fcg_inventada' }, { token: dev });
      t.ok(r.s === 401 && r.j.code === 'GRANT_INVALID', 'liberação inventada é recusada', [r.s, r.j.message]);
      r = await t.api('POST', '/api/app/persons/list', { grant });
      t.ok(r.s === 403, 'a lista é só do aparelho (usuário do painel não usa)', r.s);

      r = await t.api('POST', '/api/app/persons/photo', { grant, employeeId: outro }, { token: dev });
      t.ok((r.s === 200 && /^data:image\/jpeg;base64,/.test(r.j.photo || '')) || r.s === 404, 'miniatura com a liberação (ou "sem foto")', [r.s, r.j.message]);
      r = await t.api('POST', '/api/app/persons/photo', { grant: 'fcg_inventada', employeeId: outro }, { token: dev });
      t.ok(r.s === 401 && !r.j.photo, 'miniatura sem liberação válida: recusada', r.s);

      r = await t.api('POST', '/api/sync/faces/remove', { grant, employeeId: outro }, { token: dev });
      const depois = await faceDe(outro);
      t.ok(r.s === 200 && depois && depois.img_bs_64 == null && depois.face_descriptor == null, 'gestor remove a foto/rosto de um colaborador', [r.s, r.j.message]);

      // tirar a marcação corta a liberação na hora
      r = await t.api('PUT', `/api/persons/${gestor}/peopleManager`, { manager: false });
      t.ok(r.s === 200 && r.j.manager === false, 'painel desmarca o gestor', [r.s, r.j.message]);
      r = await t.api('POST', '/api/app/persons/list', { grant }, { token: dev });
      t.ok((r.s === 401 || r.s === 403) && r.j.code === 'GRANT_INVALID', 'desmarcado: a liberação que ele tinha para de valer', [r.s, r.j.message]);
      r = await t.api('POST', '/api/sync/faces/registration', { grant, personId: outro, imageBase64: 'x', descriptors: [] }, { token: dev });
      t.ok((r.s === 401 || r.s === 403) && r.j.code === 'GRANT_INVALID', 'desmarcado: o cadastro offline com a liberação dele também é recusado', [r.s, r.j.message]);
    } finally {
      await t.db.query('DELETE FROM pessoas_gestor_api WHERE pk = $1', [gestor]);
      if (marcadoAntes) await t.db.query('INSERT INTO pessoas_gestor_api (pk, por) VALUES ($1, $2) ON CONFLICT DO NOTHING', [gestor, 'teste']);
      if (antesG) await t.db.query('UPDATE faces SET face_descriptor = $2 WHERE fk_id_hs_tb_01170 = $1', [String(gestor), antesG.face_descriptor]);
      else await t.db.query('DELETE FROM faces WHERE fk_id_hs_tb_01170 = $1', [String(gestor)]);
      if (antesO) await t.db.query('UPDATE faces SET img_bs_64 = $2, face_descriptor = $3 WHERE fk_id_hs_tb_01170 = $1', [String(outro), antesO.img_bs_64, antesO.face_descriptor]);
      else await t.db.query('DELETE FROM faces WHERE fk_id_hs_tb_01170 = $1', [String(outro)]);
    }
  },
};
