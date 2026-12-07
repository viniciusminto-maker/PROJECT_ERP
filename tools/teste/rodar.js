#!/usr/bin/env node
/*
 * Testes automáticos do PROJECT_ERP — rode sempre que mexer no sistema:
 *   npm test                    tudo: testes da Java (Maven), conversor do Saturno e os casos contra a API
 *   npm test -- --rapido        sem Maven (usa o jar já gerado em java-api/target)
 *   npm test -- --so=horas      só os casos cujo arquivo contém "horas"
 *   npm test -- --manter        não apaga a cópia no fim (para investigar)
 *   npm test -- --sem-papeis    API com o usuário administrativo do banco (sem os papéis do servidor; ver ambiente.aplicarPapeis)
 * Usa uma CÓPIA ANONIMIZADA do banco local (projecterp_teste_auto) e uma API numa porta só de teste (3299).
 * Sai com código 1 se algum teste falhar.
 */
'use strict';
const path = require('path'), fs = require('fs');
const { spawnSync } = require('child_process');
const amb = require('./ambiente');

const args = process.argv.slice(2);
const rapido = args.includes('--rapido'), manter = args.includes('--manter'), papeis = !args.includes('--sem-papeis');
// --sintetico: banco montado do schema do repositório + dados fictícios (CI), em vez da cópia anonimizada do banco local
const sintetico = args.includes('--sintetico');
// --so=a,b: só os casos cujo arquivo contém algum desses trechos
const so = (args.find(a => a.startsWith('--so=')) || '').slice(5);
const filtros = so ? so.split(',').map(s => s.trim()).filter(Boolean) : [];
const cor = (c, t) => process.stdout.isTTY ? `\x1b[${c}m${t}\x1b[0m` : t;
const log = t => console.log(cor('90', '  · ' + t));
const resultado = [];   // { suite, ok, falhas: [] }

function etapa(nome, fn) { console.log('\n' + cor('1', '▶ ' + nome)); return fn(); }

// rosto SINTÉTICO (números aleatórios, nada real) para a credencial do colaborador nos testes
const rostoTeste = semente => { let s = semente; return Array.from({ length: 128 }, () => { s = (s * 16807) % 2147483647; return (s / 2147483647) - 0.5; }); };
const pertoTeste = (d, k) => d.map((x, i) => x + Math.sin(i * 7 + k) * 0.004);

/** contexto de cada suíte: api(), db, ok(), esperar(), colaborador(), restaurar() */
function contexto(suite, db, token) {
  const r = { suite, ok: 0, falhas: [] };
  resultado.push(r);
  const desfazer = [];
  const api = async (metodo, rota, corpo, opc = {}) => {
    const h = { 'Content-Type': 'application/json' };
    const tk = opc.token === undefined ? token : opc.token;
    if (tk) h.Authorization = tk.startsWith('Device ') || tk.startsWith('Bearer ') ? tk : 'Bearer ' + tk;
    // bases de clientes (/api/admin) vão pela porta de administração; opc.portaNormal força a porta normal
    const base = !opc.portaNormal && /^\/api\/admin(\/|\?|$)/i.test(rota) ? amb.URL_ADMIN : amb.URL;
    const resp = await fetch(base + rota, { method: metodo, headers: { ...h, ...(opc.headers || {}) }, body: corpo == null ? undefined : JSON.stringify(corpo) });
    const buf = Buffer.from(await resp.arrayBuffer());
    let j = {}; try { j = JSON.parse(buf.toString()); } catch {}
    return { s: resp.status, j, buf, h: resp.headers };
  };
  /**
   * Opções de chamada "como o app 2.4": token do aparelho + credencial do colaborador (X-Colaborador). Põe um rosto sintético
   * no cadastro do pk (o de antes volta no fim da suíte) e pede a credencial como o app faz depois de reconhecer o rosto.
   * Desde 05/11/2026 o servidor EXIGE a credencial nas rotas de um colaborador.
   */
  const colaborador = async (dev, pk) => {
    const base = rostoTeste(Number(pk) * 31 + 7);
    const antes = (await db.query('SELECT face_descriptor FROM faces WHERE fk_id_hs_tb_01170 = $1', [String(pk)])).rows[0];
    const descr = JSON.stringify([base, pertoTeste(base, 1), pertoTeste(base, 2)]);
    if (antes) await db.query('UPDATE faces SET face_descriptor = $2 WHERE fk_id_hs_tb_01170 = $1', [String(pk), descr]);
    else await db.query('INSERT INTO faces (fk_id_hs_tb_01170, face_descriptor) VALUES ($1, $2)', [String(pk), descr]);
    desfazer.push(() => antes ? db.query('UPDATE faces SET face_descriptor = $2 WHERE fk_id_hs_tb_01170 = $1', [String(pk), antes.face_descriptor])
      : db.query('DELETE FROM faces WHERE fk_id_hs_tb_01170 = $1', [String(pk)]));
    const c = await api('POST', '/api/app/credential', { employeeId: Number(pk), faceDescriptor: pertoTeste(base, 3) }, { token: dev });
    if (c.s !== 200 || !c.j.credential) throw new Error(`credencial do colaborador ${pk}: ${c.s} ${c.j.message || ''}`);
    return { token: dev, headers: { 'X-Colaborador': c.j.credential } };
  };
  return {
    api, db, token, schema: amb.MASTER.schema, colaborador,
    restaurar: async () => { for (const f of desfazer.reverse()) await f().catch(() => {}); },
    esperar: ms => new Promise(x => setTimeout(x, ms)),
    ok(cond, msg, det) {
      if (cond) { r.ok++; console.log('  ' + cor('32', '✔') + ' ' + msg); }
      else { r.falhas.push(msg); console.log('  ' + cor('31', '✘ ' + msg) + (det !== undefined ? cor('90', '  ' + String(typeof det === 'string' ? det : JSON.stringify(det)).slice(0, 300)) : '')); }
    },
  };
}

