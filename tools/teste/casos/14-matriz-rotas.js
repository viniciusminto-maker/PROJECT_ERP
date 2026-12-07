// Matriz rota × perfil (N18 da revisão de 29/10/2026): passa por TODAS as rotas da API (lidas do próprio jar) com
// 1) sem token, 2) token de aparelho, 3) usuário restrito pedindo dado de outra empresa.
// Rota nova que não entra na regra quebra o teste: ou ganha a proteção, ou entra de propósito numa das listas abaixo.
'use strict';
const { SENHA_1, SENHA_2 } = require('../senhas');
const path = require('path');
const { execFileSync } = require('child_process');

// rotas que respondem sem login (SecurityConfiguration.PUBLIC_ROUTES, @Secured(ROLE_ANONYMOUS))
const LIVRES = ['/api/health', '/api/version', '/api/auth/login', '/api/auth/refresh', '/api/auth/logout'];
// rotas que o aparelho (QR) alcança — o resto responde 403 para ele
const DO_APARELHO = [
  'GET /api/auth/me', 'GET /api/sync/faces', 'POST /api/sync/faces', 'POST /api/sync/punches', 'GET /api/clocking/day', 'GET /api/clocking/days', 'GET /api/clocking/period',
  'GET /api/app/timeCalculation', 'GET /api/app/timeCalculation/pdf', 'POST /api/sync/faces/sample', 'GET /api/app/documents', 'GET /api/app/documents/:signatureId',
  'POST /api/app/documents/:signatureId/sign', 'GET /api/app/messages', 'POST /api/app/messages/:id/read', 'POST /api/sync/faces/registration', 'POST /api/app/cpf',
  'GET /api/sync/admins', 'GET /api/app/ppe', 'POST /api/app/ppe/request', 'GET /api/app/ppe/photo/:id', 'GET /api/app/ppe/term/:id', 'GET /api/app/receipt',
  'GET /api/app/solicitations', 'POST /api/app/solicitations', 'POST /api/app/solicitations/:id/cancel', 'POST /api/app/credential',
  'POST /api/app/persons/manager', 'POST /api/app/persons/list', 'POST /api/app/persons/photo', 'POST /api/sync/faces/remove',   // PE-13: gestor de pessoas pelo rosto
];
// rotas sem filtro por empresa de propósito (dado do próprio usuário, ou só do master — que é barrado antes)
const SEM_EMPRESA = ['GET /api/auth/me', 'GET /api/auth/mfa'];

// "GET /api/x/:id(\d+)" -> chave sem o regex do parâmetro e caminho de exemplo (id que não existe)
const chave = r => r.method + ' ' + r.caminho.replace(/:(\w+)\([^)]*\)/g, ':$1');
// parâmetro com valores fixos (ex.: :item(photo|signature|file)) usa o primeiro valor, para a rota existir
const exemplo = c => c.replace(/:(\w+)(\(([^)]*)\))?/g, (m, n, g, re) => (re && /^[\w|]+$/.test(re) ? re.split('|')[0] : '999999999'));

