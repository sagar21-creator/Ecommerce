export default function Loading() {
  return (
    <div aria-busy="true" aria-label="Loading">
      <div className="skel" style={{ height: 128, borderRadius: 18 }} />
      <div className="grid" style={{ marginTop: 22 }}>
        {Array.from({ length: 6 }, (_, i) => <div key={i} className="skel" style={{ height: 210, borderRadius: 14 }} />)}
      </div>
    </div>
  );
}
