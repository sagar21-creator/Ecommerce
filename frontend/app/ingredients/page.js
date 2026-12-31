import { INGREDIENTS } from '../../lib/ingredients';

export const metadata = { title: 'Ingredient guide', description: 'Plain explanations of common skin care and health ingredients, with the products we sell that contain them.', alternates: { canonical: '/ingredients' } };

export default function Index() {
  return (
    <article className="policypage guide">
      <h1>Ingredient guide</h1>
      <p className="muted">What common ingredients are and how people use them. General information, not medical advice.</p>
      <ul className="guidelist">{INGREDIENTS.map((g) => <li key={g.slug}><a href={`/ingredients/${g.slug}`}>{g.name}<span>{g.kind}</span></a></li>)}</ul>
    </article>
  );
}
