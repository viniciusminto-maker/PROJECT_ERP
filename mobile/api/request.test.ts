import { test, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import {
  AuthKind,
  NO_CONNECTION_MESSAGE,
  RequestError,
  RequestErrorType,
  ResponseType,
  authHeaders,
  isNetworkError,
  request,
  requestRaw,
} from './request.ts';

const realFetch = globalThis.fetch;
afterEach(() => {
  globalThis.fetch = realFetch;
});

interface Call {
  url: string;
  init: RequestInit;
}

/** stubs fetch with one answer and records the calls */
function stubFetch(answer: (call: Call) => Promise<Response> | Response): Call[] {
  const calls: Call[] = [];
  globalThis.fetch = (async (url: string, init: RequestInit) => {
    const call = { url, init };
    calls.push(call);
    return answer(call);
  }) as typeof fetch;
  return calls;
}

const json = (status: number, body: unknown) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });

test('OK answer: parsed body, JSON body sent with the method and headers', async () => {
  const calls = stubFetch(() => json(200, { ok: true }));
  const answer = await request<{ ok: boolean }>({
    base: 'https://s',
    path: '/api/x',
    method: 'POST',
    body: { a: 1 },
  });
  assert.deepEqual(answer, { ok: true });
  assert.equal(calls[0]?.url, 'https://s/api/x');
  assert.equal(calls[0]?.init.method, 'POST');
  assert.equal(calls[0]?.init.body, '{"a":1}');
  assert.deepEqual(calls[0]?.init.headers, {
    Accept: 'application/json',
    'Content-Type': 'application/json',
  });
});

test('HTTP error: message from "message", decisions by code; status and data kept', async () => {
  stubFetch(() =>
    json(403, { status: 403, message: 'Sem credencial', code: 'EMPLOYEE_CREDENTIAL' }),
  );
  const error = await request({ base: 'b', path: '/p' }).catch((e: unknown) => e);
  assert.ok(error instanceof RequestError);
  assert.equal(error.type, RequestErrorType.Http);
  assert.equal(error.message, 'Sem credencial');
  assert.equal(error.status, 403);
  assert.equal(error.code, 'EMPLOYEE_CREDENTIAL');
  assert.equal(error.needsFace, true);
  assert.equal(error.revoked, false);
  assert.equal(error.network, false);

  // people manager grant: same need of the face, other code
  stubFetch(() => json(403, { message: 'Reconheça', code: 'EMPLOYEE_CREDENTIAL_REQUIRED' }));
  const manager = await request({ base: 'b', path: '/p' }).catch((e: unknown) => e);
  assert.ok(manager instanceof RequestError);
  assert.equal(manager.needsFace, true);

  // another 403 (company, route): not a face problem; the old body is not read any more
  stubFetch(() => json(403, { message: 'Outra empresa', code: 'COMPANY_FORBIDDEN' }));
  const company = await request({ base: 'b', path: '/p' }).catch((e: unknown) => e);
  assert.ok(company instanceof RequestError);
  assert.equal(company.needsFace, false);
  assert.equal(company.message, 'Outra empresa');
  stubFetch(() => json(403, { error: 'velho', credencialColaborador: true }));
  const old = await request({ base: 'b', path: '/p' }).catch((e: unknown) => e);
  assert.ok(old instanceof RequestError);
  assert.equal(old.needsFace, false);
  assert.equal(old.message, 'Erro 403');

  stubFetch(() => new Response('<html>', { status: 401 }));
  const revoked = await request({ base: 'b', path: '/p' }).catch((e: unknown) => e);
  assert.ok(revoked instanceof RequestError);
  assert.equal(revoked.message, 'Erro 401');
  assert.equal(revoked.revoked, true);
  assert.deepEqual(revoked.data, {});
});

test('no network and timeout become a network RequestError', async () => {
  stubFetch(() => Promise.reject(new TypeError('Network request failed')));
  const offline = await request({ base: 'b', path: '/p' }).catch((e: unknown) => e);
  assert.ok(isNetworkError(offline));
  assert.equal((offline as Error).message, NO_CONNECTION_MESSAGE);

  stubFetch(
    ({ init }) =>
      new Promise((_, reject) =>
        init.signal?.addEventListener('abort', () => reject(new Error('aborted'))),
      ),
  );
  const slow = await request({ base: 'b', path: '/p', timeoutMs: 5 }).catch((e: unknown) => e);
  assert.ok(isNetworkError(slow));
});

test('empty or non-JSON OK body: {} by default, network when nonJsonIsNetwork', async () => {
  stubFetch(() => new Response('', { status: 200 }));
  assert.deepEqual(await request({ base: 'b', path: '/p' }), {});
  stubFetch(() => new Response('<html>tunnel</html>', { status: 200 }));
  const tunnel = await request({ base: 'b', path: '/p', nonJsonIsNetwork: true }).catch(
    (e: unknown) => e,
  );
  assert.ok(isNetworkError(tunnel));
  // 204 of the API (logout, message read) is an answer, even where non-JSON means no network
  stubFetch(() => new Response(null, { status: 204 }));
  assert.deepEqual(await request({ base: 'b', path: '/p', nonJsonIsNetwork: true }), {});
});

test('requestRaw returns error statuses instead of throwing', async () => {
  stubFetch(() => json(401, { status: 401, message: 'Código', code: 'MFA_CODE_REQUIRED' }));
  assert.deepEqual(await requestRaw({ base: 'b', path: '/p' }), {
    status: 401,
    ok: false,
    data: { status: 401, message: 'Código', code: 'MFA_CODE_REQUIRED' },
  });
});

test('binary answer comes back as base64', async () => {
  stubFetch(() => new Response(new Uint8Array([37, 80, 68, 70]), { status: 200 }));
  assert.equal(
    await request<string>({ base: 'b', path: '/pdf', responseType: ResponseType.Base64 }),
    'JVBERg==',
  );
});

test('auth headers per kind; employee credential only when valid and covering the pk', () => {
  const credential = { token: 'cred', pks: ['10'], expiresAt: 2_000 };
  assert.deepEqual(authHeaders({ kind: AuthKind.Device, token: 'dvc', credential, pk: '10' }, 1), {
    Authorization: 'Device dvc',
    'X-Colaborador': 'cred',
  });
  assert.deepEqual(authHeaders({ kind: AuthKind.Device, token: 'dvc', credential }, 1), {
    Authorization: 'Device dvc',
    'X-Colaborador': 'cred',
  });
  assert.deepEqual(authHeaders({ kind: AuthKind.Device, token: 'dvc', credential, pk: '11' }, 1), {
    Authorization: 'Device dvc',
  });
  assert.deepEqual(authHeaders({ kind: AuthKind.Device, token: 'dvc', credential }, 3_000), {
    Authorization: 'Device dvc',
  });
  assert.deepEqual(authHeaders({ kind: AuthKind.Device, token: '' }, 1), {});
  assert.deepEqual(authHeaders({ kind: AuthKind.Bearer, token: 't' }, 1), {
    Authorization: 'Bearer t',
  });
  assert.deepEqual(
    authHeaders({ kind: AuthKind.Warehouse, deviceToken: 'dvc', credential: 'alx' }, 1),
    { Authorization: 'Device dvc', 'X-Almox': 'alx' },
  );
  assert.deepEqual(
    authHeaders({ kind: AuthKind.Warehouse, deviceToken: 'dvc', credential: null }, 1),
    { Authorization: 'Device dvc' },
  );
  assert.deepEqual(authHeaders({ kind: AuthKind.None }, 1), {});
});
