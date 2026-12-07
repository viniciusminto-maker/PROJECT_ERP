// Sessão do painel em cookie HttpOnly + anti-CSRF (BFF, revisão de 29/10/2026) e CSP estrita no index.html
'use strict';
const { SENHA_1, SENHA_2 } = require('../senhas');
const cookies = h => (h.getSetCookie ? h.getSetCookie() : [h.get('set-cookie') || '']).filter(Boolean);
const valor = (lista, nome) => { for (const c of lista) { const m = c.match(new RegExp('^' + nome + '=([^;]*)')); if (m) return m[1]; } return ''; };
module.exports = {
  nome: 'Sessão do painel em cookie (HttpOnly, CSRF) e CSP',
  async rodar(t) {
    const login = 'teste.cookie' + Date.now().toString(36), s1 = SENHA_1, s2 = SENHA_2;
    await t.api('POST', '/api/users', { login, tenant: 'acme', password: s1 });
    let L = await t.api('POST', '/api/auth/login', { username: login, password: s1 }, { token: null });
    await t.api('POST', '/api/auth/changePassword', { currentPassword: s1, newPassword: s2 }, { token: L.j.token });

    L = await t.api('POST', '/api/auth/login', { username: login, password: s2 }, { token: null, headers: { 'X-Client': 'panel' } });
    const ck = cookies(L.h), s = valor(ck, 'projecterp_s'), r = valor(ck, 'projecterp_r'), x = valor(ck, 'projecterp_csrf');
    t.ok(L.s === 200 && !L.j.token && !L.j.refreshToken, 'login do painel não devolve o token no corpo', L.j);
    t.ok(s && r && x && ck.some(c => /^projecterp_s=.*HttpOnly/i.test(c) && /SameSite=Strict/i.test(c)) && !ck.some(c => /^projecterp_csrf=.*HttpOnly/i.test(c)),
      'cookies: sessão e refresh HttpOnly/SameSite=Strict, CSRF legível', ck.map(c => c.replace(/=[^;]+/, '=…')));
    const cab = { Cookie: `projecterp_s=${s}` };
    let q = await t.api('GET', '/api/auth/me', null, { token: null, headers: cab });
    t.ok(q.s === 200 && q.j.username === login, 'leitura com o cookie', q.s);
    q = await t.api('POST', '/api/auth/changePassword', { currentPassword: 'x', newPassword: 'y' }, { token: null, headers: cab });
    t.ok(q.s === 403 && q.j.code === 'CSRF' && /CSRF/.test(q.j.message || ''), 'escrita sem X-CSRF é recusada (403)', q.s);
    q = await t.api('POST', '/api/auth/changePassword', { currentPassword: 'x', newPassword: 'y' }, { token: null, headers: { ...cab, 'X-CSRF': 'f'.repeat(64) } });
    t.ok(q.s === 403, 'X-CSRF de outra sessão é recusado', q.s);
    q = await t.api('POST', '/api/auth/changePassword', { currentPassword: 'errada', newPassword: 'Outra#Senha3' }, { token: null, headers: { ...cab, 'X-CSRF': x } });
    t.ok(q.s !== 403 && q.s !== 401, 'escrita com o X-CSRF certo passa (a rota responde)', q.s);
    q = await t.api('POST', '/api/auth/refresh', {}, { token: null, headers: { Cookie: `projecterp_r=${r}`, 'X-Client': 'panel' } });
    const s3 = valor(cookies(q.h), 'projecterp_s');
    t.ok(q.s === 200 && s3 && s3 !== s && !q.j.token, 'refresh pelo cookie troca a sessão sem expor o token', q.s);
    q = await t.api('POST', '/api/auth/logout', null, { token: null, headers: { Cookie: `projecterp_s=${s3}` } });
    const saiu = await t.api('GET', '/api/auth/me', null, { token: null, headers: { Cookie: `projecterp_s=${s3}` } });
    t.ok(q.s === 204 && cookies(q.h).some(c => /^projecterp_s=;.*Max-Age=0/i.test(c)) && saiu.s === 401, 'sair apaga os cookies e encerra a sessão', saiu.s);

    // N11: https da rede interna (certificado de teste); o cookie do painel por https sai com Secure
    const https = require('https'), amb = require('../ambiente');
    const pedir = (metodo, rota, corpo, cab = {}) => new Promise(ok => {
      const q2 = https.request({ host: '127.0.0.1', port: amb.PORTA_HTTPS, path: rota, method: metodo, rejectUnauthorized: false,
        headers: { 'Content-Type': 'application/json', ...cab } }, r2 => { let b = ''; r2.on('data', d => b += d); r2.on('end', () => ok({ s: r2.statusCode, h: r2.headers, b })); });
      q2.on('error', e => ok({ s: 0, erro: e.message })); if (corpo) q2.write(JSON.stringify(corpo)); q2.end();
    });
    const hs = await pedir('GET', '/api/health');
    t.ok(hs.s === 200, `API responde por https na porta interna ${amb.PORTA_HTTPS}`, hs.erro || hs.s);
    const lh = await pedir('POST', '/api/auth/login', { username: login, password: s2 }, { 'X-Client': 'panel' });
    const sc = [].concat(lh.h && lh.h['set-cookie'] || []);
    t.ok(lh.s === 200 && sc.length >= 3 && sc.every(c => /;\s*Secure/i.test(c)), 'por https os cookies do painel saem com Secure', [lh.s, sc.length]);

    // CSP: o index.html sai com a política e sem 'unsafe-inline' em script
    const html = await (await fetch(require('../ambiente').URL + '/')).text();
    const csp = (html.match(/http-equiv="Content-Security-Policy" content="([^"]+)"/) || [])[1] || '';
    const script = (csp.match(/script-src ([^;]+)/) || [])[1] || '';
    // painel TypeScript: script só do próprio site, nenhum bloco embutido (sem hash nem 'unsafe-inline')
    t.ok(csp && /'self'/.test(script) && !/unsafe-inline|unsafe-eval/.test(script) && /object-src 'none'/.test(csp), 'painel com CSP estrita (script só do próprio site)', csp.slice(0, 200));
  },
};