(async () => {
  const t0 = Date.now();
  let api = null, db = null;
  try {
    if (!rapido) etapa('Java: compila, testes de unidade e jar', () => {
      const mvnw = path.join(amb.RAIZ, 'java-api', process.platform === 'win32' ? 'mvnw.cmd' : 'mvnw');
      const env = { ...process.env };
      if (!env.JAVA_HOME && fs.existsSync('C:/SCRIPT/tools/jdk-25.0.5+8')) env.JAVA_HOME = 'C:/SCRIPT/tools/jdk-25.0.5+8';
      const p = spawnSync(mvnw, ['-B', '-q', 'spotless:check', 'test', 'package'], { cwd: path.join(amb.RAIZ, 'java-api'), env, stdio: 'inherit', shell: process.platform === 'win32' });
      resultado.push({ suite: 'java (mvnw test)', ok: p.status === 0 ? 1 : 0, falhas: p.status === 0 ? [] : ['mvnw test falhou'] });
      console.log('  ' + (p.status === 0 ? cor('32', '✔ testes de unidade da Java') : cor('31', '✘ mvnw test falhou')));
      if (p.status !== 0) throw new Error('a Java não compila ou os testes de unidade falharam');
    });

    etapa('Conversor do Saturno (sem banco)', () => {
      const py = process.platform === 'win32' ? 'py' : 'python3';
      const p = spawnSync(py, ['-I', path.join(__dirname, 'teste_saturno.py')], { encoding: 'utf8' });
      const saida = (p.stdout || '') + (p.stderr || '');
      process.stdout.write(saida.split('\n').map(l => l ? '  ' + l : l).join('\n'));
      if (p.error) { console.log(cor('33', '  (python não encontrado: suíte pulada)')); return; }
      resultado.push({ suite: 'saturno', ok: p.status === 0 ? 1 : 0, falhas: p.status === 0 ? [] : ['teste_saturno.py falhou'] });
    });

    await etapa(sintetico ? 'Ambiente: banco sintético e API de teste' : 'Ambiente: cópia anonimizada e API de teste', async () => {
      await (sintetico ? amb.criarSintetica(log) : amb.criarCopia(log));
      api = await amb.subirApi(log, papeis ? await amb.aplicarPapeis(log) : {});
      if (papeis) { await new Promise(r => setTimeout(r, 5000)); await amb.aplicarPapeis(log, true); }   // depois que a API criou as tabelas dela
      db = amb.novoPool();
    });
    const token = await amb.sessaoAdmin(db);
    if (sintetico) {
      await amb.prepararSintetica(db, token, log);
      if (papeis) await amb.aplicarPapeis(log, true);   // tabelas que a API criou agora
    }

    const casos = fs.readdirSync(path.join(__dirname, 'casos')).filter(f => f.endsWith('.js') && (!filtros.length || filtros.some(x => f.includes(x)))).sort();
    for (const f of casos) {
      const c = require(path.join(__dirname, 'casos', f));
      await etapa(c.nome || f, async () => {
        const ctx = contexto(c.nome || f, db, token);
        try { await c.rodar(ctx); } catch (e) { ctx.ok(false, 'erro inesperado na suíte: ' + e.message, e.stack); }
        finally { await ctx.restaurar(); }
      });
    }

    if (!filtros.length || filtros.some(x => 'senhas'.includes(x))) await etapa('Senhas, MFA, NR-1 e token (tools/teste-senhas.js)', async () => {
      const p = spawnSync(process.execPath, [path.join(amb.RAIZ, 'tools', 'teste-senhas.js'), amb.DB, amb.URL], { encoding: 'utf8' });
      const linhas = ((p.stdout || '') + (p.stderr || '')).split('\n');
      const falhas = linhas.filter(l => /FALHA/.test(l));
      for (const l of linhas.filter(l => /^\d\)/.test(l))) console.log('  ' + l);
      falhas.forEach(l => console.log('  ' + cor('31', '✘ ' + l.trim())));
      const certo = linhas.some(l => /tudo certo/.test(l));
      console.log('  ' + (certo ? cor('32', '✔ ' + linhas.filter(l => /\bok\b/.test(l)).length + ' verificações') : cor('31', '✘ terminou com falha')));
      resultado.push({ suite: 'senhas (teste-senhas.js)', ok: certo ? 1 : 0, falhas: certo ? [] : (falhas.length ? falhas : ['teste-senhas.js não terminou']) });
    });
  } catch (e) {
    console.log('\n' + cor('31', '✘ ' + e.message));
    resultado.push({ suite: 'ambiente', ok: 0, falhas: [e.message] });
  } finally {
    if (db) await db.end().catch(() => {});
    if (api) api.kill();
    if (!manter) { await new Promise(r => setTimeout(r, 1500)); await amb.apagarCopia().catch(() => {}); }
    else console.log(cor('33', `\n(cópia mantida: ${amb.DB})`));
  }
  // status: na tela e em tools/teste/ultimo-resultado.txt (a cópia já foi apagada acima, salvo --manter)
  const ok = resultado.reduce((s, r) => s + r.ok, 0), falhas = resultado.flatMap(r => r.falhas.map(f => `${r.suite}: ${f}`));
  const seg = Math.round((Date.now() - t0) / 1000);
  console.log('\n' + cor('1', '═ Resultado ═') + ` ${ok} ok, ${falhas.length} falha(s), ${seg} s` + (manter ? '' : ' · cópia de teste apagada'));
  for (const r of resultado) console.log(`  ${r.falhas.length ? cor('31', '✘') : cor('32', '✔')} ${r.suite}: ${r.ok} ok${r.falhas.length ? ', ' + r.falhas.length + ' falha(s)' : ''}`);
  falhas.forEach(f => console.log('  ' + cor('31', '✘ ' + f)));
  const st = [`PROJECT_ERP — testes automáticos — ${new Date().toLocaleString('pt-BR')}`, `${falhas.length ? 'FALHOU' : 'OK'}: ${ok} ok, ${falhas.length} falha(s), ${seg} s`,
    ...resultado.map(r => `${r.falhas.length ? 'FALHA' : 'ok   '} ${r.suite}: ${r.ok} ok${r.falhas.length ? ', ' + r.falhas.length + ' falha(s)' : ''}`), ...falhas.map(f => '  - ' + f)];
  try { fs.writeFileSync(path.join(__dirname, 'ultimo-resultado.txt'), st.join('\n') + '\n'); } catch {}
  process.exit(falhas.length ? 1 : 0);
})();
