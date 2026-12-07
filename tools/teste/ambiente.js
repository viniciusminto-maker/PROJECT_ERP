// Ambiente dos testes automáticos: cópia ANONIMIZADA do banco local + API Java numa porta só de teste.
// Nada roda no banco de verdade: o nome da cópia é fixo (projecterp_teste_auto) e é conferido antes de qualquer coisa.
'use strict';
const path = require('path'), fs = require('fs'), os = require('os'), crypto = require('crypto');
const { execFileSync, spawn } = require('child_process');
const RAIZ = path.resolve(__dirname, '..', '..');
process.chdir(RAIZ);
require(path.join(RAIZ, 'node_modules', 'dotenv')).config({ path: path.join(RAIZ, '.env') });
const { Pool } = require(path.join(RAIZ, 'node_modules', 'pg'));
const { MASTER } = require(path.join(RAIZ, 'dbconfig'));

const DB = 'projecterp_teste_auto';
const PORTA = Number(process.env.TESTE_PORTA || 3299);
const URL = 'http://127.0.0.1:' + PORTA;
// porta de administração (bases de clientes) da API de teste
const PORTA_ADMIN = PORTA + 100, URL_ADMIN = 'http://127.0.0.1:' + PORTA_ADMIN;
// https da rede interna (N11) da API de teste
const PORTA_HTTPS = PORTA + 200;
if (DB === MASTER.database) throw new Error('o banco de teste não pode ser o banco de verdade');

// binários do PostgreSQL: PG_BIN, o PATH ou a instalação padrão do Windows
function pgBin(nome) {
  const exe = process.platform === 'win32' ? nome + '.exe' : nome;
  const cands = [process.env.PG_BIN && path.join(process.env.PG_BIN, exe)];
  if (process.platform === 'win32') {
    const base = 'C:/Program Files/PostgreSQL';
    if (fs.existsSync(base)) for (const v of fs.readdirSync(base).sort().reverse()) cands.push(path.join(base, v, 'bin', exe));
  }
  for (const c of cands) if (c && fs.existsSync(c)) return c;
  return exe;   // no PATH
}
function java() {
  const cands = [process.env.JAVA_HOME && path.join(process.env.JAVA_HOME, 'bin', 'java'), 'C:/SCRIPT/tools/jdk-25.0.5+8/bin/java'];
  for (const c of cands) if (c && (fs.existsSync(c) || fs.existsSync(c + '.exe'))) return c;
  return 'java';
}
const pgEnv = () => ({ ...process.env, PGPASSWORD: MASTER.password, PGHOST: MASTER.host, PGPORT: String(MASTER.port), PGUSER: MASTER.user });
const novoPool = () => new Pool({ host: MASTER.host, port: MASTER.port, user: MASTER.user, password: MASTER.password, database: DB, options: `-c search_path=${SCHEMA_BASE},public` });

async function apagarCopia() {
  const p = new Pool({ host: MASTER.host, port: MASTER.port, user: MASTER.user, password: MASTER.password, database: 'postgres' });
  try { await p.query(`DROP DATABASE IF EXISTS ${DB} WITH (FORCE)`); } finally { await p.end(); }
}

/** cópia do banco local + anonimização (tools/anonimizar-copia.sql) */
async function criarCopia(log) {
  await apagarCopia();
  const env = pgEnv(), arq = path.join(os.tmpdir(), DB + '.dump');
  execFileSync(pgBin('createdb'), [DB], { env, stdio: 'ignore' });
  execFileSync(pgBin('pg_dump'), ['-Fc', '-f', arq, MASTER.database], { env, stdio: 'ignore' });
  try { execFileSync(pgBin('pg_restore'), ['--no-owner', '-d', DB, arq], { env, stdio: 'ignore' }); } catch { /* FKs antigas: avisos */ }
  fs.rmSync(arq, { force: true });
  const p = novoPool();
  try {
    await p.query(fs.readFileSync(path.join(RAIZ, 'tools', 'anonimizar-copia.sql'), 'utf8'));
    const reais = (await p.query("SELECT count(*)::int n FROM hs_tb_01170 WHERE ds_nome_hs_tb_01170 NOT LIKE 'COLABORADOR %'")).rows[0].n;
    if (reais) throw new Error(`a anonimização deixou ${reais} nome(s) real(is): teste interrompido`);
    log(`cópia anonimizada pronta (${DB})`);
  } finally { await p.end(); }
}

