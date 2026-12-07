'use strict';
/*
 * Gera os PDFs "para baixar" da documentação (docs/pdf/*.pdf) a partir dos .md da pasta docs:
 * capa com a marca, sumário clicável, visual do PROJECT_ERP (azul-marinho + verde-água), tabelas zebradas.
 * Usa o Microsoft Edge (ou Chrome) em modo headless para imprimir o HTML em PDF.
 * Uso:  node scripts/gerar-pdfs-docs.js
 */
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const { marked } = require('marked');

const RAIZ = path.join(__dirname, '..');
const DOCS = path.join(RAIZ, 'docs');
const SAIDA = path.join(DOCS, 'pdf');
const NAVEGADOR = [
    process.env.CHROME_PATH,
    'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
    'C:/Program Files/Microsoft/Edge/Application/msedge.exe',
    'C:/Program Files/Google/Chrome/Application/chrome.exe',
].find(p => p && fs.existsSync(p));

const LIVROS = [
    { md: 'MANUAL_DE_USO.md', pdf: 'Project-Erp-Manual-de-Uso.pdf', titulo: 'Manual de Uso', sub: 'Site, app de ponto e módulo de EPI — passo a passo para RH, gestores, almoxarifado e colaboradores', denso: false },
    { md: 'API.md', pdf: 'Project-Erp-Documentacao-da-API.pdf', titulo: 'Documentação da API', sub: 'Autenticação, rotas, parâmetros, respostas e erros — para desenvolvedores e integrações', denso: true },
    { md: 'DICIONARIO_DE_DADOS.md', pdf: 'Project-Erp-Dicionario-de-Dados.pdf', titulo: 'Dicionário de Dados', sub: 'Tabelas do PROJECT_ERP: colunas, tipos, chaves e índices — gerado da estrutura real do banco', denso: true },
];

const slug = s => String(s).toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/<[^>]+>/g, '').replace(/[^a-z0-9_ -]/g, '').trim().replace(/\s+/g, '-');
const logo = fs.readFileSync(path.join(RAIZ, 'src', 'img', 'logo.svg'), 'utf8').replace(/<!--[\s\S]*?-->/g, '');

