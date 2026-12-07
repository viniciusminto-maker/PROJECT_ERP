'use strict';
/* Teste da revisão de conformidade (15/10/2026) numa CÓPIA do banco, contra a API Java com SENHA_FORTE=1 apontando para a cópia.
 *   - senhas: gravadas em Argon2id; sha256 puro e pbkdf2_sha256 antigos entram e são regravados em Argon2id no login
 *   - /api/sync/admins: só os logins dos usuários do cliente do aparelho (nada de master de outro cliente, nenhum verificador de senha)
 *   - token na URL (?token=) recusado; logout só pelo cabeçalho
 *   - NR-1 desligado por padrão: leitura não passa, /pessoa dá 403; ligar exige master e base legal; fica registrado
 * Rode:  node tools/teste-senhas.js [banco] [urlJava]   (padrão paridade_t, :3200) */
require('dotenv').config();
const { SENHA_MASTER } = require('./teste/senhas');
const crypto = require('crypto');
const { Pool } = require('pg');
const { MASTER, TENANTS } = require('../dbconfig');

const DB = process.argv[2] || 'paridade_t', JAVA = process.argv[3] || 'http://127.0.0.1:3200';
if (DB === MASTER.database) { console.error('Use uma cópia do banco: este teste GRAVA usuários.'); process.exit(2); }
const db = new Pool({ host: MASTER.host, port: MASTER.port, user: MASTER.user, password: MASTER.password, database: DB, max: 2 });
const S = `"${MASTER.schema}"`;
const T = `"${TENANTS.acme.schema}"`;   // tabelas do cliente (hs_tb_*, nr1_empresas_api)
const sha = s => crypto.createHash('sha256').update(s, 'utf8').digest('hex');
const pbkdf2Antigo = s => { const sal = crypto.randomBytes(16); return `pbkdf2_sha256$600000$${sal.toString('base64')}$${crypto.pbkdf2Sync(s, sal, 600000, 32, 'sha256').toString('base64')}`; };
const ARGON = /^\$argon2id\$v=19\$m=19456,t=2,p=1\$[A-Za-z0-9+/]{22}\$[A-Za-z0-9+/]{43}$/;
let falhas = 0;
const ok = (n, c, x = '') => { console.log(`${c ? '  ok  ' : ' FALHA'} ${n}${x ? '  ' + x : ''}`); if (!c) falhas++; };
const chamar = async (url, { method = 'GET', body, auth } = {}) => {
    const r = await fetch(JAVA + url, { method, headers: { 'Content-Type': 'application/json', ...(auth ? { Authorization: auth } : {}) }, body: body ? JSON.stringify(body) : undefined });
    return { status: r.status, j: await r.json().catch(() => ({})) };
};
const login = (username, password) => chamar('/api/auth/login', { method: 'POST', body: { username, password } });
// TOTP (RFC 6238) como o aplicativo autenticador calcula
const totp = (b32, passo) => {
    let bits = '', k = [];
    for (const c of b32) bits += 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567'.indexOf(c).toString(2).padStart(5, '0');
    for (let i = 0; i + 8 <= bits.length; i += 8) k.push(parseInt(bits.slice(i, i + 8), 2));
    const msg = Buffer.alloc(8); msg.writeBigUInt64BE(BigInt(passo));
    const h = crypto.createHmac('sha1', Buffer.from(k)).update(msg).digest(), o = h[19] & 15;
    return String((h.readUInt32BE(o) & 0x7fffffff) % 1e6).padStart(6, '0');
};
const hash = s => crypto.createHash('sha256').update(s).digest('hex');
const guardada = async l => (await db.query(`SELECT ds_senha, ds_senha_off FROM ${S}.usuarios_api WHERE ds_login = $1`, [l])).rows[0] || {};

