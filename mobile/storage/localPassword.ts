/*
 * Password checked WITHOUT internet: the server sends no verifier. After every correct login WITH internet the device
 * itself stores PBKDF2-SHA256 (150k iterations, random salt) in the encrypted database; offline, only someone who already
 * signed in on that device can sign in. Scopes: admin (mode/disconnect/sign out), hr (face registration) and warehouse
 * (with the 30-day X-Almox credential the server issues).
 */
import { pbkdf2, randomSalt, type Pbkdf2Options } from '@/services/crypto';
import { saveMeta, readMeta } from './database';
import { MetaKey, VerifierScope } from './keys';

export { VerifierScope } from './keys';

const ITERATIONS = 150_000;
const OPTIONS: Pbkdf2Options = { iterations: ITERATIONS, saltFormat: 'hex', output: 'hex' };

/** warehouse scope extra: the X-Almox credential and its expiry */
export interface WarehouseVerifierExtra {
  credential?: string;
  expiresAt?: string;
}

export interface Verifier {
  login: string;
  salt: string;
  hash: string;
  iterations: number;
  createdAt: number;
  /** scope extras (warehouse: WarehouseVerifierExtra) */
  extra?: WarehouseVerifierExtra & Record<string, unknown>;
}

export async function storeVerifier(
  scope: VerifierScope,
  login: string,
  password: string,
  extra?: Verifier['extra'],
): Promise<void> {
  const salt = await randomSalt();
  const hash = await pbkdf2(password, salt, OPTIONS);
  await saveMeta(MetaKey.password(scope, login), {
    login: login.trim(),
    salt,
    hash,
    iterations: ITERATIONS,
    createdAt: Date.now(),
    extra,
  } satisfies Verifier);
}

export async function readVerifier(scope: VerifierScope, login: string): Promise<Verifier | null> {
  return readMeta<Verifier>(MetaKey.password(scope, login));
}

/** checks without internet; throws an error with the message for the screen */
export async function verifyOffline(
  scope: VerifierScope,
  login: string,
  password: string,
): Promise<Verifier> {
  const verifier = await readVerifier(scope, login);
  if (!verifier)
    throw new Error(
      'Sem internet: este usuário ainda não entrou neste aparelho com internet. Conecte e confirme uma vez.',
    );
  const hash = await pbkdf2(password, verifier.salt, {
    ...OPTIONS,
    iterations: verifier.iterations || ITERATIONS,
  });
  if (hash !== verifier.hash) throw new Error('Usuário ou senha inválidos.');
  return verifier;
}
