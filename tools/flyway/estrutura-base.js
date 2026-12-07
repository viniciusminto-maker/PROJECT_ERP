#!/usr/bin/env node
/*
 * Builds V1 of the ONE Flyway track of a tenant base (PE-18): db/base/V1__baseline.sql is the whole converted structure
 * of the Saturno (migracao/pg), in this order:
 *   1) compatibility layer   <- migracao/pg/00_compat.sql (schema prefix removed: objects go to the schema being migrated)
 *   2) tables                <- migracao/pg/01_tables.sql (without the DROP TABLE)
 *   3) keys and indexes      <- migracao/pg/03_constraints.sql (without ANALYZE)
 *   4) routines              <- migracao/pg/modules/*.sql in the order of levels.json
 * A NEW (empty) schema runs V1 and then V2..Vn, all by `migrate`, at startup or in the tenant creation.
 * A base already in use has V1 recorded as BASELINE ("estrutura existente em 29/10/2026", baselineOnMigrate): Flyway
 * never runs V1 there, so this file can carry the structure without touching any existing base.
 *
 *   node tools/flyway/estrutura-base.js --out <file>   (writes elsewhere, e.g. to compare with the frozen V1)
 * V1 is FROZEN since 26/11/2026 (published migration: Flyway checks its checksum wherever it ran): this script refuses to
 * overwrite it. A change of the structure goes in db/base as a NEW version (V50...).
 */
'use strict';
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..', '..');
const PG = path.join(ROOT, 'migracao', 'pg');
const V1 = path.join(ROOT, 'java-api', 'src', 'main', 'resources', 'db', 'base', 'V1__baseline.sql');
const outArg = process.argv.indexOf('--out');
const OUT = outArg > 0 ? path.resolve(process.argv[outArg + 1]) : V1;
if (OUT === V1 && fs.existsSync(V1)) {
  console.error('db/base/V1__baseline.sql is FROZEN (published migration): never regenerate it. Use --out <file> to compare,'
    + ' and put any structure change in a NEW db/base version.');
  process.exit(1);
}
const HEADER = `-- CONGELADA (PE-18, 26/11/2026): migração publicada, NUNCA edite nem regere este arquivo (o Flyway confere o checksum
-- em toda base onde ela rodou). Mudança na estrutura do Saturno entra numa versão NOVA em db/base (V50, V51...).
-- Gerada uma única vez por tools/flyway/estrutura-base.js do monorepo PROJECT_ERP, a partir de migracao/pg.
-- V1 da trilha única das bases de cliente: a estrutura inteira do Saturno (camada de compatibilidade, tabelas, chaves e
-- rotinas). Um schema VAZIO roda esta V1 e depois V2..Vn. Uma base em uso já tem a V1 registrada como BASELINE
-- ("estrutura existente em 29/10/2026") e nunca roda este arquivo.
`;

const read = f => fs.readFileSync(f, 'utf8').replace(/^﻿/, '').replace(/\r\n/g, '\n');
const section = (title, body) => `\n-- ======================================================================= ${title}\n${body.trimEnd()}\n`;

// 1) compatibility layer: collation, operators and functions in the migrated schema (no fixed schema name)
// the existence checks look in the schema being migrated (the collation and the operators of another base in the same
// database are not visible through this base's search_path)
const compat = read(path.join(PG, '00_compat.sql'))
  .replace(/\bproject_erp_new\./g, '')
  .replace(/FROM pg_collation WHERE collname = 'ci_as'/g,
    "FROM pg_collation WHERE collname = 'ci_as' AND collnamespace = current_schema()::regnamespace")
  .replace(/FROM pg_operator WHERE oprname = /g, 'FROM pg_operator WHERE oprnamespace = current_schema()::regnamespace AND oprname = ');

// 2) tables: an empty schema has nothing to drop (and a DROP ... CASCADE never belongs in a migration)
const tables = read(path.join(PG, '01_tables.sql')).split('\n').filter(l => !/^\s*DROP TABLE\b/i.test(l)).join('\n');

// 3) keys, checks, indexes and the sequences after the keys
const constraints = read(path.join(PG, '03_constraints.sql')).split('\n').filter(l => !/^\s*ANALYZE\s*;\s*$/i.test(l)).join('\n');

// 4) routines (procedures, functions, views): level 0 first (calls no other routine), then by name
const levels = Object.fromEntries(Object.entries(JSON.parse(read(path.join(ROOT, 'migracao', 'levels.json'))))
  .map(([k, v]) => [k.toLowerCase(), v]));
const modules = fs.readdirSync(path.join(PG, 'modules')).filter(f => f.toLowerCase().endsWith('.sql'))
  .sort((a, b) => {
    const la = levels[a.slice(0, -4).toLowerCase()] ?? 99, lb = levels[b.slice(0, -4).toLowerCase()] ?? 99;
    return la - lb || a.toLowerCase().localeCompare(b.toLowerCase());
  });
const routines = modules.map(f => {
  const body = read(path.join(PG, 'modules', f)).trimEnd();
  return `-- ===== ${f}\n${body}${body.endsWith(';') ? '' : ';'}\n`;
}).join('\n');

const out = HEADER + section('1) compatibilidade', compat) + section('2) tabelas', tables)
  + section('3) chaves e índices', constraints) + section('4) rotinas', routines);
fs.writeFileSync(OUT, out);
console.log(path.relative(ROOT, OUT), Math.round(Buffer.byteLength(out) / 1024) + ' KB');
