import { test } from 'node:test';
import assert from 'node:assert/strict';
import { corCategoria, limitesPeriodo, periodoInvalido, gerarCsv } from '../js/analise-vendas-utils.js';

test('RF0056 RN0072 datas exatas, bissexto e limites', () => {
  assert.deepEqual(limitesPeriodo('2025-11-10', '2026-03-15'), { inicio: '2025-11-10', fim: '2026-03-15' });
  assert.equal(periodoInvalido('2024-02-29', '2024-02-29'), null);
  assert.equal(periodoInvalido('2025-01-15', '2026-12-10'), null);
  for (const [a,b] of [['2025-01-01','2027-01-01'],['2026-12-10','2026-12-09'],['2026-02-29','2026-03-01'],['2026-04-31','2026-05-01'],['','2026-12-01']])
    assert.ok(periodoInvalido(a,b));
});
test('RNF0043 cores independem da ordem de seleção', () => {
  const categorias = ['FACE', 'MAQUIAGEM', 'LABIOS', 'OLHOS', 'SKINCARE', 'HIDRATANTES', 'BRUMA', 'LIMPEZA_FACIAL'];
  assert.equal(new Set(categorias.map(corCategoria)).size, 8);
  assert.equal(corCategoria('SKINCARE'), categorias.map(corCategoria)[4]);
});
test('RF0058 CSV preserva snapshot, zeros, centavos e protege texto', () => {
  const resultado = { inicio:'2026-10-01', fim:'2026-11-30', meses:['2026-10','2026-11'], series:[
    {categoria:'FACE', descricao:'Face; "ação"', valores:[1234.56,0]},
    {categoria:'=1+1', descricao:' @SUM(A1)', valores:[2,3]},
  ]};
  const csv = gerarCsv(resultado);
  assert.equal(csv.charCodeAt(0), 0xFEFF);
  assert.ok(csv.includes('"Face; ""ação""";1234,56'));
  assert.ok(csv.includes('"11/2026";"FACE";"Face; ""ação""";0,00'));
  assert.ok(csv.includes('"\'=1+1";"\' @SUM(A1)";2,00'));
  assert.equal(csv.trim().split('\r\n').length, 5);
});