function montar(livro) {
    let md = fs.readFileSync(path.join(DOCS, livro.md), 'utf8');
    md = md.replace(/^# .*\r?\n/, '');                       // o título vai para a capa
    md = md.replace(/^## (Sum[aá]rio|[ÍI]ndice)\s*\r?\n[\s\S]*?(?=^## )/m, '');   // o sumário do .md é trocado pelo sumário clicável
    const sumario = [];
    const usados = new Map();
    const renderer = new marked.Renderer();
    renderer.heading = (texto, nivel, cru) => {
        let id = slug(cru); const n = usados.get(id) || 0; usados.set(id, n + 1); if (n) id += '-' + n;
        if (nivel <= 3) sumario.push({ nivel, texto: cru.replace(/`/g, ''), id });
        return `<h${nivel} id="${id}">${texto}</h${nivel}>\n`;
    };
    // links internos do .md (#ancora) continuam funcionando no PDF
    renderer.link = (href, title, text) => `<a href="${href}"${title ? ` title="${title}"` : ''}>${text}</a>`;
    // citações "> **Dica**" / "> **Atenção**" viram caixas coloridas
    renderer.blockquote = q => {
        const ini = q.replace(/<[^>]+>/g, '').trim().slice(0, 40); const cls = /^(dica|ok)/i.test(ini) ? 'dica' : /^(aten[cç][aã]o|cuidado|importante|aviso)/i.test(ini) ? 'atencao' : 'nota';
        return `<blockquote class="${cls}">${q}</blockquote>`;
    };
    const corpo = marked.parse(md, { renderer, gfm: true }).replace(/src="img\//g, 'src="' + 'file:///' + path.join(DOCS, 'img').replace(/\\/g, '/') + '/');
    const hoje = new Date().toLocaleDateString('pt-BR', { day: '2-digit', month: 'long', year: 'numeric', timeZone: 'America/Sao_Paulo' });
    const itensSumario = sumario.filter(s => s.nivel <= (livro.denso ? 2 : 3));
    return `<!doctype html><html lang="pt-BR"><head><meta charset="utf-8"><title>PROJECT_ERP — ${livro.titulo}</title>
<style>
@page { size: A4; margin: 16mm 14mm 16mm 14mm; }
@page :first { margin: 0; }
* { box-sizing: border-box; }
html { -webkit-print-color-adjust: exact; print-color-adjust: exact; }
body { font-family: "Segoe UI", Roboto, Arial, sans-serif; color: #1f2937; font-size: ${livro.denso ? '9.6pt' : '10.8pt'}; line-height: 1.5; margin: 0; }
.capa { height: 297mm; width: 210mm; background: linear-gradient(160deg, #1e2a44 0%, #26334f 62%, #14a88c 140%); color: #fff; position: relative; page-break-after: always; overflow: hidden; }
.capa .faixa { position: absolute; left: 0; right: 0; bottom: 0; height: 9mm; background: #1fc3a4; }
.capa .marca { position: absolute; top: 28mm; left: 22mm; display: flex; align-items: center; gap: 6mm; }
.capa .marca svg { width: 26mm; height: 26mm; }
.capa .marca b { font-size: 22pt; letter-spacing: .12em; }
.capa .marca span { display: block; font-size: 10pt; letter-spacing: .3em; color: #a9e6da; }
.capa .tit { position: absolute; left: 22mm; right: 22mm; top: 112mm; }
.capa .tit small { color: #1fc3a4; font-weight: 700; letter-spacing: .25em; font-size: 10pt; text-transform: uppercase; }
.capa .tit h1 { font-size: 38pt; line-height: 1.08; margin: 4mm 0 6mm; font-weight: 800; }
.capa .tit p { font-size: 13pt; color: #d5deea; max-width: 150mm; margin: 0; }
.capa .rod { position: absolute; left: 22mm; bottom: 20mm; font-size: 10pt; color: #c3cedd; }
.sumario { page-break-after: always; }
.sumario h2 { border: 0; }
.sumario ol { list-style: none; padding: 0; margin: 0; columns: ${livro.denso ? 2 : 1}; column-gap: 10mm; }
.sumario li { break-inside: avoid; }
.sumario li a { display: block; text-decoration: none; color: #1e2a44; padding: 1.3mm 0; border-bottom: 1px dotted #cbd5e1; }
.sumario li.n2 a { font-weight: 700; }
.sumario li.n3 a { padding-left: 6mm; color: #475569; font-size: .95em; }
h2 { color: #1e2a44; font-size: 17pt; margin: 9mm 0 3mm; padding-bottom: 2mm; border-bottom: 3px solid #1fc3a4; page-break-after: avoid; }
main > h2 { page-break-before: always; margin-top: 0; }
main > h2:first-child { page-break-before: auto; }
h3 { color: #1e2a44; font-size: 12.5pt; margin: 6mm 0 2mm; padding-left: 3mm; border-left: 4px solid #1fc3a4; page-break-after: avoid; }
h4 { color: #0f766e; font-size: 11pt; margin: 4mm 0 1.5mm; page-break-after: avoid; }
p, li { orphans: 3; widows: 3; }
a { color: #0f766e; }
code { font-family: Consolas, "Cascadia Mono", monospace; font-size: .88em; background: #eef7f5; color: #0f4f49; padding: .1em .35em; border-radius: 4px; }
pre { background: #1e2a44; color: #e2e8f0; padding: 3mm 4mm; border-radius: 6px; overflow: hidden; white-space: pre-wrap; word-break: break-word; font-size: .85em; page-break-inside: avoid; }
pre code { background: none; color: inherit; padding: 0; }
table { border-collapse: collapse; width: 100%; margin: 3mm 0 5mm; font-size: ${livro.denso ? '8pt' : '9.5pt'}; page-break-inside: auto; }
thead { display: table-header-group; }
tr { page-break-inside: avoid; }
th { background: #1e2a44; color: #fff; text-align: left; padding: 1.6mm 2mm; font-weight: 600; }
td { padding: 1.4mm 2mm; border-bottom: 1px solid #e2e8f0; vertical-align: top; word-break: break-word; }
tbody tr:nth-child(even) td { background: #f5faf9; }
blockquote { margin: 4mm 0; padding: 3mm 4mm; border-radius: 6px; border-left: 5px solid #1fc3a4; background: #eefaf7; page-break-inside: avoid; }
blockquote.atencao { border-left-color: #f59e0b; background: #fff8e6; }
blockquote.nota { border-left-color: #64748b; background: #f1f5f9; }
blockquote p { margin: 1mm 0; }
hr { border: 0; border-top: 1px solid #e2e8f0; margin: 6mm 0; }
img { max-width: 100%; }
figure { margin: 5mm 0 6mm; text-align: center; page-break-inside: avoid; }
figure.print img { width: 100%; border: 1px solid #d6dde6; border-radius: 8px; box-shadow: 0 2mm 5mm rgba(30,42,68,.14); }
figcaption { margin-top: 2mm; font-size: 8.8pt; color: #475569; font-style: italic; }
figcaption::before { content: "▲ "; color: #1fc3a4; font-style: normal; }
.cels { display: flex; gap: 10mm; justify-content: center; page-break-inside: avoid; margin: 4mm 0; }
.cels figure { margin: 0; flex: 0 0 auto; }
figure.cel img { width: 56mm; border-radius: 16px; border: 3px solid #1e2a44; box-shadow: 0 2mm 6mm rgba(30,42,68,.22); }
figure.cel figcaption { max-width: 56mm; margin-left: auto; margin-right: auto; }
main > h2 { background: linear-gradient(90deg, #1e2a44, #26334f); color: #fff; border: 0; border-radius: 8px; padding: 4mm 5mm; box-shadow: inset 0 -3px 0 #1fc3a4; }
h3 { break-after: avoid; }
p { text-align: justify; }
ol li, ul li { margin: 1mm 0; }
</style></head><body>
<section class="capa">
  <div class="marca">${logo}<div><b>PROJECT_ERP</b><span>LITE</span></div></div>
  <div class="tit"><small>Documentação oficial</small><h1>${livro.titulo}</h1><p>${livro.sub}</p></div>
  <div class="rod">Versão de ${hoje}</div>
  <div class="faixa"></div>
</section>
<nav class="sumario"><h2>Sumário</h2><ol>${itensSumario.map(s => `<li class="n${s.nivel}"><a href="#${s.id}">${s.texto.replace(/</g, '&lt;')}</a></li>`).join('')}</ol></nav>
<main>${corpo}</main>
</body></html>`;
}

// rodapé com o nome do documento e "página X de N" (a capa fica sem), gravado no próprio PDF (os links do sumário continuam valendo)
async function rodape(arq, titulo) {
    const { PDFDocument, StandardFonts, rgb } = require('pdf-lib');
    const doc = await PDFDocument.load(fs.readFileSync(arq));
    const F = await doc.embedFont(StandardFonts.Helvetica), B = await doc.embedFont(StandardFonts.HelveticaBold);
    const pgs = doc.getPages(), n = pgs.length - 1;
    pgs.forEach((p, i) => {
        if (!i) return;
        const { width } = p.getSize(), y = 20, M = 40;
        p.drawLine({ start: { x: M, y: y + 12 }, end: { x: width - M, y: y + 12 }, thickness: 0.6, color: rgb(0.122, 0.765, 0.643) });
        p.drawText('PROJECT_ERP', { x: M, y, size: 7.5, font: B, color: rgb(0.118, 0.165, 0.267) });
        p.drawText(' · ' + titulo, { x: M + B.widthOfTextAtSize('PROJECT_ERP', 7.5), y, size: 7.5, font: F, color: rgb(0.4, 0.45, 0.53) });
        const t = `página ${i} de ${n}`;
        p.drawText(t, { x: width - M - F.widthOfTextAtSize(t, 7.5), y, size: 7.5, font: F, color: rgb(0.4, 0.45, 0.53) });
    });
    fs.writeFileSync(arq, await doc.save());
}
if (!NAVEGADOR) { console.error('Edge/Chrome não encontrado (defina CHROME_PATH).'); process.exit(1); }
fs.mkdirSync(SAIDA, { recursive: true });
const tmp = fs.mkdtempSync(path.join(require('os').tmpdir(), 'docs-pdf-'));
(async () => { for (const l of LIVROS) {
    const html = path.join(tmp, l.md.replace(/\.md$/, '.html'));
    fs.writeFileSync(html, montar(l));
    if (process.env.DOCS_HTML) fs.copyFileSync(html, path.join(process.env.DOCS_HTML, path.basename(html)));   // conferir o visual no navegador
    const pdf = path.join(SAIDA, l.pdf);
    execFileSync(NAVEGADOR, ['--headless=new', '--disable-gpu', '--no-pdf-header-footer', '--no-first-run', `--user-data-dir=${path.join(tmp, 'perfil')}`,
        `--print-to-pdf=${pdf}`, 'file:///' + html.replace(/\\/g, '/')], { stdio: 'ignore', timeout: 180000 });
    await rodape(pdf, l.titulo);
    console.log(`OK ${path.relative(RAIZ, pdf)} (${Math.round(fs.statSync(pdf).size / 1024)} KB)`);
}
fs.rmSync(tmp, { recursive: true, force: true }); })();