/*
 * Banco SINTÉTICO (revisão N18): schema do repositório (migracao/pg) + tools/teste/sintetico.sql, sem nenhum dado real.
 * É o que o CI usa (npm test -- --sintetico): o servidor do GitHub não tem banco do cliente e não deve ter.
 */
async function criarSintetica(log) {
  await apagarCopia();
  const adm = new Pool({ host: MASTER.host, port: MASTER.port, user: MASTER.user, password: MASTER.password, database: 'postgres' });
  try { await adm.query(`CREATE DATABASE ${DB}`); } finally { await adm.end(); }
  const p = new Pool({ host: MASTER.host, port: MASTER.port, user: MASTER.user, password: MASTER.password, database: DB, max: 1 });
  const c = await p.connect();
  const pg = path.join(RAIZ, 'migracao', 'pg'), ler = f => fs.readFileSync(f, 'utf8').replace(/^﻿/, '');
  try {
    await c.query(`CREATE SCHEMA IF NOT EXISTS ${SCHEMA_BASE}; ALTER DATABASE ${DB} SET search_path = ${SCHEMA_BASE}, public; SET search_path = ${SCHEMA_BASE}, public`);
    await c.query(ler(path.join(RAIZ, 'deploy', 'sql', 'prerequisito-banco.sql'))); // uma vez por banco (superusuário)
    for (const f of ['00_compat.sql', '01_tables.sql', '03_constraints.sql']) await c.query(ler(path.join(pg, f)));
    // rotinas na ordem de dependência (migracao/levels.json), como o 06_aplicar_rotinas.py
    const niveis = Object.fromEntries(Object.entries(JSON.parse(ler(path.join(RAIZ, 'migracao', 'levels.json')))).map(([k, v]) => [k.toLowerCase(), v]));
    const arqs = fs.readdirSync(path.join(pg, 'modules')).filter(f => f.toLowerCase().endsWith('.sql'))
      .sort((a, b) => ((niveis[a.slice(0, -4).toLowerCase()] ?? 99) - (niveis[b.slice(0, -4).toLowerCase()] ?? 99)) || a.toLowerCase().localeCompare(b.toLowerCase()));
    const falhas = [];
    for (const f of arqs) {
      try { await c.query(ler(path.join(pg, 'modules', f))); } catch (e) { falhas.push(`${f}: ${e.message}`); }
    }
    if (falhas.length) throw new Error(`${falhas.length} rotina(s) do repositório não instalam:\n  ` + falhas.slice(0, 10).join('\n  '));
    await c.query(ler(path.join(__dirname, 'sintetico.sql')));
    const n = (await c.query('SELECT count(*)::int n FROM hs_tb_01170')).rows[0].n;
    log(`banco sintético pronto (${DB}): schema do repositório, ${arqs.length} rotinas, ${n} colaboradores fictícios`);
  } finally { c.release(); await p.end(); }
}

/*
 * Depois da API no ar, no banco sintético: o admin que a API acabou de criar nasce com a senha vencida (instalação nova)
 * e as tabelas da base (log_api, migrações) só nascem no 1º acesso — na cópia anonimizada tudo isso já existia.
 */
