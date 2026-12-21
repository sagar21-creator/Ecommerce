'use client';

export default function Error({ reset }) {
  return (
    <div>
      <h1>We couldn't load this page</h1>
      <p>Check that the backend is running, then try again.</p>
      <button onClick={reset}>Try again</button>
    </div>
  );
}
