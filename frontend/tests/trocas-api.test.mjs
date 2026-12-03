import { test } from 'node:test';
import assert from 'node:assert/strict';
import { vendasApi } from '../js/vendasApi.js';

test('RF0044 envia a escolha explícita inclusive false', async () => {
  const original = globalThis.fetch;
  const chamadas = [];
  globalThis.fetch = async (url, options) => {
    chamadas.push({url, options});
    return {ok:true, status:200, json:async () => ({status:'TROCADO'})};
  };
  try {
    for (const escolha of [true, false]) {
      await vendasApi.receberTroca(7, escolha);
      const chamada = chamadas.at(-1);
      assert.equal(chamada.url, '/api/v1/admin/trocas/7/recebimento');
      assert.deepEqual(JSON.parse(chamada.options.body), {retornarEstoque:escolha});
    }
  } finally { globalThis.fetch = original; }
});
