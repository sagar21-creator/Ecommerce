'use client';
import { useState } from 'react';

export default function Gallery({ images, title }) {
  const [i, setI] = useState(0);
  const [zoom, setZoom] = useState(false);
  const [pos, setPos] = useState('50% 50%');
  return (
    <div className="gallery">
      <div className="pic zoomable" onMouseMove={(e) => { const r = e.currentTarget.getBoundingClientRect(); setPos(`${((e.clientX - r.left) / r.width) * 100}% ${((e.clientY - r.top) / r.height) * 100}%`); }}
        onClick={() => images[i] && setZoom(true)}>
        {images[i] ? <img src={images[i]} alt={title} style={{ transformOrigin: pos }} /> : <b>{title[0]}</b>}
      </div>
      {zoom && (
        <div className="lightbox" role="dialog" aria-label="Photo" onClick={() => setZoom(false)}>
          <img src={images[i]} alt={title} />
          <button aria-label="Close photo" onClick={() => setZoom(false)}>×</button>
        </div>
      )}
      {images.length > 1 && (
        <div className="thumbs">
          {images.map((src, k) => <button key={src} className={k === i ? 'on' : ''} aria-label={`Photo ${k + 1}`} onClick={() => setI(k)}><img src={src} alt="" /></button>)}
        </div>
      )}
    </div>
  );
}
