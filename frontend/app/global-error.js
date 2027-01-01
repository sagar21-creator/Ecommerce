'use client';

// Shown only if the whole page frame fails, so it brings its own tags and minimal styling.
export default function GlobalError({ reset }) {
  return (
    <html lang="en">
      <body style={{ fontFamily: 'system-ui, sans-serif', textAlign: 'center', padding: '64px 16px' }}>
        <h1>Something went wrong</h1>
        <p>Please try again. Your cart and orders are safe.</p>
        <button onClick={reset}>Try again</button>
      </body>
    </html>
  );
}
