/*
 * Local database of the device (SQLite encrypted with SQLCipher; the key lives in the Keychain/Keystore, see secrets.ts):
 *   faces   — faces of the last sync (normalized descriptors; no photo and no CPF)
 *   punches — punches made on the device; they leave when the server confirms them (offline queue)
 *   meta    — small values (last sync, clock offset, cached copies); keys in storage/keys.ts
 * The schema is versioned: storage/migrations.ts.
 */
import * as SQLite from 'expo-sqlite';
import { DAY_MS } from '@/constants/time';
import { localDay } from '@/utils/dates';
import type { FaceLocal } from '@/types/face';
import type { Clock } from '@/types/clock';
import { PunchStatus, type Punch } from '@/types/punch';
import { storedNr1 } from '@/api/punches/nr1';
import { isObject, parseJson } from '@/utils/object';
import { databaseKey } from './secrets';
import { MetaKey } from './keys';
import { migrate, type MigrationDb } from './migrations';

export { PunchStatus, type Punch } from '@/types/punch';

const DATABASE_FILE = 'projecterp.db';
/** confirmed punches older than this leave the device (the server already has them) */
const CONFIRMED_PUNCH_RETENTION_DAYS = 40;
/** receipts list: most recent punches of one employment */
const RECEIPTS_LIMIT = 200;

let open: Promise<SQLite.SQLiteDatabase> | null = null;
/** false = the build has no SQLCipher (e.g. Expo Go): the database works but is NOT encrypted */
export let databaseEncrypted = false;

export function database(): Promise<SQLite.SQLiteDatabase> {
  if (!open) {
    open = (async () => {
      const key = await databaseKey(); // hexadecimal only: safe inside the PRAGMA
      const openWithKey = async () => {
        const db = await SQLite.openDatabaseAsync(DATABASE_FILE);
        try {
          await db.execAsync(`PRAGMA key = "x'${key}'"`);
          await db.getFirstAsync('SELECT count(*) AS n FROM sqlite_master'); // checks the key opens the file
          return db;
        } catch (error) {
          await db.closeAsync().catch(() => {});
          throw error;
        }
      };
      let db: SQLite.SQLiteDatabase;
      try {
        db = await openWithKey();
      } catch (error) {
        // a file this key cannot open (lost key, file of another installation): nobody can read it anyway, so it is
        // recreated empty instead of locking the app; faces come back on the next sync
        if (!/not a database|error 26|SQLITE_NOTADB/i.test(String(error))) throw error;
        await SQLite.deleteDatabaseAsync(DATABASE_FILE).catch(() => {});
        db = await openWithKey();
      }
      const cipher = await db.getFirstAsync<{ cipher_version?: string }>('PRAGMA cipher_version');
      databaseEncrypted = !!cipher?.cipher_version;
      await db.execAsync('PRAGMA journal_mode = WAL;');
      // the transactions of the migrations run on THIS connection (the one that received the SQLCipher key)
      await migrate(db as unknown as MigrationDb);
      return db;
    })().catch((error: unknown) => {
      open = null;
      throw error;
    });
  }
  return open;
}

/* ---------------- meta ---------------- */

export async function readMeta<T>(key: string): Promise<T | null> {
  const row = await (
    await database()
  ).getFirstAsync<{ value: string }>('SELECT value FROM meta WHERE key = ?', key);
  if (!row) return null;
  try {
    return JSON.parse(row.value) as T;
  } catch {
    return null;
  }
}

export async function saveMeta(key: string, value: unknown): Promise<void> {
  await (
    await database()
  ).runAsync(
    'INSERT INTO meta (key, value) VALUES (?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value',
    key,
    JSON.stringify(value),
  );
}

export async function deleteMeta(key: string): Promise<void> {
  await (await database()).runAsync('DELETE FROM meta WHERE key = ?', key);
}

/** values whose key starts with the prefix (e.g. the HR photo queue) */
export async function metasWithPrefix<T>(prefix: string): Promise<{ key: string; value: T }[]> {
  const rows = await (
    await database()
  ).getAllAsync<{ key: string; value: string }>(
    'SELECT key, value FROM meta WHERE substr(key, 1, ?) = ? ORDER BY key',
    prefix.length,
    prefix,
  );
  const entries: { key: string; value: T }[] = [];
  for (const row of rows) {
    try {
      entries.push({ key: row.key, value: JSON.parse(row.value) as T });
    } catch {
      /* unreadable value: skipped */
    }
  }
  return entries;
}

export const readClock = () => readMeta<Clock>(MetaKey.clock);
export const saveClock = (clock: Clock) => saveMeta(MetaKey.clock, clock);

/* ---------------- faces ---------------- */

/** replaces the whole list (people who left or were dismissed disappear from the device) */
export async function replaceFaces(faces: FaceLocal[]): Promise<void> {
  const db = await database();
  // withTransactionAsync uses THIS connection (which received the SQLCipher key); withExclusiveTransactionAsync opens
  // another connection without the key and SQLite answers "error 26: file is not a database"
  await db.withTransactionAsync(async () => {
    await db.runAsync('DELETE FROM faces');
    for (const face of faces)
      await db.runAsync(
        'INSERT INTO faces (pk, data) VALUES (?, ?)',
        face.pk,
        JSON.stringify(face),
      );
  });
  await saveMeta(MetaKey.facesSyncedAt, Date.now());
}

