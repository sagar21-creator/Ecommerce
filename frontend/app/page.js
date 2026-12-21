export const dynamic = 'force-dynamic';

async function apiStatus() {
  const base = process.env.API_URL || 'http://localhost:8080';
  try {
    const res = await fetch(`${base}/actuator/health`, { cache: 'no-store', signal: AbortSignal.timeout(3000) });
    return (await res.json()).status === 'UP';
  } catch {
    return false;
  }
}

export default async function Home() {
  const up = await apiStatus();
  return (
    <>
      <h1>Store setup</h1>
      <p className="card">Backend, database and Redis: <strong>{up ? 'connected' : 'not connected'}</strong></p>
    </>
  );
}