async function prepararSintetica(db, token, log) {
  await db.query(`UPDATE "${MASTER.schema}".usuarios_api SET dt_senha = now() WHERE ds_login = 'admin'`);
  const h = { headers: { Authorization: 'Bearer ' + token } };
  await fetch(URL + '/api/solicitations', h).catch(() => {});
  await fetch(URL + '/api/fiscal/reps', h).catch(() => {});   // tabelas do REP-P (afd_repp_api)
  // EPI: um estoque e um material pela própria API (o teste de estoque precisa de um material que controla estoque)
  const post = (rota, corpo) => fetch(URL + rota, { method: 'POST', headers: { ...h.headers, 'Content-Type': 'application/json' }, body: JSON.stringify(corpo) }).catch(() => {});
  // ml-7: contrato novo (docs/contrato/ppe.md)
  await post('/api/ppe/warehouse', { code: 'ALM1', description: 'ESTOQUE TESTE', active: true });
  await post('/api/ppe/materials', { code: 'MAT1', description: 'LUVA TESTE', type: 'EPI', replacementDays: 90 });
  // terceira base (o teste de cancelar/ativar mexe nela): aponta para o mesmo banco sintético
  await db.query(`INSERT INTO "${MASTER.schema}".tenants_api (ds_tenant, ds_label, ds_database, ds_schema) VALUES ('teste3', 'Base teste 3', $1, $2) ON CONFLICT DO NOTHING`, [DB, SCHEMA_BASE]);
  for (let i = 0; i < 40; i++) {   // a API relê as bases a cada 30 s
    const b = await fetch(URL_ADMIN + '/api/admin/tenants', h).then(r => r.json()).catch(() => ({}));
    if ((b.items || []).some(x => x.id === 'teste3')) break;
    await new Promise(r => setTimeout(r, 1000));
  }
  for (let i = 0; i < 30; i++) {
    if ((await db.query("SELECT to_regclass('log_api') AS a, to_regclass('migracoes_base_api') AS b")).rows.every(r => r.a && r.b)) break;
    await new Promise(r => setTimeout(r, 1000));
  }
  log('admin liberado e tabelas da base criadas pela API');
}

/** sobe a API (jar já gerado) contra a cópia; devolve o processo */
async function subirApi(log, extra = {}) {
  const jar = path.join(RAIZ, 'java-api', 'target', 'projecterp-api.jar');
  if (!fs.existsSync(jar)) throw new Error('gere o jar antes: java-api/mvnw package (ou npm test sem --rapido)');
  const env = { ...process.env, PORT: String(PORTA), ADMIN_PORT: String(PORTA_ADMIN), MFA_MASTER: '0', LOG_FORMATO: 'texto',
    MFA_CHAVE: crypto.randomBytes(32).toString('base64'),
    // admin novo (banco sintético): senha aleatória pelo .env, para a API não gravar admin-senha-inicial.txt na pasta do projeto
    ADMIN_SENHA_INICIAL: 'T#' + crypto.randomBytes(18).toString('base64url'), PG_DB_MASTER: DB, PG_DB_ACME: DB, PG_DB_EMPRESA2: DB, ...extra };
  // https interno (N11): certificado de teste gerado na hora pelo keytool, na porta PORTA+200
  const p12 = path.join(os.tmpdir(), 'projecterp-teste-https.p12'), senhaP12 = crypto.randomBytes(12).toString('hex');
  try {
    fs.rmSync(p12, { force: true });
    execFileSync(java().replace(/java$/, 'keytool'), ['-genkeypair', '-alias', 'projecterp', '-keyalg', 'RSA', '-keysize', '2048', '-validity', '2',
      '-dname', 'CN=PROJECT_ERP teste', '-ext', 'SAN=ip:127.0.0.1', '-storetype', 'PKCS12', '-keystore', p12, '-storepass', senhaP12], { stdio: 'ignore' });
    Object.assign(env, { HTTPS_INTERNO_P12: p12, HTTPS_INTERNO_SENHA: senhaP12, HTTPS_INTERNO_PORT: String(PORTA_HTTPS) });
  } catch { log('(keytool não encontrado: https interno fora do teste)'); }
  const saida = fs.openSync(path.join(os.tmpdir(), 'projecterp-teste-api.log'), 'w');
  const p = spawn(java(), ['-jar', jar], { cwd: RAIZ, env, stdio: ['ignore', saida, saida] });
  for (let i = 0; i < 120; i++) {
    try { const r = await fetch(URL + '/api/health'); if (r.ok) { log(`API de teste no ar (porta ${PORTA})`); return p; } } catch {}
    if (p.exitCode != null) break;
    await new Promise(r => setTimeout(r, 1000));
  }
  p.kill();
  throw new Error('a API de teste não subiu: veja ' + path.join(os.tmpdir(), 'projecterp-teste-api.log'));
}

