#!/usr/bin/env node
/*
 * DDL filtrado só para a geração das classes do jOOQ (ml-7). Não há PostgreSQL nesta máquina e não é permitido subir um:
 * o jOOQ lê o schema com o DDLDatabase (interpreta os .sql, sem servidor), mas não entende tudo o que o dump do Saturno e
 * as migrações têm (funções plpgsql, DO, gatilhos, operadores, collation ci_as...). Este script monta uma cópia só com a
 * ESTRUTURA (tabelas, colunas, chave primária e únicas) em target/jooq-ddl/schema.sql, em dois schemas lógicos:
 *   tenant  <- src/main/resources/db/base/V*.sql (a V1 é a estrutura do Saturno; só tabelas, colunas e PK/UNIQUE)
 *   master  <- src/main/resources/db/master/V*.sql
 * Tudo de dentro do projeto da API (roda igual no monorepo e no repositório só da API).
 * Em tempo de execução o TenantDsl troca "tenant"/"master" pelo schema da sessão (RenderMapping do jOOQ).
 *
 *   node tools/jooq/ddl-para-jooq.js            nomes de hoje (rodar na pasta da API)
 *   node tools/jooq/ddl-para-jooq.js --english  aplica também db/rename (para quando o renome for ligado; banco.md)
 * Depois: ./mvnw -Pjooq-codegen generate-sources (as classes ficam em src/main/java/.../jooq/entities).
 */
'use strict';
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..', '..'); // the API project
const DB = path.join(ROOT, 'src', 'main', 'resources', 'db');
const OUT = path.join(ROOT, 'target', 'jooq-ddl', 'schema.sql');
const english = process.argv.includes('--english');

/** splits a script in statements, respecting quotes, comments and $tag$ bodies */
function statements(sql) {
  const out = [];
  let cur = '', i = 0;
  while (i < sql.length) {
    const c = sql[i], n = sql[i + 1];
    if (c === '-' && n === '-') { const e = sql.indexOf('\n', i); i = e < 0 ? sql.length : e + 1; cur += '\n'; continue; }
    if (c === '/' && n === '*') { const e = sql.indexOf('*/', i + 2); i = e < 0 ? sql.length : e + 2; cur += ' '; continue; }
    if (c === "'") { const m = /^'(?:[^']|'')*'/.exec(sql.slice(i)); cur += m[0]; i += m[0].length; continue; }
    if (c === '$') {
      const m = /^\$[A-Za-z_]*\$/.exec(sql.slice(i));
      if (m) { const e = sql.indexOf(m[0], i + m[0].length); const end = e < 0 ? sql.length : e + m[0].length; cur += sql.slice(i, end); i = end; continue; }
    }
    if (c === ';') { if (cur.trim()) out.push(cur.trim()); cur = ''; i++; continue; }
    cur += c; i++;
  }
  if (cur.trim()) out.push(cur.trim());
  return out;
}

