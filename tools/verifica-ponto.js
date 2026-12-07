'use strict';
/* Confere o HTML do app de ponto: extrai cada bloco <script> SEM src e valida a sintaxe com o
 * próprio parser do Node (new Function não aceita await no topo, então usamos vm.Script).
 * Rode:  node tools/verifica-ponto.js ../ponto-mobile/www/index.html
 * Serve para pegar erro de vírgula/parêntese antes de gerar o APK — o app não tem build/teste. */
const fs = require('fs');
const vm = require('vm');
const path = require('path');

const alvo = process.argv[2] || path.join(__dirname, '..', 'ponto-mobile', 'www', 'index.html');
const html = fs.readFileSync(alvo, 'utf8');
const blocos = [...html.matchAll(/<script\b([^>]*)>([\s\S]*?)<\/script>/gi)]
    .map((m, i) => ({ i, attrs: m[1] || '', codigo: m[2] || '' }))
    .filter(b => !/\bsrc\s*=/.test(b.attrs) && b.codigo.trim());

let falhas = 0;
console.log(`arquivo: ${alvo}`);
console.log(`blocos <script> embutidos: ${blocos.length}`);
for (const b of blocos) {
    try {
        new vm.Script(b.codigo, { filename: `bloco-${b.i}.js` });
        console.log(`  ok    bloco ${b.i} (${b.codigo.split('\n').length} linhas)`);
    } catch (e) {
        falhas++;
        const linha = (e.stack.match(/bloco-\d+\.js:(\d+)/) || [])[1];
        console.log(` FALHA bloco ${b.i}${linha ? ` na linha ${linha}` : ''}: ${e.message}`);
        if (linha) {
            const l = b.codigo.split('\n');
            for (let k = Math.max(0, linha - 4); k < Math.min(l.length, +linha + 3); k++) console.log(`        ${k + 1}: ${l[k]}`);
        }
    }
}
// conferências rápidas do recurso NR-1
const precisa = [
    ['NR1_CAL', 'tabela de limiares do NR-1'],
    ['nr1Medidas', 'conversão dos 68 pontos do rosto'],
    ['nr1Amostrar', 'amostragem durante a contagem'],
    ['nr1Pacote', 'pacote enviado com a batida'],
    ['nr1AtualizarCartao', 'cartão do índice na tela inicial'],
    ['id="nr1-card"', 'elemento do cartão no HTML'],
    ['rosto: t.rosto', 'envio do pacote no sync'],
];
console.log('\nrecursos NR-1 no arquivo:');
for (const [t, d] of precisa) {
    const n = html.split(t).length - 1;
    const ok = n > 0;
    if (!ok) falhas++;
    console.log(`  ${ok ? 'ok  ' : 'FALTA'} ${String(n).padStart(2)}x  ${d} (${t})`);
}
console.log(falhas ? `\n${falhas} problema(s) encontrado(s)\n` : '\nHTML do app validado.\n');
process.exit(falhas ? 1 : 0);
