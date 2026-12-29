/** A slow, endless ticker of plain shop promises. Pure CSS, so it costs no JavaScript. */
export default function Marquee({ words }) {
  const row = (hidden) => (
    <div className="mq-row" aria-hidden={hidden || undefined}>
      {words.map((w) => <span key={w}>{w}<i>✦</i></span>)}
    </div>
  );
  return (
    <div className="marquee" role="presentation">
      <div className="mq-track">{row(false)}{row(true)}{row(true)}</div>
    </div>
  );
}
