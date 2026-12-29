// The browser talks only to Next.js; these paths are passed on to Spring Boot, so cookies stay same-origin.
const API = process.env.API_URL || 'http://localhost:8080';

const securityHeaders = [
  { key: 'X-Content-Type-Options', value: 'nosniff' },
  { key: 'X-Frame-Options', value: 'DENY' },
  { key: 'Referrer-Policy', value: 'strict-origin-when-cross-origin' },
  { key: 'Permissions-Policy', value: 'camera=(), microphone=(), geolocation=()' },
  { key: 'Strict-Transport-Security', value: 'max-age=31536000' }, // browsers ignore this over plain http
];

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
