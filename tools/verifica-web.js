'use strict';
/* Valida o painel web: extrai o bloco <script> principal de src/index.html e confere a sintaxe,
 * além de procurar os trechos do recurso NR-1 (evita subir o painel quebrado para dist/).
 * Rode:  node tools/verifica-web.js [caminho/index.html] */
const fs = require('fs');
const vm = require('vm');
const path = require('path');

const alvo = process.argv[2] || path.join(__dirname, '..', 'src', 'index.html');
const html = fs.readFileSync(alvo, 'utf8');
const blocos = [...html.matchAll(/<script\b([^>]*)>([\s\S]*?)<\/script>/gi)]
    .map((m, i) => ({ i, attrs: m[1] || '', codigo: m[2] || '' }))
    .filter(b => !/\bsrc\s*=/.test(b.attrs) && b.codigo.trim());

let falhas = 0;
console.log(`arquivo: ${alvo}`);
for (const b of blocos) {
    try {
        new vm.Script(b.codigo, { filename: `bloco-${b.i}.js` });
        console.log(`  ok    bloco inline ${b.i} (${b.codigo.split('\n').length} linhas)`);
    } catch (e) {
        falhas++;
        const linha = (e.stack.match(/bloco-\d+\.js:(\d+)/) || [])[1];
        console.log(` FALHA bloco ${b.i}${linha ? ` linha ${linha}` : ''}: ${e.message}`);
        if (linha) { const l = b.codigo.split('\n'); for (let k = Math.max(0, linha - 3); k < Math.min(l.length, +linha + 2); k++) console.log(`        ${k + 1}: ${l[k]}`); }
    }
}
// módulos JS do painel
const modulos = fs.readdirSync(path.join(path.dirname(alvo), 'js')).filter(f => f.endsWith('.js'));
for (const m of modulos) {
    const p = path.join(path.dirname(alvo), 'js', m);
    try { new vm.Script(fs.readFileSync(p, 'utf8'), { filename: m }); }
    catch (e) {
        falhas++;
        const linha = (e.stack.match(new RegExp(m.replace('.', '\\.') + ':(\\d+)')) || [])[1];
        console.log(` FALHA js/${m}${linha ? ` linha ${linha}` : ''}: ${e.message}`);
    }
}
console.log(`  ok    ${modulos.length} módulo(s) em js/ sem erro de sintaxe`);

const precisa = [
    ['data-view="nr1"', 'item do menu lateral'],
    ['id="view-nr1"', 'container da tela'],
    ['js/nr1.js', 'inclusão do módulo'],
    ["if (v === 'nr1' && window.NR1)", 'roteamento da tela'],
    ['nr1Metricas', 'captura da feição na tela Registrar ponto'],
    ['rosto', 'envio da feição no /api/clocking/register'],
    ['async function loadModels', 'função original preservada'],
];
console.log('\nrecursos NR-1 no painel:');
for (const [t, d] of precisa) {
    const n = html.split(t).length - 1;
    if (!n) falhas++;
    console.log(`  ${n ? 'ok  ' : 'FALTA'} ${String(n).padStart(2)}x  ${d}`);
}
console.log(falhas ? `\n${falhas} problema(s)\n` : '\nPainel validado.\n');
process.exit(falhas ? 1 : 0);
