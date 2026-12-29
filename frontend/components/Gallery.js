'use client';
import { useState } from 'react';

export default function Gallery({ images, title }) {
  const [i, setI] = useState(0);
  return (
    <div className="gallery">
      <div className="pic">{images[i] ? <img src={images[i]} alt={title} /> : <b>{title[0]}</b>}</div>
      {images.length > 1 && (
        <div className="thumbs">
          {images.map((src, k) => <button key={src} className={k === i ? 'on' : ''} aria-label={`Photo ${k + 1}`} onClick={() => setI(k)}><img src={src} alt="" /></button>)}
        </div>
      )}
    </div>
  );
}
