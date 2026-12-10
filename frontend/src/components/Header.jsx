import { Link, useLocation, useNavigate, useSearchParams } from 'react-router';
import { expireClientCookie } from '../api/http';
import { useAdmin } from '../state/admin';
import { useSession } from '../state/session';
import { useCart } from '../state/cart';
import CategoryMenu from './CategoryMenu';
import { Icon } from './ui';

export default function Header() {
  const { client, signOut } = useSession();
  const { signedIn: isAdmin } = useAdmin();
  const { lines } = useCart();
  const { pathname } = useLocation();
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const inCatalog = pathname === '/productos';
  const q = inCatalog ? params.get('q') || '' : '';

  // Escribir en el buscador lleva al catálogo; los filtros viven en la URL.
  function search(value) {
    const next = new URLSearchParams(inCatalog ? params : undefined);
    if (value) next.set('q', value);
    else next.delete('q');
    next.delete('pagina');
    navigate(`/productos?${next}`, { replace: inCatalog });
  }

  return (
    <header className="header">
      <CategoryMenu />
      <Link className="logo" to="/">Bruno Negro</Link>
      <search className="search">
        <form onSubmit={(e) => { e.preventDefault(); search(q); }}>
          <Icon name="search" />
          <input
            type="search" name="q" value={q} onChange={(e) => search(e.target.value)}
            aria-label="Buscar por nombre, marca o código" placeholder="Buscar por nombre, marca o código"
            autoComplete="off" spellCheck="false"
          />
        </form>
      </search>
      <nav className="account" aria-label="Tu cuenta">
        {/* El panel no tenía enlace desde la tienda: se ve solo con sesión de administrador */}
        {isAdmin && <Link to="/admin">Administración</Link>}
        {client ? (
          <>
            <Link className="who" to="/mi-cuenta">Hola, {client.firstName}</Link>
            <button type="button" className="link" onClick={() => { signOut(); expireClientCookie(); }}>Salir</button>
          </>
        ) : (
          <Link to="/ingresar" state={{ from: pathname }}>Ingresar</Link>
        )}
        <Link className="cart-link" to="/carrito">
          <Icon name="cart" /> Carrito
          {lines > 0 && <span className="count">{lines}<span className="sr-only">{lines === 1 ? ' producto' : ' productos'}</span></span>}
        </Link>
      </nav>
    </header>
  );
}
