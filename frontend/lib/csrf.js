const token = () => decodeURIComponent(document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1] || '');

/** Sends a change to the API with the CSRF header. */
export async function send(url, method, body, headers = {}) {
  try {
    if (!token()) await fetch('/api/auth/providers'); // any GET makes the server set the CSRF cookie
    return await fetch(url, {
      method,
      headers: { 'X-XSRF-TOKEN': token(), ...(body && { 'Content-Type': 'application/json' }), ...headers },
      body: body && JSON.stringify(body),
    });
  } catch {
    // the network failed before the server answered: say so in plain words
    throw new Error('Could not reach the shop. Check your internet connection and try again.');
  }
}
