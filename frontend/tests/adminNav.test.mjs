import test from 'node:test';
import assert from 'node:assert/strict';
import { readdirSync, existsSync } from 'node:fs';
import { GROUPS } from '../lib/adminNav.mjs';

const links = GROUPS.flatMap(([, l]) => l.map(([href]) => href));

test('every admin page with a screen is in the menu', () => {
  const dirs = readdirSync(new URL('../app/admin', import.meta.url), { withFileTypes: true })
    .filter((d) => d.isDirectory() && d.name !== 'login' && existsSync(new URL(`../app/admin/${d.name}/page.js`, import.meta.url)))
    .map((d) => `/admin/${d.name}`);
  for (const d of dirs) assert.ok(links.includes(d), `${d} is missing from the admin menu`);
});

test('every menu link has a page, and none is listed twice', () => {
  for (const h of links) {
    const page = h === '/admin' ? 'page.js' : `${h.replace('/admin/', '')}/page.js`;
    assert.ok(existsSync(new URL(`../app/admin/${page}`, import.meta.url)), `${h} has no page`);
  }
  assert.equal(new Set(links).size, links.length);
});

test('staff see only orders and returns', () => {
  const staff = GROUPS.flatMap(([, l]) => l).filter(([, , ownerOnly]) => !ownerOnly).map(([h]) => h);
  assert.deepEqual(staff.sort(), ['/admin/orders', '/admin/returns']);
});
