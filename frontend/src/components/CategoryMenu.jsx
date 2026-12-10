import { useRef } from 'react';
import { Link, useLocation, useSearchParams } from 'react-router';
import { useCatalog } from '../state/catalog';
import { categoryColor, titleCase } from '../lib/catalog';
import { Icon } from './ui';

// <dialog> modal: Escape, foco atrapado y regreso del foco al botón vienen del navegador.
export default function CategoryMenu() {
  const dialog = useRef(null);
  const { categories, status, reload } = useCatalog();
  const [params] = useSearchParams();
  const { pathname } = useLocation();
  const selected = pathname === '/productos' ? params.get('categoria') : null;
  const close = () => dialog.current.close();

  // Respaldo para navegadores sin closedby="any": un clic fuera del panel cae sobre el propio dialog.
  const outsideClick = (event) => {
    if (event.target === dialog.current && !('closedBy' in HTMLDialogElement.prototype)) close();
  };

  const item = (to, name, color, active) => (
    <li key={to}>
      <Link to={to} onClick={close} aria-current={active ? 'true' : undefined}>
        <span className="swatch" style={{ background: color }} />
        {name}
      </Link>
    </li>
  );

  return (
    <>
      <button type="button" className="menu-button" aria-haspopup="dialog" onClick={() => dialog.current.showModal()}>
        <Icon name="menu" /> <span>Categorías</span>
      </button>
      <dialog ref={dialog} className="drawer" closedby="any" aria-labelledby="menu-title" onClick={outsideClick}>
        <div className="drawer-panel">
          <div className="drawer-head">
            <h2 id="menu-title">Categorías</h2>
            <button type="button" className="icon-button" onClick={close} aria-label="Cerrar categorías">
              <Icon name="close" />
            </button>
          </div>
          {status === 'loading' && <p role="status">Cargando…</p>}
          {status === 'error' && (
            <p>No pudimos cargar las categorías. <button type="button" className="link" onClick={reload}>Reintentar</button></p>
          )}
          <ul>
            {item('/productos', 'Todos los productos', '#14212b', pathname === '/productos' && !selected)}
            {categories.map((c) => item(
              `/productos?categoria=${c.idCategory}`, titleCase(c.name), categoryColor(c.idCategory),
              selected === String(c.idCategory),
            ))}
          </ul>
        </div>
      </dialog>
    </>
  );
}
