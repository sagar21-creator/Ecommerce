// The browser talks only to Next.js; these paths are passed on to Spring Boot, so cookies stay same-origin.
const API = process.env.API_URL || 'http://localhost:8080';

const securityHeaders = [
  { key: 'X-Content-Type-Options', value: 'nosniff' },
  { key: 'X-Frame-Options', value: 'DENY' },
  { key: 'Referrer-Policy', value: 'strict-origin-when-cross-origin' },
  { key: 'Permissions-Policy', value: 'camera=(), microphone=(), geolocation=()' },
  { key: 'Strict-Transport-Security', value: 'max-age=31536000' }, // browsers ignore this over plain http
];

// Only this site's own code may run, and pages cannot be framed. Inline scripts stay allowed because Next.js and the
// structured data on product pages need them; everything loaded from another site (scripts, forms, frames) is blocked.
const csp = [
  "default-src 'self'",
  "script-src 'self' 'unsafe-inline'",
  "style-src 'self' 'unsafe-inline'",
  "img-src 'self' data: blob: https://images.unsplash.com",
  "font-src 'self' data:",
  "connect-src 'self'",
  "frame-src 'none'",
  "object-src 'none'",
  "base-uri 'self'",
  "form-action 'self'",
  "frame-ancestors 'none'",
].join('; ');
if (process.env.NODE_ENV === 'production') securityHeaders.push({ key: 'Content-Security-Policy', value: csp });

export default {
  output: 'standalone',
  poweredByHeader: false,
  async rewrites() {
    return ['/api', '/oauth2', '/login/oauth2', '/uploads'].map((p) => ({ source: `${p}/:path*`, destination: `${API}${p}/:path*` }));
  },
  async headers() {
    return [{ source: '/:path*', headers: securityHeaders }];
  },
};
