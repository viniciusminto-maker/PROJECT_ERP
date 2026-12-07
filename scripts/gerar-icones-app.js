#!/usr/bin/env node
"use strict";
// Ícones do APP (Android) com a logo PROJECT_ERP (web/public/img/logo.svg, a mesma do site: "M" no círculo + pena).
// Uso: node scripts/gerar-icones-app.js
const fs = require("fs");
const path = require("path");
const sharp = require("sharp");
const ROOT = path.join(__dirname, "..");
const WWW = path.join(ROOT, "ponto-mobile/www/img");
const LOGO = fs.readFileSync(path.join(ROOT, "web/public/img/logo.svg")).toString();
// quadrado (ícone comum) e redondo: logo sobre fundo azul-marinho; frente do adaptativo: só a logo, na área segura
const vb = (LOGO.match(/viewBox="([^"]+)"/) || [])[1] || "0 0 512 512";
const interno = LOGO.replace(/^[\s\S]*?<svg[^>]*>/, "").replace(/<\/svg>\s*$/, "");
const comFundo = (forma, esc) => Buffer.from(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">${forma}<svg x="${256 - 256 * esc}" y="${256 - 256 * esc}" width="${512 * esc}" height="${512 * esc}" viewBox="${vb}">${interno}</svg></svg>`);
const QUADRADO = comFundo('<rect width="512" height="512" rx="116" fill="#1A2540"/>', .86);
const REDONDO = comFundo('<circle cx="256" cy="256" r="256" fill="#1A2540"/>', .80);
const FRENTE = comFundo('', .62);
const RES = path.join(ROOT, "ponto-mobile/android/app/src/main/res");
const DENS = { mdpi: 1, hdpi: 1.5, xhdpi: 2, xxhdpi: 3, xxxhdpi: 4 };
const png = (svg, px, out) => sharp(Buffer.isBuffer(svg) ? svg : Buffer.from(svg), { density: 384 }).resize(px, px).png().toFile(out);
(async () => {
  for (const [d, f] of Object.entries(DENS)) {
    const dir = path.join(RES, "mipmap-" + d);
    await png(QUADRADO, Math.round(48 * f), path.join(dir, "ic_launcher.png"));
    await png(REDONDO, Math.round(48 * f), path.join(dir, "ic_launcher_round.png"));
    await png(FRENTE, Math.round(108 * f), path.join(dir, "ic_launcher_foreground.png"));
    console.log("android " + d + " ok");
  }
  // cor de fundo do ícone adaptativo = azul-marinho do logo
  fs.writeFileSync(path.join(RES, "values/ic_launcher_background.xml"), '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">#1A2540</color>\n</resources>\n');
  await png(QUADRADO, 192, path.join(WWW, "icon-192.png"));
  await png(QUADRADO, 512, path.join(WWW, "icon-512.png"));
  console.log("app ok");
})().catch(e => { console.error(e); process.exit(1); });
