// The browser talks only to Next.js; these paths are passed on to Spring Boot, so cookies stay same-origin.
const API = process.env.API_URL || 'http://localhost:8080';

export default {
  async rewrites() {
    return ['/api', '/oauth2', '/login/oauth2'].map((p) => ({ source: `${p}/:path*`, destination: `${API}${p}/:path*` }));
  },
};
