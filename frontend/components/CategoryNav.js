/** Text menu under the header, like a department bar: collections first, then categories. */
export default function CategoryNav({ categories = [], collections = [] }) {
  if (!categories.length && !collections.length) return null;
  return (
    <nav className="catnav" aria-label="Departments">
      <a href="/#all">All</a>
      {collections.map((c) => <a key={c.handle} href={`/?collection=${c.handle}`}>{c.name}</a>)}
      {categories.map((c) => <a key={c.handle} href={`/?category=${c.handle}`}>{c.name}</a>)}
    </nav>
  );
}
