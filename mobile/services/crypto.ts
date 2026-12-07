/*
 * PBKDF2-SHA256 for the passwords checked without internet (same algorithm as app 2.x). Hermes has no WebCrypto and
 * 150k iterations in plain JavaScript would take seconds, so the work is done by a transport registered by the hidden
 * WebView in components/webview/Bridge.tsx; requests made before it is ready wait in a queue.
 */
import { SECOND_MS } from '../constants/time.ts';

/** a PBKDF2 request that takes longer than this fails */
const PBKDF2_TIMEOUT_MS = 20 * SECOND_MS;
const SALT_BYTES = 16;

export type ByteFormat = 'hex' | 'base64';

export interface Pbkdf2Options {
  iterations: number;
  saltFormat: ByteFormat;
  output: ByteFormat;
}

/** message sent to the transport */
export interface Pbkdf2Request extends Pbkdf2Options {
  id: number;
  password: string;
  salt: string;
}

/** answer of the transport */
export interface Pbkdf2Reply {
  id?: number;
  ok?: boolean;
  value?: string;
  error?: string;
}

type Transport = (request: Pbkdf2Request) => void;

interface PendingCall {
  resolve: (value: string) => void;
  reject: (error: Error) => void;
}

let transport: Transport | null = null;
const pending = new Map<number, PendingCall>();
const queue: Pbkdf2Request[] = [];
let nextId = 1;

/** the WebView registers itself when its page is ready (and unregisters with null) */
export function setCryptoTransport(next: Transport | null): void {
  transport = next;
  if (next) while (queue.length) next(queue.shift()!);
}

export function resolveCryptoReply(reply: Pbkdf2Reply): void {
  const call = reply.id != null ? pending.get(reply.id) : undefined;
  if (!call || reply.id == null) return;
  pending.delete(reply.id);
  if (reply.ok && reply.value) call.resolve(reply.value);
  else call.reject(new Error(reply.error || 'Falha ao conferir a senha'));
}

/** PBKDF2-SHA256, 256 bits */
export function pbkdf2(password: string, salt: string, options: Pbkdf2Options): Promise<string> {
  return new Promise((resolve, reject) => {
    const id = nextId++;
    pending.set(id, { resolve, reject });
    const request: Pbkdf2Request = { id, password, salt, ...options };
    if (transport) transport(request);
    else queue.push(request);
    setTimeout(() => {
      if (pending.delete(id)) reject(new Error('A conferência da senha demorou demais'));
    }, PBKDF2_TIMEOUT_MS);
  });
}

/** random salt (16 bytes) in hexadecimal */
export async function randomSalt(): Promise<string> {
  const { getRandomBytesAsync } = await import('expo-crypto');
  return Array.from(await getRandomBytesAsync(SALT_BYTES), (byte) =>
    byte.toString(16).padStart(2, '0'),
  ).join('');
}