/** saves/replaces ONE registration (a photo taken by HR without internet already works on this device) */
export async function saveFace(face: FaceLocal): Promise<void> {
  await (
    await database()
  ).runAsync(
    'INSERT INTO faces (pk, data) VALUES (?, ?) ON CONFLICT(pk) DO UPDATE SET data = excluded.data',
    face.pk,
    JSON.stringify(face),
  );
}

export async function readFace(pk: string): Promise<FaceLocal | null> {
  const row = await (
    await database()
  ).getFirstAsync<{ data: string }>('SELECT data FROM faces WHERE pk = ?', pk);
  return row ? (JSON.parse(row.data) as FaceLocal) : null;
}

export async function readFaces(): Promise<FaceLocal[]> {
  const rows = await (await database()).getAllAsync<{ data: string }>('SELECT data FROM faces');
  const faces: FaceLocal[] = [];
  for (const row of rows) {
    try {
      faces.push(JSON.parse(row.data) as FaceLocal);
    } catch {
      /* corrupted row: skipped */
    }
  }
  return faces;
}

/* ---------------- punches ---------------- */

interface PunchRow {
  local_id: string;
  pk: string;
  name: string;
  punched_at: string;
  status: PunchStatus;
  nsr: string | null;
  message: string | null;
  attempts: number;
  data: string;
}

function fromRow(row: PunchRow): Punch {
  const parsed = parseJson(row.data);
  const extra: Partial<Punch> = isObject(parsed) ? (parsed as Partial<Punch>) : {};
  return {
    localId: row.local_id,
    pk: row.pk,
    name: row.name,
    punchedAt: row.punched_at,
    status: row.status,
    nsr: row.nsr,
    message: row.message,
    attempts: row.attempts,
    geo: extra.geo ?? null,
    receipt: extra.receipt ?? null,
    face: storedNr1(extra.face),
  };
}

export async function savePunch(punch: Punch): Promise<void> {
  await (
    await database()
  ).runAsync(
    `INSERT INTO punches (local_id, pk, name, punched_at, status, nsr, message, attempts, data) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
     ON CONFLICT(local_id) DO UPDATE SET status = excluded.status, nsr = excluded.nsr, message = excluded.message, attempts = excluded.attempts, data = excluded.data`,
    punch.localId,
    punch.pk,
    punch.name,
    punch.punchedAt,
    punch.status,
    punch.nsr,
    punch.message,
    punch.attempts,
    JSON.stringify({ geo: punch.geo, receipt: punch.receipt ?? null, face: punch.face ?? null }),
  );
}

export async function pendingPunches(): Promise<Punch[]> {
  const rows = await (
    await database()
  ).getAllAsync<PunchRow>(
    'SELECT * FROM punches WHERE status IN (?, ?) ORDER BY punched_at',
    PunchStatus.Pending,
    PunchStatus.Error,
  );
  return rows.map(fromRow);
}

export async function punchesOfDay(pk: string, day: string): Promise<Punch[]> {
  const rows = await (
    await database()
  ).getAllAsync<PunchRow>(
    'SELECT * FROM punches WHERE pk = ? AND substr(punched_at, 1, 10) >= ? ORDER BY punched_at',
    pk,
    day,
  );
  return rows.map(fromRow).filter((punch) => localDay(new Date(punch.punchedAt)) === day);
}

/** punches of one employment made on this device (receipts), newest first */
export async function punchesOf(pk: string): Promise<Punch[]> {
  const rows = await (
    await database()
  ).getAllAsync<PunchRow>(
    'SELECT * FROM punches WHERE pk = ? ORDER BY punched_at DESC LIMIT ?',
    pk,
    RECEIPTS_LIMIT,
  );
  return rows.map(fromRow);
}

export async function readPunch(localId: string): Promise<Punch | null> {
  const row = await (
    await database()
  ).getFirstAsync<PunchRow>('SELECT * FROM punches WHERE local_id = ?', localId);
  return row ? fromRow(row) : null;
}

export async function lastPunch(pks: string[]): Promise<string | null> {
  if (!pks.length) return null;
  const placeholders = pks.map(() => '?').join(',');
  const row = await (
    await database()
  ).getFirstAsync<{ latest: string | null }>(
    `SELECT max(punched_at) AS latest FROM punches WHERE pk IN (${placeholders})`,
    ...pks,
  );
  return row?.latest ?? null;
}

/** confirmed punches older than CONFIRMED_PUNCH_RETENTION_DAYS leave the device (the server already has them) */
export async function clearOldPunches(): Promise<void> {
  const limit = new Date(Date.now() - CONFIRMED_PUNCH_RETENTION_DAYS * DAY_MS).toISOString();
  await (
    await database()
  ).runAsync('DELETE FROM punches WHERE status = ? AND punched_at < ?', PunchStatus.Ok, limit);
}

/** disconnecting the device: deletes everything it stored */
export async function deleteAll(): Promise<void> {
  const db = await database();
  await db.execAsync('DELETE FROM faces; DELETE FROM punches; DELETE FROM meta;');
}