// collation and DEFAULT do not matter for the generated classes (and the interpreter does not know all of them)
const clean = s => s.replace(/\s+COLLATE\s+("[^"]+"|\w+)/gi, '')
  .replace(/(?<!\bBY)\s+DEFAULT\s+(?!AS\b)('(?:[^']|'')*'|-?[\d.]+|\w+(\s*\([^)]*\))?)(::\w+)?/gi, '')
  // text -> varchar: same String in Java, and the interpreter (H2) cannot index a CLOB (text UNIQUE)
  .replace(/(\b\w+\s+)text\b/gi, '$1varchar')
  .replace(/\s+/g, ' ').trim();

/** ALTER TABLE t ADD COLUMN a ..., ADD COLUMN b ... -> one statement per column (outside and inside DO blocks) */
function addColumns(stmt) {
  const m = /^ALTER TABLE (?:IF EXISTS )?([\w."]+) (ADD COLUMN .*)$/is.exec(clean(stmt));
  if (!m) return [];
  return m[2].split(/,\s*(?=ADD COLUMN)/i).map(a => `ALTER TABLE ${m[1]} ${a.replace(/^ADD COLUMN (?!IF NOT EXISTS)/i, 'ADD COLUMN IF NOT EXISTS ')}`);
}

function keep(stmt) {
  const s = clean(stmt);
  if (/^CREATE TABLE/i.test(s)) return [s.replace(/^CREATE TABLE (?!IF NOT EXISTS)/i, 'CREATE TABLE IF NOT EXISTS ').replace(/ REFERENCES [\w."]+ ?\([^)]*\)( ON DELETE CASCADE)?/gi, '')];
  if (/^ALTER TABLE .* ADD CONSTRAINT \w+ (PRIMARY KEY|UNIQUE) /i.test(s)) return [s];
  if (/^ALTER TABLE .* ADD COLUMN/i.test(s)) return addColumns(s);
  if (/^DO /i.test(s)) {
    // columns that the API adds to Saturno tables, written inside guarded DO blocks
    return [...stmt.matchAll(/ALTER TABLE [\w."]+ ADD COLUMN[^;]*;/gi)].flatMap(x => addColumns(x[0].slice(0, -1)));
  }
  if (english) {
    const t = /pg_temp\.rename_table\('(\w+)', '(\w+)'\)/.exec(s);
    if (t) return t[1] === t[2] ? [] : [`ALTER TABLE ${t[1]} RENAME TO ${t[2]}`];
    const c = /pg_temp\.rename_column\('(\w+)', '(\w+)', '(\w+)'\)/.exec(s);
    if (c) return [`ALTER TABLE ${c[1]} RENAME COLUMN ${c[2]} TO ${c[3]}`];
  }
  return [];
}

/** base/V1 is the whole Saturno structure: only its tables and keys sections matter here (the compatibility functions and
 * the routines have bodies the statement splitter must not read) */
function structureOnly(file, sql) {
  // only db/base/V1 (db/master/V1 has the same name and is not the structure)
  if (path.basename(file) !== 'V1__baseline.sql' || path.basename(path.dirname(file)) !== 'base') return sql;
  const start = sql.indexOf('= 2) tabelas'), end = sql.indexOf('= 4) rotinas');
  // without the markers the splitter would read the plpgsql bodies and generate wrong classes silently: stop loud
  if (start < 0 || end < 0) throw new Error(`${path.basename(file)}: section markers "= 2) tabelas" / "= 4) rotinas" not found`);
  return sql.slice(sql.indexOf('\n', start) + 1, sql.lastIndexOf('\n', end));
}

function migrations(dir) {
  return fs.readdirSync(dir).filter(f => /^V\d+__.*\.sql$/.test(f))
    .sort((a, b) => Number(/^V(\d+)/.exec(a)[1]) - Number(/^V(\d+)/.exec(b)[1])).map(f => path.join(dir, f));
}

function schema(name, files) {
  const lines = [`CREATE SCHEMA ${name};`, `SET SCHEMA ${name};`];
  for (const f of files)
    for (const st of statements(structureOnly(f, fs.readFileSync(f, 'utf8').replace(/^﻿/, ''))))
      for (const k of keep(st)) lines.push(k + ';');
  return lines;
}

const tenantFiles = [...migrations(path.join(DB, 'base')), ...(english ? migrations(path.join(DB, 'rename', 'base')) : [])];
const masterFiles = [...migrations(path.join(DB, 'master')), ...(english ? migrations(path.join(DB, 'rename', 'master')) : [])];
const out = [...schema('tenant', tenantFiles), ...schema('master', masterFiles)];
fs.mkdirSync(path.dirname(OUT), { recursive: true });
fs.writeFileSync(OUT, '-- GERADO por tools/jooq/ddl-para-jooq.js: só para o jOOQ (DDLDatabase). Não rode num banco.\n' + out.join('\n') + '\n');
console.log(`${out.length} comandos em ${path.relative(ROOT, OUT)}${english ? ' (nomes em inglês)' : ''}`);
