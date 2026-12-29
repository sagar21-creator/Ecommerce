import { notFound } from 'next/navigation';
import { policies } from '../../../lib/policies';
import { DELIVERY, getDelivery } from '../../../lib/site';

export function generateStaticParams() {
  return Object.keys(policies(DELIVERY)).map((slug) => ({ slug }));
}

export async function generateMetadata({ params }) {
  const pol = policies(DELIVERY)[(await params).slug];
  return pol ? { title: pol.title, alternates: { canonical: `/policies/${(await params).slug}` } } : {};
}

export default async function Policy({ params }) {
  const pol = policies(await getDelivery())[(await params).slug];
  if (!pol) notFound();
  return (
    <article className="policypage">
      <h1>{pol.title}</h1>
      {pol.body.map(([h, text]) => <section key={h}><h2>{h}</h2><p>{text}</p></section>)}
    </article>
  );
}
