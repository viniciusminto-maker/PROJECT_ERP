import { test } from 'node:test';
import assert from 'node:assert/strict';
import { deviceInfoOf, isMfaCode, loginFromApi, loginToApi } from './mapper.ts';

test('deviceInfoOf: company name falls back to the tenant; device name to the device user', () => {
  assert.deepEqual(deviceInfoOf({ companyName: 'ACME', tenant: 't1', deviceName: 'Portaria' }), {
    tenant: 't1',
    companyName: 'ACME',
    deviceName: 'Portaria',
  });
  assert.deepEqual(deviceInfoOf({ tenant: 't1', username: 'device:tablet-2', deviceName: null }), {
    tenant: 't1',
    companyName: 't1',
    deviceName: 'tablet-2',
  });
  assert.deepEqual(deviceInfoOf({}), { tenant: '', companyName: '', deviceName: '' });
});

test('login body and answer keep the API field names inside the mapper', () => {
  assert.deepEqual(loginToApi({ user: 'ana', password: 'x', tenantHint: 't1' }), {
    username: 'ana',
    password: 'x',
    tenantHint: 't1',
  });
  assert.deepEqual(loginToApi({ user: 'ana', password: 'x', code: '123456' }), {
    username: 'ana',
    password: 'x',
    tenantHint: '',
    code: '123456',
  });
  assert.deepEqual(loginFromApi(401, false, { message: 'Código', code: 'MFA_CODE_REQUIRED' }), {
    status: 401,
    ok: false,
    token: undefined,
    user: undefined,
    tenant: undefined,
    companyName: undefined,
    mfaRequired: true,
    error: 'Código',
    code: 'MFA_CODE_REQUIRED',
  });
  assert.equal(loginFromApi(401, false, { code: 'MFA_CODE_INVALID' }).mfaRequired, true);
  const wrong = loginFromApi(401, false, {
    message: 'usuário ou senha inválidos',
    code: 'INVALID_CREDENTIALS',
  });
  assert.equal(wrong.mfaRequired, false);
  assert.equal(wrong.error, 'usuário ou senha inválidos');
  assert.equal(wrong.code, 'INVALID_CREDENTIALS');
  const ok = loginFromApi(200, true, { token: 't', username: 'Ana', companyName: 'ACME' });
  assert.equal(ok.companyName, 'ACME');
  assert.equal(ok.user, 'Ana');
  assert.equal(ok.code, '');
});

test('isMfaCode: only the authenticator codes', () => {
  assert.equal(isMfaCode('MFA_CODE_REQUIRED'), true);
  assert.equal(isMfaCode('MFA_CODE_INVALID'), true);
  assert.equal(isMfaCode('INVALID_CREDENTIALS'), false);
  assert.equal(isMfaCode(''), false);
});