function rotasDoJar(amb) {
  const jar = path.join(amb.RAIZ, 'java-api', 'target', 'projecterp-api.jar');
  // o RouteLister é ferramenta de teste (java-api/src/test): fica fora do jar e entra pelo loader.path
  const testes = path.join(amb.RAIZ, 'java-api', 'target', 'test-classes');
  const saida = execFileSync(amb.java(), ['-Dloader.main=com.projecterp.ponto.tools.RouteLister', '-Dloader.path=' + testes, '-cp', jar, 'org.springframework.boot.loader.launch.PropertiesLauncher'],
    { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'], cwd: amb.RAIZ });
  return saida.split(/\r?\n/).map(l => l.trim().match(/^(GET|POST|PUT|DELETE) (\/api\/\S+)$/)).filter(Boolean).map(m => ({ method: m[1], caminho: m[2] }));
}

module.exports = {
  nome: 'Matriz rota × perfil (sem token, aparelho, usuário de outra empresa)',
  async rodar(t) {
    const amb = require('../ambiente');
    const rotas = rotasDoJar(amb);
    t.ok(rotas.length > 200, `lista de rotas lida do jar (${rotas.length})`, rotas.length);
    const chaves = new Set(rotas.map(chave));
    const sumidas = [...DO_APARELHO, ...SEM_EMPRESA].filter(k => !chaves.has(k));
    t.ok(!sumidas.length, 'as listas deste teste só citam rotas que existem', sumidas);

    // 1) sem token: tudo 401, menos as livres
    let erradas = [];
    for (const r of rotas) {
      if (LIVRES.includes(r.caminho)) continue;
      const x = await t.api(r.method, exemplo(r.caminho), r.method === 'GET' ? null : {}, { token: null });
      if (x.s !== 401) erradas.push(`${chave(r)} -> ${x.s}`);
    }
    t.ok(!erradas.length, 'sem token: toda rota (fora login/saúde) responde 401', erradas);

    // 2) aparelho: só as rotas do app; o resto 403 antes de chegar na rota
    let r = await t.api('POST', '/api/devices', { name: 'Aparelho teste matriz', tenant: 'acme' });
    const dev = 'Device ' + r.j.qr?.deviceToken;
    erradas = [];
    const abertas = [];
    for (const x of rotas) {
      if (LIVRES.includes(x.caminho)) continue;
      const k = chave(x);
      if (DO_APARELHO.includes(k)) {
        if (x.method !== 'GET') continue;   // não grava nada de mentira; o GET basta para ver que abre
        const y = await t.api(x.method, exemplo(x.caminho), null, { token: dev });
        if (y.s === 401 || y.s === 403) abertas.push(`${k} -> ${y.s}`);
        continue;
      }
      const y = await t.api(x.method, exemplo(x.caminho), x.method === 'GET' ? null : {}, { token: dev });
      if (y.s !== 403) erradas.push(`${k} -> ${y.s}`);
    }
    t.ok(!erradas.length, 'aparelho: fora das rotas do app, toda rota responde 403', erradas);
    t.ok(!abertas.length, 'aparelho: as rotas do app abrem para ele', abertas);

    // 3) usuário restrito à empresa A pedindo a empresa B (na URL e no corpo): 403 em toda rota com filtro por empresa
    const emps = (await t.db.query(`SELECT fk_empr_hs_tb_01170 AS e FROM hs_tb_01170 WHERE COALESCE(ck_excl_01170,false) = false AND fk_empr_hs_tb_01170 IS NOT NULL
      GROUP BY 1 ORDER BY count(*) DESC LIMIT 2`)).rows;
    if (emps.length < 2) return t.ok(false, 'a cópia precisa de duas empresas com colaboradores');
    const [minha, outra] = emps.map(x => x.e);
    const login = 'teste.matriz' + Date.now().toString(36), s1 = SENHA_1, s2 = SENHA_2;
    r = await t.api('POST', '/api/users', { login, tenant: 'acme', password: s1, companyIds: [minha] });
    const L = await t.api('POST', '/api/auth/login', { username: login, password: s1 }, { token: null });
    await t.api('POST', '/api/auth/changePassword', { currentPassword: s1, newPassword: s2 }, { token: L.j.token });
    const tk = L.j.token;
    erradas = [];
    const semEmpresa = [];
    for (const x of rotas) {
      if (LIVRES.includes(x.caminho)) continue;
      const k = chave(x);
      if (/^POST \/api\/auth\/(changePassword|switchTenant|mfa)/.test(k)) continue;   // mexem na própria sessão; cobertas em 02 e no teste de senhas
      // ml-7: as rotas já migradas para o Spring leem a empresa como companyId (contrato novo); as antigas, como empresa
      const y = await t.api(x.method, exemplo(x.caminho) + '?empresa=' + outra + '&companyId=' + outra, x.method === 'GET' ? null : { empresa: outra, companyId: outra }, { token: tk });
      if (y.s === 403) continue;
      if (SEM_EMPRESA.includes(k)) continue;
      semEmpresa.push(`${k} -> ${y.s}`);
    }
    t.ok(!semEmpresa.length, 'usuário restrito: pedir outra empresa dá 403 em toda rota (fora as de dado próprio)', semEmpresa);
  },
};
