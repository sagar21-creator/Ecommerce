import { SITE_URL } from '../lib/site';
import { isLive } from '../lib/launch';

export const dynamic = 'force-dynamic'; // read the real address when the server runs, not when it was built

export default function robots() {
  // A test or unfinished site asks search engines to stay away entirely
  if (!isLive()) return { rules: [{ userAgent: '*', disallow: '/' }] };
  return {
    rules: [{ userAgent: '*', allow: '/', disallow: ['/admin', '/api/', '/cart', '/checkout', '/account', '/orders/'] }],
    sitemap: `${SITE_URL}/sitemap.xml`,
  };
}
