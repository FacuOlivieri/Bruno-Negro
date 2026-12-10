import { Link, useLocation } from 'react-router';
import { useCatalog } from '../state/catalog';
import { useSession } from '../state/session';
import { titleCase } from '../lib/catalog';
import { SLIDES } from '../lib/home';

export default function Footer() {
  const { categories } = useCatalog();
  const { client } = useSession();
  const { pathname } = useLocation();

  return (
    <footer className="footer">
      {/* Un enlace a la página actual no cambia la ruta: sin esto el visitante se queda abajo. */}
      <div className="footer-columns" onClick={(e) => e.target.closest('a') && window.scrollTo(0, 0)}>
        <div>
          <p className="logo">Bruno Negro</p>
          <p>Artículos de electricidad. Tienda de demostración: no se toman pedidos ni pagos reales y los precios son de ejemplo.</p>
        </div>
        <nav aria-labelledby="footer-store">
          <h2 id="footer-store">Tienda</h2>
          <ul>
            <li><Link to="/">Inicio</Link></li>
            <li><Link to="/productos">Productos</Link></li>
            <li><Link to="/carrito">Carrito</Link></li>
            <li><Link to={client ? '/mi-cuenta' : '/ingresar'} state={{ from: pathname }}>{client ? 'Mi cuenta' : 'Ingresar'}</Link></li>
          </ul>
        </nav>
        {categories.length > 0 && (
          <nav aria-labelledby="footer-categories">
            <h2 id="footer-categories">Categorías</h2>
            <ul>
              {categories.map((c) => (
                <li key={c.idCategory}><Link to={`/productos?categoria=${c.idCategory}`}>{titleCase(c.name)}</Link></li>
              ))}
            </ul>
          </nav>
        )}
      </div>
      <p className="credits">
        Fotos de portada, de <a href="https://www.pexels.com/license/">Pexels</a>:{' '}
        {SLIDES.map(({ credit }, i) => (
          <span key={credit.url}>{i > 0 && ', '}<a href={credit.url}>{credit.author}</a></span>
        ))}.
      </p>
    </footer>
  );
}
