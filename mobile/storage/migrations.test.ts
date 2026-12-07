import { test } from 'node:test';
import assert from 'node:assert/strict';
import { DatabaseSync } from 'node:sqlite';
import {
  metaFromLegacy,
  migrate,
  SCHEMA_VERSION,
  type MigrationDb,
  type SqlValue,
} from './migrations.ts';

/** node:sqlite behind the expo-sqlite subset used by the migrations */
function wrap(db: DatabaseSync, failOn?: RegExp): MigrationDb {
  const check = (sql: string) => {
    if (failOn?.test(sql)) throw new Error('simulated failure');
  };
  return {
    execAsync: async (sql) => {
      check(sql);
      db.exec(sql);
    },
    getAllAsync: async <T>(sql: string, ...params: SqlValue[]) =>
      db.prepare(sql).all(...params) as T[],
    getFirstAsync: async <T>(sql: string, ...params: SqlValue[]) =>
      (db.prepare(sql).get(...params) as T | undefined) ?? null,
    runAsync: async (sql, ...params) => {
      check(sql);
      return db.prepare(sql).run(...params);
    },
    withTransactionAsync: async (task) => {
      db.exec('BEGIN');
      try {
        await task();
        db.exec('COMMIT');
      } catch (e) {
        db.exec('ROLLBACK');
        throw e;
      }
    },
  };
}

/** a database as app 3.1.0 leaves it */
function legacyDatabase(): DatabaseSync {
  const db = new DatabaseSync(':memory:');
  db.exec(`
    CREATE TABLE faces (pk TEXT PRIMARY KEY NOT NULL, dados TEXT NOT NULL);
    CREATE TABLE tickets (
      id_local TEXT PRIMARY KEY NOT NULL, pk TEXT NOT NULL, nome TEXT NOT NULL, dt_marc TEXT NOT NULL,
      status TEXT NOT NULL DEFAULT 'pend', nsr TEXT, msg TEXT, tentativas INTEGER NOT NULL DEFAULT 0, dados TEXT NOT NULL DEFAULT '{}');
    CREATE INDEX ix_tickets_status ON tickets(status);
    CREATE TABLE meta (k TEXT PRIMARY KEY NOT NULL, v TEXT NOT NULL);
  `);
  const ticket = db.prepare('INSERT INTO tickets VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)');
  ticket.run(
    'rn_1_abc',
    '10',
    'Ana',
    '2026-11-10T11:00:00.000Z',
    'pend',
    null,
    null,
    0,
    JSON.stringify({ geo: { lat: 1, lng: 2, precisao: 5 }, comprovante: null, rosto: { a: 1 } }),
  );
  ticket.run(
    'rn_2_def',
    '10',
    'Ana',
    '2026-11-09T11:00:00.000Z',
    'ok',
    '77',
    null,
    1,
    JSON.stringify({ comprovante: { nsr: 77, serie: 'S', empregador: { nome: 'ACME' } } }),
  );
  ticket.run('rn_3_ghi', '11', 'Bia', '2026-11-08T11:00:00.000Z', 'err', null, 'recusada', 3, 'x');
  db.prepare('INSERT INTO faces VALUES (?, ?)').run(
    '10',
    JSON.stringify({
      pk: '10',
      nome: 'Ana',
      grupo: 'g1',
      vinculos: [{ pk: 10, folha: '5', empresa: 'ACME', vinculo: '1', nr1: true, cargo: 'Op' }],
      descritores: [[0.1, 0.2]],
      base: 1,
    }),
  );
  const meta = db.prepare('INSERT INTO meta VALUES (?, ?)');
  const put = (key: string, value: unknown) => meta.run(key, JSON.stringify(value));
  put('faces_em', 123);
  put('relogio', { diferenca: 900, medidoEm: 456 });
  put('empresa', 'ACME');
  put('tenant', 't1');
  put('aparelho', 'Portaria');
  put('senha:adm:joao', { login: 'joao', sal: 's', hash: 'h', iter: 150000, em: 1 });
  put('senha:almox:maria', {
    login: 'Maria',
    sal: 's2',
    hash: 'h2',
    iter: 150000,
    em: 2,
    extra: { cred: 'c', expira: '2026-12-01' },
  });
  put('mensagens:10', [{ id: 1, texto: 'Oi', duracao: 8 }]);
  put('docs_pend:10', 2);
  put('rh:pend:10', {
    pk: '10',
    nome: 'Ana',
    imageBase64: 'img',
    descriptors: [[1]],
    grant: 'g',
    rh: 'Gestor',
    feitoEm: 'when',
    forcar: false,
    erro: 'parecido',
    msg: 'Muito parecido',
  });
  put('rh:gestor:10', { grant: 'g', expira: '2026-12-01', nome: 'Gestor' });
  put('rh:lista', [{ PK_ID_HS_TB_01170: 10, NOME: 'Ana', CRACHA: 7, HAS_FACE: 1 }]);
  put('espelho:10:0', {
    v: { periodo: { ini: 'a', fim: 'b' }, dias: [{ data: 'd', status: 'falta', marcas: [] }] },
    em: 789,
  });
  put('epi:fila', [{ tipo: 'inv' }]);
  meta.run('quebrado', '{nao json');
  return db;
}

