const token = () => decodeURIComponent(document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1] || '');

/** Sends a change to the API with the CSRF header. */
export async function send(url, method, body, headers = {}) {
  if (!token()) await fetch('/api/auth/providers'); // any GET makes the server set the CSRF cookie
  return fetch(url, {
    method,
    headers: { 'X-XSRF-TOKEN': token(), ...(body && { 'Content-Type': 'application/json' }), ...headers },
    body: body && JSON.stringify(body),
  });
}