/*
 * Papéis do banco como no servidor (revisão N5/N9): master num schema próprio, um papel de login para o master e outro para a
 * base, trilhas só SELECT/INSERT. Usa o MESMO deploy/linux/papeis.sql do servidor. Devolve o .env extra da API de teste.
 * Os papéis de teste (projecterp_teste_*) são do cluster local; a senha é nova a cada rodada.
 */
const SCHEMA_BASE = MASTER.schema, SCHEMA_MASTER_TESTE = 'projecterp_master';
const PAPEIS = {};   // senhas desta rodada (só se aplicarPapeis rodou)
/** conexão com o papel da base (como a API no servidor) */
const poolPapelBase = () => new Pool({ host: MASTER.host, port: MASTER.port, user: 'projecterp_teste_base', password: PAPEIS.base, database: DB, max: 1, options: `-c search_path=${SCHEMA_BASE},public` });
async function aplicarPapeis(log, reaplicar = false) {
  const sql = fs.readFileSync(path.join(RAIZ, 'deploy', 'linux', 'papeis.sql'), 'utf8');
  const sm = crypto.randomBytes(18).toString('hex'), sb = crypto.randomBytes(18).toString('hex');
  const c = new Pool({ host: MASTER.host, port: MASTER.port, user: MASTER.user, password: MASTER.password, database: DB, max: 1 });
  const cli = await c.connect();
  try {
    await cli.query(sql);
    // reaplicar: como o projecterp-papeis.sh depois da publicação (tabelas que a API criou ao subir), sem trocar senha
    for (const q of [
      ...(reaplicar ? [] : [['SELECT pg_temp.projecterp_papel($1, $2)', ['projecterp_teste_master', sm]], ['SELECT pg_temp.projecterp_papel($1, $2)', ['projecterp_teste_base', sb]]]),
      ['SELECT pg_temp.projecterp_separar_master($1, $2) AS r', [SCHEMA_BASE, SCHEMA_MASTER_TESTE]],
      ['SELECT pg_temp.projecterp_aplicar($1, $2, $3) AS r', [SCHEMA_MASTER_TESTE, 'projecterp_teste_master', 'projecterp_teste_dono']],
      ['SELECT pg_temp.projecterp_aplicar($1, $2, $3) AS r', [SCHEMA_BASE, 'projecterp_teste_base', 'projecterp_teste_dono']],
    ]) { const r = await cli.query(q[0], q[1]); if (r.rows[0] && r.rows[0].r) log(r.rows[0].r); }
  } finally { cli.release(); await c.end(); }
  if (reaplicar) return {};
  PAPEIS.base = sb; PAPEIS.master = sm;
  MASTER.schema = SCHEMA_MASTER_TESTE;   // os testes e o teste-senhas passam a achar usuários/sessões no schema novo
  process.env.PG_SCHEMA_MASTER = SCHEMA_MASTER_TESTE;
  return { PG_SCHEMA_MASTER: SCHEMA_MASTER_TESTE, PG_USER_MASTER: 'projecterp_teste_master', PG_PASSWORD_MASTER: sm,
    PG_USER_ACME: 'projecterp_teste_base', PG_PASSWORD_ACME: sb, PG_USER_EMPRESA2: 'projecterp_teste_base', PG_PASSWORD_EMPRESA2: sb };
}

const hash = s => crypto.createHash('sha256').update(s).digest('hex');
/** sessão do admin na cópia (2 h), só para os testes */
async function sessaoAdmin(db) {
  const t = crypto.randomBytes(48).toString('hex');
  await db.query(`INSERT INTO "${MASTER.schema}".sessoes_api (ds_token, ds_refresh, ds_login, ds_tenant, dt_expira, dt_refresh_exp)
    VALUES ($1, $2, 'admin', 'acme', now() + interval '2 hours', now() + interval '2 hours')`, [hash(t), hash(crypto.randomBytes(48).toString('hex'))]);   // no banco só o hash
  return t;
}

module.exports = { RAIZ, DB, URL, PORTA, URL_ADMIN, PORTA_ADMIN, MASTER, criarCopia, criarSintetica, prepararSintetica, apagarCopia, subirApi, sessaoAdmin, novoPool, java, aplicarPapeis, SCHEMA_BASE, PAPEIS, poolPapelBase, PORTA_HTTPS };
