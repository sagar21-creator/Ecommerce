// Turns what the server sends for a product into what the edit form holds, and back into text helpers.
// Each variant remembers the stock it was loaded with (stockBefore); the server applies only the change from it.
export const optionsToText = (o) => Object.entries(o || {}).map(([k, v]) => `${k}: ${v}`).join(', ');
export const textToOptions = (t) => Object.fromEntries(t.split(',').map((p) => p.split(':').map((x) => x.trim())).filter(([k, v]) => k && v));
export const specsToText = (o) => Object.entries(o || {}).map(([k, v]) => `${k}: ${v}`).join('\n');
export const textToSpecs = (t) => Object.fromEntries(t.split('\n').map((l) => { const i = l.indexOf(':'); return i > 0 ? [l.slice(0, i).trim(), l.slice(i + 1).trim()] : null; }).filter(Boolean));

export function toForm(p) {
  return {
    ...p, brand: p.brand || '', metaTitle: p.metaTitle || '', metaDescription: p.metaDescription || '',
    features: (p.features || []).join('\n'), specifications: specsToText(p.specifications),
    images: p.images,
    variants: p.variants.map((v) => ({ ...v, stockBefore: v.stock, gtin: v.gtin || '', options: optionsToText(v.options), costPrice: v.costPrice ?? '', hsnCode: v.hsnCode || '' })),
  };
}
