/*
 * Versioned migrations of the local database (PRAGMA user_version), each one in a single transaction.
 *
 * v1 (app 3.2.0): tables, columns and keys in English. App 3.1.0 is in the field with pending punches, so every old
 * row is copied (and converted) into the new table before the old table is dropped; if anything fails the transaction
 * rolls back and the old data stays as it was.
 *   tickets(id_local, nome, dt_marc, tentativas, dados...) -> punches(local_id, name, punched_at, attempts, data...)
 *   faces(pk, dados)                                       -> faces(pk, data)
 *   meta(k, v)                                             -> meta(key, value), with the keys renamed (storage/keys.ts)
 * The PPE keys (epi:*) are copied untouched: the PPE queue migrates them when it reads them.
 */
import {
  employmentFromLegacy,
  hrMessageFromLegacy,
  hrPersonFromLegacy,
  receiptFromLegacy,
  timesheetFromLegacy,
  type LegacyEmployment,
  type LegacyHrMessage,
  type LegacyHrPerson,
  type LegacyReceipt,
  type LegacyTimesheet,
} from './legacyApi.ts';
import type { FaceLocal } from '../types/face.ts';
import { PunchStatus } from '../types/punch.ts';
import { MetaKey, VerifierScope } from './keys.ts';
import { isObject, parseJson, type Json } from '../utils/object.ts';

export type SqlValue = string | number | null;

/** the subset of expo-sqlite used by the migrations (injectable for tests) */
export interface MigrationDb {
  execAsync(sql: string): Promise<void>;
  getAllAsync<T>(sql: string, ...params: SqlValue[]): Promise<T[]>;
  getFirstAsync<T>(sql: string, ...params: SqlValue[]): Promise<T | null>;
  runAsync(sql: string, ...params: SqlValue[]): Promise<unknown>;
  withTransactionAsync(task: () => Promise<void>): Promise<void>;
}

export const CREATE_PUNCHES = `CREATE TABLE IF NOT EXISTS punches (
  local_id TEXT PRIMARY KEY NOT NULL, pk TEXT NOT NULL, name TEXT NOT NULL, punched_at TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT '${PunchStatus.Pending}', nsr TEXT, message TEXT, attempts INTEGER NOT NULL DEFAULT 0,
  data TEXT NOT NULL DEFAULT '{}');
CREATE INDEX IF NOT EXISTS ix_punches_status ON punches(status);`;
const CREATE_FACES = (table: string) =>
  `CREATE TABLE IF NOT EXISTS ${table} (pk TEXT PRIMARY KEY NOT NULL, data TEXT NOT NULL);`;
const CREATE_META = (table: string) =>
  `CREATE TABLE IF NOT EXISTS ${table} (key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL);`;

/* ---------------- pure converters of the 3.1.0 data ---------------- */

export interface LegacyPunchRow {
  id_local: string;
  pk: string;
  nome: string;
  dt_marc: string;
  status: string;
  nsr: string | null;
  msg: string | null;
  tentativas: number;
  dados: string;
}

export interface PunchRow {
  local_id: string;
  pk: string;
  name: string;
  punched_at: string;
  status: string;
  nsr: string | null;
  message: string | null;
  attempts: number;
  data: string;
}

const LEGACY_PUNCH_STATUS: Record<string, PunchStatus> = {
  pend: PunchStatus.Pending,
  ok: PunchStatus.Ok,
  err: PunchStatus.Error,
};

/** "dados" JSON of a 3.1.0 punch ({geo:{lat,lng,precisao}, comprovante, rosto}) -> "data" JSON (receipt mapped) */
export function punchDataFromLegacy(dados: string): string {
  const old = parseJson(dados);
  if (!isObject(old)) return '{}';
  const geo = isObject(old.geo)
    ? { lat: old.geo.lat, lng: old.geo.lng, accuracy: old.geo.precisao ?? null }
    : null;
  const receipt = isObject(old.comprovante)
    ? receiptFromLegacy(old.comprovante as LegacyReceipt)
    : null;
  return JSON.stringify({ geo, receipt, face: old.rosto ?? null });
}

export const punchRowFromLegacy = (row: LegacyPunchRow): PunchRow => ({
  local_id: row.id_local,
  pk: row.pk,
  name: row.nome,
  punched_at: row.dt_marc,
  status: LEGACY_PUNCH_STATUS[row.status] ?? row.status,
  nsr: row.nsr,
  message: row.msg,
  attempts: row.tentativas,
  data: punchDataFromLegacy(row.dados),
});

