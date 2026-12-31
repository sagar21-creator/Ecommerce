// Runs once when the server starts. Tells the owner what is still missing before the shop can be found on Google.
export async function register() {
  if (process.env.NEXT_RUNTIME !== 'nodejs') return;
  const { missingDetails, isLive } = await import('./lib/launch');
  const missing = missingDetails();
  if (missing.length) console.warn(`[shop] Not ready for the public. Set: ${missing.join(', ')}. The site is hidden from search engines until these are filled in.`);
  else if (!isLive()) console.warn('[shop] SITE_URL points at a local address. The site is hidden from search engines.');
}
