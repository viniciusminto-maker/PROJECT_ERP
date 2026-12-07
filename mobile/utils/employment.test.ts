import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  employmentLabel,
  employmentSubtitle,
  employmentTitle,
  formatCnpj,
  isFullCnpj,
} from './employment.ts';

test('formatCnpj: 14 digits formatted, otherwise only the digits', () => {
  assert.equal(formatCnpj('12345678000190'), '12.345.678/0001-90');
  assert.equal(formatCnpj('12.345.678/0001-90'), '12.345.678/0001-90');
  assert.equal(formatCnpj('123.45'), '12345');
  assert.equal(formatCnpj(null), '');
  assert.equal(isFullCnpj('12.345.678/0001-90'), true);
  assert.equal(isFullCnpj('1234'), false);
  assert.equal(isFullCnpj(undefined), false);
});

test('employment texts: company, role and payroll, label with the number', () => {
  const employment = { pk: '7', company: 'ACME', role: 'Soldador', payroll: 123, number: '2' };
  assert.equal(employmentTitle(employment), 'ACME');
  assert.equal(employmentTitle({ pk: '7' }), 'Empresa');
  assert.equal(employmentSubtitle(employment), 'Soldador · Folha 123');
  assert.equal(employmentSubtitle({ pk: '7', badge: 'B9' }), 'Folha B9');
  assert.equal(employmentSubtitle({ pk: '7' }), 'Folha 7');
  assert.equal(employmentLabel(employment), 'Vínculo 2 · ACME');
  assert.equal(employmentLabel({ pk: '7' }), 'Empresa');
});