const metaOf = (db: DatabaseSync) =>
  Object.fromEntries(
    (db.prepare('SELECT key, value FROM meta').all() as { key: string; value: string }[]).map(
      (row) => [row.key, JSON.parse(row.value === '{nao json' ? '"<raw>"' : row.value)],
    ),
  );

test('v1 migrates every punch, face and meta row of app 3.1.0, then drops the old tables', async () => {
  const db = legacyDatabase();
  await migrate(wrap(db));

  assert.equal(
    (db.prepare('PRAGMA user_version').get() as { user_version: number }).user_version,
    1,
  );
  const tables = (
    db.prepare("SELECT name FROM sqlite_master WHERE type IN ('table', 'index')").all() as {
      name: string;
    }[]
  ).map((row) => row.name);
  assert.ok(!tables.includes('tickets'));
  assert.ok(!tables.includes('ix_tickets_status'));
  assert.ok(tables.includes('ix_punches_status'));

  const punches = db.prepare('SELECT * FROM punches ORDER BY local_id').all() as Record<
    string,
    unknown
  >[];
  assert.equal(punches.length, 3);
  assert.deepEqual(
    { ...punches[0], data: JSON.parse(String(punches[0]?.data)) },
    {
      local_id: 'rn_1_abc',
      pk: '10',
      name: 'Ana',
      punched_at: '2026-11-10T11:00:00.000Z',
      status: 'pending',
      nsr: null,
      message: null,
      attempts: 0,
      data: { geo: { lat: 1, lng: 2, accuracy: 5 }, receipt: null, face: { a: 1 } },
    },
  );
  assert.deepEqual(
    punches.map((p) => [p.status, p.nsr, p.message, p.attempts]),
    [
      ['pending', null, null, 0],
      ['ok', '77', null, 1],
      ['error', null, 'recusada', 3],
    ],
  );
  assert.deepEqual(JSON.parse(String(punches[1]?.data)), {
    geo: null,
    receipt: { nsr: 77, series: 'S', employer: { name: 'ACME' } },
    face: null,
  });

  const face = JSON.parse(
    String((db.prepare('SELECT data FROM faces WHERE pk = ?').get('10') as { data: string }).data),
  );
  assert.deepEqual(face, {
    pk: '10',
    name: 'Ana',
    group: 'g1',
    employments: [{ pk: '10', payroll: '5', company: 'ACME', number: '1', nr1: true, role: 'Op' }],
    descriptors: [[0.1, 0.2]],
    baseCount: 1,
  });

  const meta = metaOf(db);
  assert.deepEqual(meta, {
    facesSyncedAt: 123,
    clock: { offsetMs: 900, measuredAt: 456 },
    companyName: 'ACME',
    tenant: 't1',
    deviceName: 'Portaria',
    'password:admin:joao': {
      login: 'joao',
      salt: 's',
      hash: 'h',
      iterations: 150000,
      createdAt: 1,
    },
    'password:warehouse:maria': {
      login: 'Maria',
      salt: 's2',
      hash: 'h2',
      iterations: 150000,
      createdAt: 2,
      extra: { credential: 'c', expiresAt: '2026-12-01' },
    },
    'hrMessages:10': [{ id: 1, text: 'Oi', durationS: 8 }],
    'pendingDocuments:10': 2,
    'hr:pendingPhoto:10': {
      pk: '10',
      name: 'Ana',
      imageBase64: 'img',
      descriptors: [[1]],
      grant: 'g',
      manager: 'Gestor',
      takenAt: 'when',
      force: false,
      error: 'similar',
      message: 'Muito parecido',
    },
    'hr:manager:10': { grant: 'g', expiresAt: '2026-12-01', name: 'Gestor' },
    'hr:people': [{ id: '10', name: 'Ana', badge: 7, hasFace: true, hasDescriptor: false }],
    'timesheet:10:0': {
      value: {
        period: { start: 'a', end: 'b' },
        days: [{ date: 'd', status: 'absence', punches: [] }],
      },
      savedAt: 789,
    },
    'epi:fila': [{ tipo: 'inv' }],
    quebrado: '<raw>',
  });
});

