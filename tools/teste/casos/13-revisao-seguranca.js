// Correções da revisão de arquitetura (29/10/2026): IP forjado, bloqueio por login, tokens só pelo hash, reconhecimento sem CPF,
// hora da batida do aparelho dentro da janela
'use strict';
const crypto = require('crypto');
const hash = s => crypto.createHash('sha256').update(s).digest('hex');
module.exports = {
  nome: 'Revisão de segurança (IP, bloqueio, tokens, reconhecimento, hora da batida)',
  async rodar(t) {
    // N10: migrações versionadas (Flyway) com baseline no master e na base
    const amb = require('../ambiente');
    const mig = (await t.db.query(`SELECT (SELECT max(version) FROM "${t.schema}".migracoes_master_api WHERE success) AS m,
      (SELECT max(version) FROM "${amb.SCHEMA_BASE}".migracoes_base_api WHERE success) AS b`).catch(e => ({ rows: [{ erro: e.message }] }))).rows[0];
    t.ok(mig.m && mig.b, 'migrações versionadas no master e na base (baseline)', mig);

    // N5/N9: com o papel da base (o mesmo da API) — não lê o master, não mexe na trilha, não desliga a trava
    if (amb.PAPEIS.base) {
      const pb = amb.poolPapelBase();
      const erro = async q => { try { await pb.query(q); return null; } catch (e) { return e.message; } };
      try {
        t.ok(!!await erro(`SELECT 1 FROM "${t.schema}".usuarios_api LIMIT 1`), 'papel da base não lê usuários/senhas do master');
        const ins = await erro("INSERT INTO hs_tb_01981 (fk_idu_tb_01030, ds_tip_tb_01981, ds_tab_tb_01981, ds_obs_tb_01981, dt_data_tb_01981, ds_login_api, ds_ip_api) VALUES ('1','I','teste','papel',localtimestamp,'teste',null)");
        t.ok(!ins, 'papel da base grava na trilha', ins);
        const falhas = [];
        for (const q of ['DELETE FROM hs_tb_01981', "UPDATE hs_tb_01981 SET ds_obs_tb_01981 = 'x'", 'TRUNCATE hs_tb_01981', 'ALTER TABLE hs_tb_01981 DISABLE TRIGGER ALL',
          'DROP TABLE hs_tb_01981', 'CREATE OR REPLACE FUNCTION log_imutavel_api() RETURNS trigger LANGUAGE plpgsql AS $f$ BEGIN RETURN OLD; END $f$'])
          if (!await erro(q)) falhas.push(q);
        t.ok(!falhas.length, 'papel da base não altera, apaga, esvazia, derruba nem destrava a trilha', falhas);
      } finally { await pb.end(); }
    }

    // bloqueio por login: trocar o X-Forwarded-For a cada tentativa não escapa (10 erros travam o login)
    const login = 'naoexiste_' + Date.now().toString(36);
    let r;
    for (let i = 0; i < 10; i++) r = await t.api('POST', '/api/auth/login', { username: login, password: 'errada' }, { token: null, headers: { 'X-Forwarded-For': `10.9.${i}.1`, 'CF-Connecting-IP': `10.8.${i}.1` } });
    r = await t.api('POST', '/api/auth/login', { username: login, password: 'errada' }, { token: null, headers: { 'X-Forwarded-For': '10.7.7.7' } });
    t.ok(r.s === 429 && r.j.code === 'TOO_MANY_ATTEMPTS', 'IP trocado a cada tentativa não escapa do bloqueio do login', [r.s, r.j.message]);

    // aparelho: no banco só o hash; o QR continua podendo ser mostrado de novo
    r = await t.api('POST', '/api/devices', { name: 'Celular teste revisão', tenant: 'acme' });
    const tok = r.j.qr?.deviceToken, id = r.j.id;
    const d = (await t.db.query(`SELECT ds_token, ds_token_cifrado FROM "${t.schema}".dispositivos_api WHERE pk_id_dispositivo = $1`, [id])).rows[0];
    t.ok(tok && d && d.ds_token === hash(tok) && d.ds_token_cifrado && !d.ds_token_cifrado.includes(tok), 'token do aparelho guardado só pelo hash (e cifrado para o QR)', d);
    r = await t.api('POST', `/api/devices/${id}/qr`);
    t.ok(r.s === 200 && r.j.qr?.deviceToken === tok, 'QR do aparelho mostrado de novo', r.j.message);
    r = await t.api('GET', '/api/auth/me', null, { token: 'Device ' + tok });
    t.ok(r.s === 200, 'aparelho entra com o token (conferido pelo hash)', r.s);
    r = await t.api('GET', '/api/auth/me', null, { token: 'Device ' + hash(tok) });
    t.ok(r.s === 401, 'o hash do banco não serve como token', r.s);

    // N6: o aparelho recebe os rostos sem foto e sem o código do CPF; aparelho de uma empresa só recebe os dela
    r = await t.api('GET', '/api/sync/faces', null, { token: 'Device ' + tok });
    const itens = Array.isArray(r.j) ? r.j : [];
    t.ok(r.s === 200 && itens.every(x => !x.image && !x.cpfHash), `sincronização do aparelho sem foto e sem CPF (${itens.length} rostos)`, r.s);
    if (itens.length) {
      const emp = (await t.db.query('SELECT fk_empr_hs_tb_01170 AS e FROM hs_tb_01170 WHERE pk_id_hs_tb_01170 = $1', [Number(itens[0].employeeId)])).rows[0].e;
      const a2 = await t.api('POST', '/api/devices', { name: 'Aparelho de uma empresa', tenant: 'acme', companyIds: [emp] });
      const r2 = await t.api('GET', '/api/sync/faces', null, { token: 'Device ' + a2.j.qr?.deviceToken });
      const pks = (Array.isArray(r2.j) ? r2.j : []).map(x => Number(x.employeeId));
      const fora = pks.length ? (await t.db.query('SELECT count(*)::int n FROM hs_tb_01170 WHERE pk_id_hs_tb_01170 = ANY($1::int[]) AND fk_empr_hs_tb_01170 <> $2', [pks, emp])).rows[0].n : 0;
      t.ok(r2.s === 200 && pks.length > 0 && fora === 0, `aparelho da empresa ${emp} só recebe os rostos dela (${pks.length})`, [r2.s, fora]);
    }

    // sessão: o hash do banco não serve como token
    const s = (await t.db.query(`SELECT ds_token FROM "${t.schema}".sessoes_api WHERE ds_login = 'admin' AND ck_ativo ORDER BY pk_id_sessao DESC LIMIT 1`)).rows[0];
    r = await t.api('GET', '/api/auth/me', null, { token: s.ds_token });
    t.ok(s && s.ds_token.length === 64 && r.s === 401, 'sessão guardada só pelo hash', [s && s.ds_token.length, r.s]);

    // reconhecimento facial: sem CPF na resposta
    const desc = Array.from({ length: 128 }, (_, i) => Math.sin(i) / 10);
    r = await t.api('POST', '/api/clocking/recognize', { descriptor: desc });
    const temCpf = JSON.stringify(r.j).toLowerCase().includes('"cpf"');
    t.ok(r.s === 200 && !temCpf, 'reconhecimento não devolve CPF', r.s);
    t.ok(r.s === 200 && (r.j.matched || (!r.j.best && !r.j.second && !(r.j.candidates || []).length)), 'batida sem reconhecimento não mostra o rosto/nome de outro colaborador', r.j);

    // hora da batida enviada pelo aparelho: futuro e muito antiga são recusadas
    const pk = (await t.db.query('SELECT pk_id_hs_tb_01170 AS pk FROM hs_tb_01170 WHERE COALESCE(ck_excl_01170,false) = false ORDER BY pk_id_hs_tb_01170 LIMIT 1')).rows[0].pk;
    const iso = ms => { const x = new Date(ms); const p = n => String(n).padStart(2, '0'); return `${x.getFullYear()}-${p(x.getMonth() + 1)}-${p(x.getDate())}T${p(x.getHours())}:${p(x.getMinutes())}:00`; };
    r = await t.api('POST', '/api/sync/punches', { punches: [{ localId: 'rev-fut-' + Date.now(), employeeId: pk, punchTime: iso(Date.now() + 3600e3) }, { localId: 'rev-velha-' + Date.now(), employeeId: pk, punchTime: iso(Date.now() - 40 * 864e5) }] }, { token: 'Device ' + tok });
    const rej = r.j.rejected || {};
    t.ok(r.s === 200 && Object.keys(rej).length === 2 && Object.values(rej).some(m => /futuro/.test(m)) && Object.values(rej).some(m => /31 dias/.test(m)), 'batida no futuro ou com mais de 31 dias é recusada', r.j);
  },
};
