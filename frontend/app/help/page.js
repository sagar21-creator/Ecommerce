import HelpSearch from '../../components/HelpSearch';
import { helpTopics } from '../../lib/help';
import { getDelivery } from '../../lib/site';

export const metadata = { title: 'Help centre', alternates: { canonical: '/help' } };

export default async function Help() {
  const topics = helpTopics(await getDelivery());
  const ld = {
    '@context': 'https://schema.org', '@type': 'FAQPage',
    mainEntity: topics.flatMap(([, items]) => items).map(([q, a]) => ({ '@type': 'Question', name: q, acceptedAnswer: { '@type': 'Answer', text: a } })),
  };
  return (
    <article className="policypage helppage">
      <h1>Help centre</h1>
      <p className="muted">Quick answers about orders, delivery, payment and returns.</p>
      <HelpSearch topics={topics} />
      <script type="application/ld+json" dangerouslySetInnerHTML={{ __html: JSON.stringify(ld).replace(/</g, '\\u003c') }} />
    </article>
  );
}