test('v1 on a new install creates the tables; running again changes nothing', async () => {
  const db = new DatabaseSync(':memory:');
  await migrate(wrap(db));
  await migrate(wrap(db));
  assert.equal(
    (db.prepare('PRAGMA user_version').get() as { user_version: number }).user_version,
    SCHEMA_VERSION,
  );
  db.prepare(
    "INSERT INTO punches (local_id, pk, name, punched_at) VALUES ('a', '1', 'X', 't')",
  ).run();
  db.prepare("INSERT INTO faces (pk, data) VALUES ('1', '{}')").run();
  db.prepare("INSERT INTO meta (key, value) VALUES ('clock', '{}')").run();
  await migrate(wrap(db));
  assert.equal((db.prepare('SELECT count(*) AS n FROM punches').get() as { n: number }).n, 1);
  assert.equal(
    (db.prepare('SELECT status FROM punches').get() as { status: string }).status,
    'pending',
  );
});

test('v1 failing in the middle rolls back: the 3.1.0 data stays untouched', async () => {
  const db = legacyDatabase();
  await assert.rejects(migrate(wrap(db, /DROP TABLE meta/)));
  assert.equal(
    (db.prepare('PRAGMA user_version').get() as { user_version: number }).user_version,
    0,
  );
  assert.equal((db.prepare('SELECT count(*) AS n FROM tickets').get() as { n: number }).n, 3);
  assert.equal(
    (
      db.prepare("SELECT count(*) AS n FROM sqlite_master WHERE name = 'punches'").get() as {
        n: number;
      }
    ).n,
    0,
  );
  await migrate(wrap(db));
  assert.equal((db.prepare('SELECT count(*) AS n FROM punches').get() as { n: number }).n, 3);
});

test('metaFromLegacy keeps unknown keys and unreadable values', () => {
  assert.deepEqual(metaFromLegacy('epi:pacote:g', '{"a":1}'), {
    key: 'epi:pacote:g',
    value: '{"a":1}',
  });
  assert.deepEqual(metaFromLegacy('relogio', 'x'), { key: 'clock', value: 'x' });
  assert.deepEqual(metaFromLegacy('espelho:10:2', '{"periodo":{"ini":"a","fim":"b"}}'), {
    key: 'timesheet:10:2',
    value: '{"value":{"period":{"start":"a","end":"b"}}}',
  });
  // an API cache that cannot be mapped is dropped (fetched again online), never left in the old shape
  assert.deepEqual(metaFromLegacy('espelho:10:3', '{"dias":5}'), {
    key: 'timesheet:10:3',
    value: 'null',
  });
  assert.deepEqual(metaFromLegacy('mensagens:10', 'x'), { key: 'hrMessages:10', value: 'null' });
});
