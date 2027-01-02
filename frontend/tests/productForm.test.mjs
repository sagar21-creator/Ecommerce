import test from 'node:test';
import assert from 'node:assert/strict';
import { toForm } from '../lib/productForm.mjs';

const product = (stock) => ({ id: 1, title: 'T', features: [], specifications: {}, images: [],
  variants: [{ id: 7, sku: 'A', stock, options: { Size: '50 ml' }, gtin: null, costPrice: null, hsnCode: null }] });

// R-08: what the server would do with a saved row: stock = stock + (form stock - stockBefore)
const apply = (server, v) => server + (v.stock - v.stockBefore);

test('a loaded row remembers the stock it was opened with', () => {
  assert.equal(toForm(product(10)).variants[0].stockBefore, 10);
});

test('saving twice does not apply the change twice once the form is reloaded after the first save', () => {
  let server = 10;
  let form = toForm(product(server));
  form.variants[0].stock = 12;                       // admin adds 2
  server = apply(server, form.variants[0]);          // first save
  assert.equal(server, 12);
  form = toForm(product(server));                    // reload after save (the fix)
  server = apply(server, form.variants[0]);          // second save, nothing changed
  assert.equal(server, 12);
});

test('without a reload the old baseline would repeat the change', () => {
  let server = 10;
  const form = toForm(product(server));
  form.variants[0].stock = 12;
  server = apply(server, form.variants[0]);
  server = apply(server, form.variants[0]);          // stale form saved again
  assert.equal(server, 14);                          // this is the bug the reload prevents
});
