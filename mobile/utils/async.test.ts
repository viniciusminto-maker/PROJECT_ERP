import { test } from 'node:test';
import assert from 'node:assert/strict';
import { answerWithin } from './async.ts';

const after = <T>(ms: number, value: T) => new Promise<T>((ok) => setTimeout(() => ok(value), ms));

test('answerWithin: a resposta que chega a tempo é usada', async () => {
  assert.deepEqual(await answerWithin(after(5, ['msg']), 200), ['msg']);
});

test('answerWithin: atrasada ou com erro devolve undefined (o app usa a cópia do aparelho)', async () => {
  const started = Date.now();
  assert.equal(await answerWithin(after(300, 1), 20), undefined);
  assert.ok(Date.now() - started < 200, 'não espera a requisição inteira');
  assert.equal(await answerWithin(Promise.reject(new Error('sem rede')), 200), undefined);
  assert.equal(await answerWithin(null, 200), undefined);
});

test('answerWithin: a resposta atrasada continua e termina (grava a cópia para a próxima vez)', async () => {
  let saved = false;
  const request = after(40, 2).then((v) => {
    saved = true;
    return v;
  });
  assert.equal(await answerWithin(request, 5), undefined);
  await after(80, null);
  assert.equal(saved, true);
});

test('answerWithin: sem waitMs espera a requisição inteira, como antes', async () => {
  assert.equal(await answerWithin(after(30, 3)), 3);
});
