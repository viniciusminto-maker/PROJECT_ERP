#!/usr/bin/env node
"use strict";
const fs = require("fs");
const path = require("path");
const crypto = require("crypto");
const ROOT = path.join(__dirname, "..");
const ENVS_DIR = path.join(ROOT, "environments");
const DIST = path.join(ROOT, "dist");
// painel (React + TypeScript, web/): gerado com `npm --prefix web run build`; vai para a raiz de dist/<ambiente>
const PAINEL = path.join(ROOT, "web", "dist");
function garantirDir(p) { fs.mkdirSync(p, { recursive: true }); }
function limparDir(p) { if (fs.existsSync(p)) fs.rmSync(p, { recursive: true, force: true }); fs.mkdirSync(p, { recursive: true }); }
function copiarDir(origem, destino) {
  if (!fs.existsSync(origem)) return;
  for (const item of fs.readdirSync(origem)) {
    const o = path.join(origem, item), d = path.join(destino, item);
    if (fs.statSync(o).isDirectory()) { garantirDir(d); copiarDir(o, d); }
    else fs.copyFileSync(o, d);
  }
}
function hashArquivo(p) { return crypto.createHash("md5").update(fs.readFileSync(p)).digest("hex").slice(0, 10); }
function buildEnv(envName) {
  console.log("\n-> build " + envName);
  const cfg = path.join(ENVS_DIR, envName, "config.js");
  if (!fs.existsSync(cfg)) throw new Error("config nao encontrado: " + cfg);
  const out = path.join(DIST, envName);
  limparDir(out);
  if (!fs.existsSync(path.join(PAINEL, "index.html"))) throw new Error("sem web/dist: rode npm --prefix web ci && npm --prefix web run build");
  copiarDir(PAINEL, out);
  fs.copyFileSync(cfg, path.join(out, "config.js"));
  const ip = path.join(out, "index.html");
  // a CSP vem pronta no index.html do painel (script só do próprio site, nada embutido): o build não mexe nela
  const temCsp = /http-equiv="Content-Security-Policy"/i.test(fs.readFileSync(ip, "utf8"));
  if (!temCsp) throw new Error("index.html do painel sem CSP");
  console.log("   painel (TypeScript) -> dist/" + envName + " (CSP do index.html do painel)");
  const hash = fs.existsSync(ip) ? hashArquivo(ip) : "0";
  fs.writeFileSync(path.join(out, "version.json"), JSON.stringify({ html: hash, build: new Date().toISOString(), env: envName }, null, 2));
  console.log("   OK dist/" + envName + " (hash " + hash + ")");
}
(async function main() {
  console.log("\n===== BUILD =====\n");
  if (!fs.existsSync(path.join(PAINEL, "index.html"))) { console.error("sem web/dist: rode npm --prefix web ci && npm --prefix web run build"); process.exit(1); }
  if (!fs.existsSync(ENVS_DIR)) { console.error("sem environments/"); process.exit(1); }
  const envs = fs.readdirSync(ENVS_DIR).filter(f => fs.statSync(path.join(ENVS_DIR, f)).isDirectory());
  if (!envs.length) { console.error("nenhum ambiente"); process.exit(1); }
  console.log("  ambientes: " + envs.join(", "));
  let err = 0;
  for (const e of envs) { try { buildEnv(e); } catch (ex) { console.error("   ERRO " + e + ": " + ex.message); err++; } }
  if (err) { console.log("\nERRO: " + err); process.exit(1); }
  console.log("\nOK build concluido\n");
})().catch(e => { console.error("erro fatal: " + e.message); process.exit(1); });