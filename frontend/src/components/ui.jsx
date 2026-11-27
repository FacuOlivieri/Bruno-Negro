import { useState } from 'react';
import { Link, useLocation } from 'react-router';

// Estado de pantalla completa: vacío, error o resultado.
export function Message({ title, children, alert }) {
  return (
    <section className="message" role={alert ? 'alert' : undefined}>
      <h1>{title}</h1>
      {children}
    </section>
  );
}

export const Loading = ({ text = 'Cargando…' }) => <p className="loading" role="status">{text}</p>;

export function ProductPhoto({ src, alt = '' }) {
  const [failed, setFailed] = useState(null);
  if (!src || failed === src) return <span className="photo photo-missing">Sin foto</span>;
  return <img className="photo" src={src} alt={alt} width="600" height="450" loading="lazy" onError={() => setFailed(src)} />;
}

export function NeedsLogin({ title }) {
  const { pathname } = useLocation();
  return (
    <Message title={title}>
      <p>Ingresá a tu cuenta para continuar.</p>
      <Link className="button" to="/ingresar" state={{ from: pathname }}>Ingresar</Link>
    </Message>
  );
}

const PATHS = {
  menu: 'M3 6h18M3 12h18M3 18h18',
  close: 'M5 5l14 14M19 5L5 19',
  cart: 'M3 4h2l2.4 11h10.2L20 7H6.2M9.5 20h.01M16.5 20h.01',
  search: 'M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM20 20l-4-4',
};

export const Icon = ({ name }) => (
  <svg className="icon" viewBox="0 0 24 24" aria-hidden="true">
    <path d={PATHS[name]} />
  </svg>
);