/** "dados" JSON of a 3.1.0 face -> "data" JSON (unreadable rows are kept as they are) */
export function faceDataFromLegacy(dados: string): string {
  const old = parseJson(dados);
  if (!isObject(old)) return dados;
  const face: FaceLocal = {
    pk: String(old.pk),
    name: String(old.nome ?? ''),
    group: (old.grupo as string | null | undefined) ?? null,
    employments: Array.isArray(old.vinculos)
      ? (old.vinculos as LegacyEmployment[]).map(employmentFromLegacy)
      : [],
    descriptors: Array.isArray(old.descritores) ? (old.descritores as number[][]) : [],
    baseCount: Number(old.base) || 1,
  };
  return JSON.stringify(face);
}

const LEGACY_SCOPES: Record<string, VerifierScope> = {
  adm: VerifierScope.Admin,
  rh: VerifierScope.Hr,
  almox: VerifierScope.Warehouse,
};

const LEGACY_HR_PHOTO_ERROR: Record<string, string> = {
  grant: 'grant',
  parecido: 'similar',
  outro: 'other',
};

const prefixed = (key: string, prefix: string): string | null =>
  key.startsWith(prefix) ? key.slice(prefix.length) : null;

function verifierFromLegacy(old: Json): Json {
  const extra = isObject(old.extra)
    ? 'cred' in old.extra || 'expira' in old.extra
      ? { credential: old.extra.cred, expiresAt: old.extra.expira }
      : old.extra
    : undefined;
  return {
    login: old.login,
    salt: old.sal,
    hash: old.hash,
    iterations: old.iter,
    createdAt: old.em,
    ...(extra ? { extra } : {}),
  };
}

const hrPhotoFromLegacy = (old: Json): Json => ({
  pk: old.pk,
  name: old.nome,
  imageBase64: old.imageBase64,
  descriptors: old.descriptors,
  grant: old.grant,
  manager: old.rh,
  takenAt: old.feitoEm,
  ...(old.forcar !== undefined ? { force: old.forcar } : {}),
  ...(old.erro !== undefined ? { error: LEGACY_HR_PHOTO_ERROR[String(old.erro)] ?? old.erro } : {}),
  ...(old.msg !== undefined ? { message: old.msg } : {}),
});

/** cached timesheet ({v, em} or, in older copies, the answer itself) -> {value, savedAt} with the value mapped */
const timesheetCacheFromLegacy = (old: unknown): Json => {
  const cached = isObject(old) && 'v' in old ? old.v : old;
  return {
    value: isObject(cached) ? timesheetFromLegacy(cached as unknown as LegacyTimesheet) : null,
    ...(isObject(old) && 'v' in old && old.em !== undefined ? { savedAt: old.em } : {}),
  };
};

/** cached list of API items -> list of app items (items that are not objects are dropped) */
const listFromLegacy =
  <T>(mapItem: (item: Json) => T) =>
  (old: unknown): T[] | null =>
    Array.isArray(old) ? old.filter(isObject).map(mapItem) : null;

const hrMessagesFromLegacy = listFromLegacy((item) =>
  hrMessageFromLegacy(item as unknown as LegacyHrMessage),
);
const hrPeopleFromLegacy = listFromLegacy((item) =>
  hrPersonFromLegacy(item as unknown as LegacyHrPerson),
);

/**
 * One meta row of 3.1.0 -> the row of this version (key renamed, value converted). Keys this version does not know
 * (including the PPE ones) and unreadable values keep their content.
 */
