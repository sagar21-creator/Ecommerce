'use client';
import { useState } from 'react';

export default function Gallery({ images, title }) {
  const [i, setI] = useState(0);
  const [zoom, setZoom] = useState(false);
  return (
    <div className="gallery">
      <div className="pic zoomable" onClick={() => images[i] && setZoom(true)}>
        {images[i] ? <img src={images[i]} alt={title} /> : <b>{title[0]}</b>}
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
