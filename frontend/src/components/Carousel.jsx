import { useEffect, useRef, useState } from 'react';
import { Icon } from './ui';

// Sin librerías: el scroll-snap nativo da el deslizamiento táctil y las flechas del teclado.
// Los hijos son los <li>. No avanza solo.
export default function Carousel({ label, className, heading, counter, children }) {
  const track = useRef(null);
  const [at, setAt] = useState(0);
  const [atStart, setAtStart] = useState(true);
  const [atEnd, setAtEnd] = useState(true);

  function measure() {
    const el = track.current;
    setAt(Math.round(el.scrollLeft / el.clientWidth));
    setAtStart(el.scrollLeft <= 1);
    setAtEnd(el.scrollLeft + el.clientWidth >= el.scrollWidth - 1);
  }

  // observe() ya llama una vez; se repite si cambian los elementos o el ancho.
  useEffect(() => {
    const observer = new ResizeObserver(measure);
    observer.observe(track.current);
    return () => observer.disconnect();
  }, [children]);

  // aria-disabled y no disabled: en los extremos el botón conserva el foco del teclado.
  const arrow = (direction, text, off) => (
    <button
      type="button" className="arrow" aria-label={`${text}: ${label}`} aria-disabled={off}
      onClick={() => off || track.current.scrollBy({ left: direction * track.current.clientWidth })}
    >
      <Icon name={direction < 0 ? 'left' : 'right'} />
    </button>
  );

  return (
    <div className={`carousel ${className}`}>
      <div className="carousel-head">
        {heading}
        {!(atStart && atEnd) && (
          <div className="carousel-nav">
            {arrow(-1, 'Anterior', atStart)}
            {counter && <span aria-live="polite">{at + 1} de {track.current.children.length}</span>}
            {arrow(1, 'Siguiente', atEnd)}
          </div>
        )}
      </div>
      <ul ref={track} className="carousel-track" tabIndex={0} aria-label={label} onScroll={measure}>
        {children}
      </ul>
    </div>
  );
}