export function metaFromLegacy(key: string, value: string): { key: string; value: string } {
  const old = parseJson(value);
  const readable = old !== undefined;
  const same = (newKey: string) => ({ key: newKey, value });
  const converted = (newKey: string, convert: (old: Json) => unknown) =>
    readable && isObject(old)
      ? { key: newKey, value: JSON.stringify(convert(old)) }
      : { key: newKey, value };
  /** API caches: mapped to the app types; a copy that cannot be mapped is dropped (fetched again online) */
  const cache = (newKey: string, convert: (old: unknown) => unknown) => {
    try {
      return { key: newKey, value: JSON.stringify(readable ? convert(old) : null) };
    } catch {
      return { key: newKey, value: 'null' };
    }
  };

  switch (key) {
    case 'faces_em':
      return same(MetaKey.facesSyncedAt);
    case 'relogio':
      return converted(MetaKey.clock, (clock) => ({
        offsetMs: clock.diferenca ?? null,
        measuredAt: clock.medidoEm ?? null,
      }));
    case 'empresa':
      return same(MetaKey.companyName);
    case 'aparelho':
      return same(MetaKey.deviceName);
    case 'rh:lista':
      return cache(MetaKey.hrPeople, hrPeopleFromLegacy);
  }
  const password = prefixed(key, 'senha:');
  if (password !== null) {
    const separator = password.indexOf(':');
    const scope = LEGACY_SCOPES[password.slice(0, separator)];
    if (separator > 0 && scope)
      return converted(MetaKey.password(scope, password.slice(separator + 1)), verifierFromLegacy);
  }
  const messages = prefixed(key, 'mensagens:');
  if (messages !== null) return cache(MetaKey.hrMessages(messages), hrMessagesFromLegacy);
  const documents = prefixed(key, 'docs_pend:');
  if (documents !== null) return same(MetaKey.pendingDocuments(documents));
  const hrPhoto = prefixed(key, 'rh:pend:');
  if (hrPhoto !== null) return converted(MetaKey.hrPendingPhoto(hrPhoto), hrPhotoFromLegacy);
  const manager = prefixed(key, 'rh:gestor:');
  if (manager !== null)
    return converted(MetaKey.hrManager(manager), (grant) => ({
      grant: grant.grant,
      expiresAt: grant.expira,
      name: grant.nome,
    }));
  const timesheet = prefixed(key, 'espelho:');
  if (timesheet !== null) {
    const separator = timesheet.lastIndexOf(':');
    const periodIndex = Number(timesheet.slice(separator + 1));
    if (separator > 0 && Number.isInteger(periodIndex))
      return cache(
        MetaKey.timesheet(timesheet.slice(0, separator), periodIndex),
        timesheetCacheFromLegacy,
      );
  }
  return same(key);
}

/* ---------------- runner ---------------- */

const columnsOf = async (db: MigrationDb, table: string): Promise<string[]> =>
  (await db.getAllAsync<{ name: string }>(`PRAGMA table_info(${table})`)).map(
    (column) => column.name,
  );

async function migrateToV1(db: MigrationDb): Promise<void> {
  // punches
  await db.execAsync(CREATE_PUNCHES);
  if ((await columnsOf(db, 'tickets')).length) {
    for (const row of await db.getAllAsync<LegacyPunchRow>('SELECT * FROM tickets')) {
      const punch = punchRowFromLegacy(row);
      await db.runAsync(
        `INSERT OR REPLACE INTO punches (local_id, pk, name, punched_at, status, nsr, message, attempts, data)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)`,
        punch.local_id,
        punch.pk,
        punch.name,
        punch.punched_at,
        punch.status,
        punch.nsr,
        punch.message,
        punch.attempts,
        punch.data,
      );
    }
    await db.execAsync('DROP TABLE tickets;');
  }

  // faces
  if ((await columnsOf(db, 'faces')).includes('dados')) {
    await db.execAsync(CREATE_FACES('faces_v1'));
    for (const row of await db.getAllAsync<{ pk: string; dados: string }>(
      'SELECT pk, dados FROM faces',
    ))
      await db.runAsync(
        'INSERT INTO faces_v1 (pk, data) VALUES (?, ?)',
        row.pk,
        faceDataFromLegacy(row.dados),
      );
    await db.execAsync('DROP TABLE faces; ALTER TABLE faces_v1 RENAME TO faces;');
  } else await db.execAsync(CREATE_FACES('faces'));

  // meta
  if ((await columnsOf(db, 'meta')).includes('k')) {
    await db.execAsync(CREATE_META('meta_v1'));
    for (const row of await db.getAllAsync<{ k: string; v: string }>('SELECT k, v FROM meta')) {
      const entry = metaFromLegacy(row.k, row.v);
      await db.runAsync(
        'INSERT OR REPLACE INTO meta_v1 (key, value) VALUES (?, ?)',
        entry.key,
        entry.value,
      );
    }
    await db.execAsync('DROP TABLE meta; ALTER TABLE meta_v1 RENAME TO meta;');
  } else await db.execAsync(CREATE_META('meta'));
}

const MIGRATIONS: ((db: MigrationDb) => Promise<void>)[] = [migrateToV1];

export const SCHEMA_VERSION = MIGRATIONS.length;

/** runs the migrations the database has not run yet; each one commits together with its user_version */
export async function migrate(db: MigrationDb): Promise<void> {
  const version =
    (await db.getFirstAsync<{ user_version: number }>('PRAGMA user_version'))?.user_version ?? 0;
  for (let next = version; next < MIGRATIONS.length; next++) {
    const step = MIGRATIONS[next]!;
    await db.withTransactionAsync(async () => {
      await step(db);
      await db.execAsync(`PRAGMA user_version = ${next + 1}`);
    });
  }
}
