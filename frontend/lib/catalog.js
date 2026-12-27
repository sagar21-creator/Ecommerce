import { api } from './api';

/** Every active product card, all pages. Fine for a shop with a few thousand products. */
export async function allProducts() {
  const out = [];
  for (let page = 0; page < 200; page++) {
    const r = await api(`/api/products?page=${page}`);
    if (!r) break;
    out.push(...r.items);
    if (page + 1 >= r.totalPages) break;
  }
  return out;
}