(async () => {
    const tok = crypto.randomBytes(48).toString('hex'), dev = 'dvc_' + crypto.randomBytes(32).toString('hex'), sufixo = Date.now().toString(36);
    const criados = [];
    await db.query(`INSERT INTO ${S}.sessoes_api (ds_token, ds_refresh, ds_login, ds_tenant, dt_expira, dt_refresh_exp) VALUES ($1,$2,'admin','acme', now() + interval '30 minutes', now() + interval '30 minutes')`,
        [hash(tok), crypto.randomBytes(32).toString('hex')]);   // no banco só o hash
    await db.query(`INSERT INTO ${S}.dispositivos_api (ds_token, ds_nome, ds_tenant) VALUES ($1,'teste-senhas','acme')`, [hash(dev)]);
    const M = 'Bearer ' + tok;
    try {
        // API com MFA_MASTER=1: só confere a trava do master sem autenticador (o admin de teste não tem)
        const st = await chamar('/api/auth/mfa', { auth: M });
        if (st.j.required) {
            console.log('\nMFA_MASTER=1: master sem autenticador');
            ok('/api/auth/mfa diz obrigatório e desligado', st.status === 200 && st.j.enabled === false);
            let r = await chamar('/api/lookups', { auth: M });
            ok('o resto da API dá 403 com mfaObrigatorio', r.status === 403 && r.j.mfaObrigatorio === true, String(r.status));
            ok('/api/users também', (await chamar('/api/users', { auth: M })).status === 403);
            ok('/api/auth/me continua', (await chamar('/api/auth/me', { auth: M })).status === 200);
            r = await chamar('/api/auth/mfa/start', { method: 'POST', auth: M, body: { password: 'errada' } });
            ok('o cadastro continua liberado (aqui recusado só pela senha)', r.status === 422 && /Senha incorreta/.test(r.j.message), JSON.stringify(r.j));
            return;
        }

        console.log('\n1) senhas em Argon2id');
        const u1 = 'teste.senha.' + sufixo, s1 = 'Ação€😀 senha1';
        criados.push(u1);
        let r = await chamar('/api/users', { method: 'POST', auth: M, body: { login: u1, tenant: 'acme', password: s1, master: false } });
        ok('cria usuário', r.status === 201, JSON.stringify(r.j));
        const g1 = await guardada(u1);
        ok('gravada em Argon2id (m=19456,t=2,p=1)', ARGON.test(g1.ds_senha), g1.ds_senha);
        ok('nenhum verificador sem internet gravado (aposentado em 05/11/2026)', g1.ds_senha_off == null);
        ok('nada do sha256 puro no banco', !String(g1.ds_senha).includes(sha(s1)) && !String(g1.ds_senha_off).includes(sha(s1)));
        ok('aceita a senha certa', (await login(u1, s1)).status === 200);
        ok('recusa a errada', (await login(u1, s1 + 'x')).status === 401);
        ok('recusa o próprio hash como senha', (await login(u1, g1.ds_senha)).status === 401);
        ok('mesma senha, sal diferente', await (async () => {
            const u = u1 + '.b'; criados.push(u);
            await chamar('/api/users', { method: 'POST', auth: M, body: { login: u, tenant: 'acme', password: s1, master: false } });
            return (await guardada(u)).ds_senha !== g1.ds_senha;
        })());

        const sess = (await login(u1, s1)).j;
        r = await chamar('/api/auth/changePassword', { method: 'POST', auth: 'Bearer ' + sess.token, body: { currentPassword: 'errada123', newPassword: 'Nova#Senha99' } });
        ok('troca com a senha atual errada é recusada', r.status === 422, JSON.stringify(r.j));
        r = await chamar('/api/auth/changePassword', { method: 'POST', auth: 'Bearer ' + sess.token, body: { currentPassword: s1, newPassword: 'Nova#Senha99' } });
        ok('troca de senha', r.status === 200 && ARGON.test((await guardada(u1)).ds_senha), JSON.stringify(r.j));
        ok('entra com a nova', (await login(u1, 'Nova#Senha99')).status === 200);
        ok('recusa a anterior', (await login(u1, s1)).status === 401);
        const id1 = (await db.query(`SELECT pk_id_usuario AS id FROM ${S}.usuarios_api WHERE ds_login = $1`, [u1])).rows[0].id;
        r = await chamar(`/api/users/${id1}/newPassword`, { method: 'POST', auth: M, body: { password: SENHA_MASTER } });
        ok('master define nova senha', r.status === 200 && (await login(u1, SENHA_MASTER)).status === 200);
        ok('senha do master é provisória (vencida)', (await login(u1, SENHA_MASTER)).j.passwordExpired === true);
        // o resto do teste usa essa senha como se o usuário já tivesse trocado
        await db.query(`UPDATE ${S}.usuarios_api SET dt_senha = NOW() WHERE pk_id_usuario = $1`, [id1]);

        console.log('\n2) senhas antigas entram e são regravadas');
        for (const [tipo, gerar] of [['sha256 puro', sha], ['pbkdf2_sha256', pbkdf2Antigo]]) {
            const u = `teste.antigo.${tipo.slice(0, 6)}.${sufixo}`, s = 'Antiga123', h = gerar(s);
            criados.push(u);
            await db.query(`INSERT INTO ${S}.usuarios_api (ds_login, ds_senha, ds_tenant) VALUES ($1,$2,'acme')`, [u, h]);
            ok(`${tipo}: errada recusada`, (await login(u, 'Antiga124')).status === 401);
            ok(`${tipo}: errada não regrava`, (await guardada(u)).ds_senha === h);
            ok(`${tipo}: certa entra`, (await login(u, s)).status === 200);
            const g = await guardada(u);
            ok(`${tipo}: regravada em Argon2id`, ARGON.test(g.ds_senha) && g.ds_senha_off == null, String(g.ds_senha).slice(0, 30));
            ok(`${tipo}: entra de novo depois da regravação`, (await login(u, s)).status === 200);
        }

        console.log('\n3) /api/sync/admins (aparelho)');
        const outro = `teste.outro.cliente.${sufixo}`;
        criados.push(outro);
        await db.query(`INSERT INTO ${S}.usuarios_api (ds_login, ds_senha, ds_tenant, ck_master) VALUES ($1,$2,'empresa2',true)`, [outro, sha('Outra123')]);
        r = await chamar('/api/sync/admins', { auth: 'Device ' + dev });
        // contrato novo de pessoas (docs/contrato/persons.md): a lista vem direto, sem { ok, items }
        ok('responde', r.status === 200 && Array.isArray(r.j), JSON.stringify(r.j).slice(0, 120));
        const items = Array.isArray(r.j) ? r.j : [];
        ok('não manda master de outro cliente', !items.some(x => x.login === outro));
        const tenants = (await db.query(`SELECT ds_login, ds_tenant FROM ${S}.usuarios_api WHERE ds_login = ANY($1)`, [items.map(x => x.login)])).rows;
        ok('só usuários do cliente do aparelho', tenants.length === items.length && tenants.every(x => x.ds_tenant === 'acme'), tenants.map(x => x.ds_tenant).join(','));
        // revisão N6 (05/11/2026): nenhum verificador de senha vai ao aparelho — só o login
        ok('aparelho recebe o login do usuário da base', items.some(x => x.login === u1));
        ok('nenhum verificador de senha vai ao aparelho', items.every(x => Object.keys(x).join() === 'login'), JSON.stringify(items[0] || {}));

        console.log('\n4) token só no cabeçalho');
        r = await chamar('/api/auth/me?token=' + tok);
        ok('?token= recusado', r.status === 401, String(r.status));
        ok('cabeçalho aceito', (await chamar('/api/auth/me', { auth: M })).status === 200);
        const t2 = (await login(u1, SENHA_MASTER)).j.token;
        await fetch(JAVA + '/api/auth/logout?token=' + t2, { method: 'POST' });
        ok('logout com ?token= não derruba a sessão', (await chamar('/api/auth/me', { auth: 'Bearer ' + t2 })).status === 200);
        await chamar('/api/auth/logout', { method: 'POST', auth: 'Bearer ' + t2 });
        ok('logout pelo cabeçalho derruba', (await chamar('/api/auth/me', { auth: 'Bearer ' + t2 })).status === 401);

        console.log('\n5) NR-1 desligado por padrão');
        // responsável fictício (CPF de teste válido): ligar e desligar exigem nome, CPF e, para ligar, o aceite do termo
        // contrato novo (docs/contrato/nr1.md): active, legalBasis, responsibleName, responsibleCpf, termAccepted
        const RESP = { responsibleName: 'Responsavel Teste Ficticio', responsibleCpf: '529.982.247-25', termAccepted: true };
        const p = (await db.query(`SELECT p.pk_id_hs_tb_01170 AS pk, p.fk_empr_hs_tb_01170 AS emp FROM ${T}.hs_tb_01170 p WHERE p.fk_empr_hs_tb_01170 IS NOT NULL ORDER BY 1 LIMIT 1`)).rows[0];
        await db.query(`DELETE FROM ${T}.nr1_empresas_api`).catch(() => {});
        r = await chamar('/api/nr1/companies', { auth: M });
        ok('lista as empresas, todas desligadas', r.status === 200 && r.j.items.length > 0 && r.j.items.every(x => x.active === false) && r.j.canChange === true, `${(r.j.items || []).length} empresas`);
        const leitura = () => chamar('/api/nr1/reading', { method: 'POST', auth: M, body: { readings: [{ serial: 'TESTE:' + sufixo, employeeId: p.pk, mouthCurveRel: 0.001 }] } });
        r = await leitura();
        ok('leitura de empresa desligada não passa', r.j.items && r.j.items['TESTE:' + sufixo].saved === false && r.j.items['TESTE:' + sufixo].reason === 'NR-1 desligado para a empresa', JSON.stringify(r.j.items));
        r = await chamar(`/api/nr1/person?personId=${p.pk}&from=2026-01-01&to=2026-12-31`, { auth: M });
        ok('/person de empresa desligada dá 403', r.status === 403, String(r.status));
        r = await chamar(`/api/nr1/companies/${p.emp}`, { method: 'PUT', auth: M, body: { active: true } });
        // regra de negócio: 422 (era 400), mesma mensagem
        ok('ligar sem base legal é recusado', r.status === 422 && /base legal/.test(r.j.message), JSON.stringify(r.j));
        const naoMaster = (await login(u1, SENHA_MASTER)).j.token;
        r = await chamar(`/api/nr1/companies/${p.emp}`, { method: 'PUT', auth: 'Bearer ' + naoMaster, body: { active: true, legalBasis: 'teste de base legal' } });
        ok('quem não é master não liga', r.status === 403, String(r.status));
        r = await chamar(`/api/nr1/companies/${p.emp}`, { method: 'PUT', auth: M, body: { active: true, legalBasis: 'Teste automático: base legal fictícia', ...RESP } });
        ok('master liga com base legal', r.status === 200, JSON.stringify(r.j));
        const c = (await db.query(`SELECT ck_ativo, ds_base_legal, ds_alterado_por FROM ${T}.nr1_empresas_api WHERE fk_empresa = $1`, [p.emp])).rows[0];
        ok('registra quem e por quê', c && c.ck_ativo && c.ds_alterado_por === 'admin' && /fictícia/.test(c.ds_base_legal));
        r = await leitura();
        ok('ligada: a leitura passa pela chave (aqui recusada só por estar incompleta)', r.j.items['TESTE:' + sufixo].reason === 'leitura incompleta', JSON.stringify(r.j.items));
        r = await chamar(`/api/nr1/companies/${p.emp}`, { method: 'PUT', auth: M, body: { active: false, ...RESP } });
        ok('master desliga', r.status === 200 && (await leitura()).j.items['TESTE:' + sufixo].reason === 'NR-1 desligado para a empresa');

        console.log('\n5b) Configurações → NR-1 (todas as bases) e o app só mede quem está ligado');
        r = await chamar('/api/nr1/keys', { auth: M });
        const B0 = (Array.isArray(r.j) ? r.j : []).find(b => b.ids.includes('acme'));
        ok('lista as bases com as empresas e as batidas de hoje', r.status === 200 && B0 && B0.companies.length > 0 && B0.companies.every(e => 'punchesToday' in e && 'employees' in e), JSON.stringify((Array.isArray(r.j) ? r.j : []).map(b => b.name)));
        ok('bases que dividem o schema aparecem juntas', B0 && B0.ids.includes('empresa2'), B0 && B0.name);
        ok('quem não é master não vê', (await chamar('/api/nr1/keys', { auth: 'Bearer ' + (await login(u1, SENHA_MASTER)).j.token })).status === 403);
        ok('ligar sem base legal é recusado (todas as bases)', (await chamar(`/api/nr1/keys/acme/${p.emp}`, { method: 'PUT', auth: M, body: { active: true } })).status === 422);
        ok('base inexistente dá 404', (await chamar(`/api/nr1/keys/nada/${p.emp}`, { method: 'PUT', auth: M, body: { active: false, ...RESP } })).status === 404);
        const vinc = async () => { const f = await chamar('/api/sync/faces', { auth: 'Device ' + dev }); return (Array.isArray(f.j) ? f.j : []).flatMap(i => i.links || []); }; // contrato novo: links[].{employeeId, nr1}
        let vs = await vinc();
        // a cópia anonimizada não tem rostos: sem vínculos no /sync/faces, as duas conferências do app ficam de fora
        const semRosto = vs.length === 0;
        if (semRosto) console.log('  --   app: a cópia anonimizada não tem rostos (conferência dos vínculos pulada)');
        else ok('desligada: o app recebe nr1=false em todos os vínculos (ponto normal)', vs.every(v => v.nr1 === false), `${vs.length} vínculos`);
        r = await chamar(`/api/nr1/keys/acme/${p.emp}`, { method: 'PUT', auth: M, body: { active: true, legalBasis: 'Teste automático: base legal fictícia', ...RESP } });
        ok('liga uma empresa pela tela de Configurações', r.status === 200, JSON.stringify(r.j));
        const daEmp = new Set((await db.query(`SELECT pk_id_hs_tb_01170::text AS pk FROM ${T}.hs_tb_01170 WHERE fk_empr_hs_tb_01170 = $1`, [p.emp])).rows.map(x => x.pk));
        vs = await vinc();
        if (!semRosto) ok('ligada: só os vínculos dessa empresa recebem nr1=true', vs.some(v => v.nr1) && vs.every(v => v.nr1 === daEmp.has(String(v.employeeId))), `${vs.filter(v => v.nr1).length} ligados`);
        r = await chamar('/api/nr1/keys/acme/all', { method: 'PUT', auth: M, body: { active: false, ...RESP } });
        ok('desliga todas as empresas da base', r.status === 200 && r.j.companies > 0 && (await vinc()).every(v => v.nr1 === false), JSON.stringify(r.j));

        console.log('\n6) autenticador (2 fatores)');
        const s6 = (await login(u1, SENHA_MASTER)).j.token, U = 'Bearer ' + s6;
        r = await chamar('/api/auth/mfa', { auth: U });
        ok('começa desligado e não obrigatório', r.status === 200 && r.j.enabled === false && r.j.required === false, JSON.stringify(r.j));
        ok('iniciar com a senha errada é recusado', (await chamar('/api/auth/mfa/start', { method: 'POST', auth: U, body: { password: 'x' } })).status === 422);
        r = await chamar('/api/auth/mfa/start', { method: 'POST', auth: U, body: { password: SENHA_MASTER } });
        const seg = r.j.secret;
        ok('iniciar devolve a chave e o otpauth://', r.status === 200 && /^[A-Z2-7]{32}$/.test(seg || '') && /^otpauth:\/\/totp\/PROJECT_ERP%20Lite:/.test(r.j.uri), r.j.uri);
        ok('ainda não pede código no login', (await login(u1, SENHA_MASTER)).status === 200);
        ok('ativar com código errado é recusado', (await chamar('/api/auth/mfa/activate', { method: 'POST', auth: U, body: { code: '000000' } })).status === 422);
        const agora = Math.floor(Date.now() / 30000);
        r = await chamar('/api/auth/mfa/activate', { method: 'POST', auth: U, body: { code: totp(seg, agora) } });
        ok('ativar com o código certo', r.status === 200, JSON.stringify(r.j));
        const gm = (await db.query(`SELECT ck_mfa, ds_mfa_segredo, ds_mfa_pendente FROM ${S}.usuarios_api WHERE ds_login = $1`, [u1])).rows[0];
        ok('segredo cifrado no banco (nada da chave em claro)', gm.ck_mfa && /^v1:/.test(gm.ds_mfa_segredo) && !gm.ds_mfa_segredo.includes(seg) && gm.ds_mfa_pendente === null);
        r = await login(u1, SENHA_MASTER);
        ok('senha sozinha não entra: pede o código', r.status === 401 && r.j.code === 'MFA_CODE_REQUIRED' && !r.j.token, JSON.stringify(r.j));
        r = await chamar('/api/auth/login', { method: 'POST', body: { username: u1, password: SENHA_MASTER, code: '123456' } });
        ok('código errado é recusado', r.status === 401 && r.j.code === 'MFA_CODE_INVALID');
        r = await chamar('/api/auth/login', { method: 'POST', body: { username: u1, password: 'Errada999', code: totp(seg, agora + 1) } });
        ok('senha errada com código certo é recusada (e não queima o código)', r.status === 401 && r.j.code === 'INVALID_CREDENTIALS');
        r = await chamar('/api/auth/login', { method: 'POST', body: { username: u1, password: SENHA_MASTER, code: totp(seg, agora) } });
        ok('o código já usado no cadastro não entra de novo', r.status === 401);
        r = await chamar('/api/auth/login', { method: 'POST', body: { username: u1, password: SENHA_MASTER, code: totp(seg, agora + 1) } });
        ok('senha + código novo entra', r.status === 200 && !!r.j.token, JSON.stringify(r.j).slice(0, 80));
        r = await chamar('/api/auth/login', { method: 'POST', body: { username: u1, password: SENHA_MASTER, code: totp(seg, agora + 1) } });
        ok('o mesmo código não entra duas vezes', r.status === 401);
        ok('desligar exige o código', (await chamar('/api/auth/mfa/disable', { method: 'POST', auth: U, body: { password: SENHA_MASTER, code: '000000' } })).status === 422);
        ok('quem não é master não desliga o de outro', (await chamar(`/api/users/${id1}/disableMfa`, { method: 'POST', auth: U })).status === 403);
        r = await chamar(`/api/users/${id1}/disableMfa`, { method: 'POST', auth: M });
        ok('master desliga (celular perdido)', r.status === 200, JSON.stringify(r.j));
        ok('e derruba as sessões do usuário', (await chamar('/api/auth/me', { auth: U })).status === 401);
        ok('depois entra só com a senha', (await login(u1, SENHA_MASTER)).status === 200);

        console.log('\n7) auditoria da Maya');
        const pergunta = 'teste de auditoria ' + sufixo;
        await fetch(JAVA + '/api/ai/chat', { method: 'POST', headers: { 'Content-Type': 'application/json', Authorization: M }, body: JSON.stringify({ messages: [{ role: 'user', content: pergunta }] }) }).then(x => x.text());
        await new Promise(ok => setTimeout(ok, 800));
        const au = (await db.query(`SELECT ds_login, ds_pergunta, ds_resposta, ck_erro FROM ${S}.ia_auditoria_api WHERE ds_pergunta = $1`, [pergunta])).rows[0];
        ok('a conversa com a Maya fica registrada (quem, pergunta, resposta)', au && au.ds_login === 'admin' && !!au.ds_resposta, JSON.stringify(au));
        const apagou = await db.query(`DELETE FROM ${S}.ia_auditoria_api WHERE ds_pergunta = $1`, [pergunta]).then(() => true, () => false);
        ok('a auditoria da Maya não pode ser apagada', !apagou);
    } finally {
        await db.query(`DELETE FROM ${S}.sessoes_api WHERE ds_token = $1 OR ds_login = ANY($2)`, [hash(tok), criados]).catch(() => {});
        await db.query(`DELETE FROM ${S}.dispositivos_api WHERE ds_token = $1`, [hash(dev)]).catch(() => {});
        await db.query(`DELETE FROM ${S}.usuarios_api WHERE ds_login = ANY($1)`, [criados]).catch(() => {});
        await db.query(`DELETE FROM ${T}.nr1_empresas_api`).catch(() => {});
        await db.end();
    }
    console.log(falhas ? `\n${falhas} FALHA(S)\n` : '\nRevisão: tudo certo.\n');
    process.exit(falhas ? 1 : 0);
})().catch(e => { console.error('erro:', e); process.exit(2); });
