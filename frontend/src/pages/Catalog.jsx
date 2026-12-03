import { useEffect } from 'react';
import { Link, useSearchParams } from 'react-router';
import { useCatalog } from '../state/catalog';
import { categoryColor, isByMeter, queryProducts, titleCase } from '../lib/catalog';
import { finalPrice, money } from '../lib/price';
import AddButton from '../components/AddButton';
import { Loading, Message, ProductPhoto } from '../components/ui';

export default function Catalog() {
  const { status, products, categories, reload } = useCatalog();
  const [params, setParams] = useSearchParams();
  const category = categories.find((c) => String(c.idCategory) === params.get('categoria'));
  const title = category ? titleCase(category.name) : 'Todos los productos';
  const brands = [...new Set(products.map((p) => p.brand).filter(Boolean))].sort();
  const { items, total, pages, page } = queryProducts(products, {
    q: params.get('q'), category: params.get('categoria'), brand: params.get('marca'),
    sort: params.get('orden'), page: params.get('pagina'),
  });

  useEffect(() => { document.title = `${title} | Bruno Negro`; }, [title]);

  function change(key, value) {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    if (key !== 'pagina') next.delete('pagina');
    setParams(next);
  }

  if (status === 'loading') return <Loading text="Cargando el catálogo…" />;
  if (status === 'error') {
    return (
      <Message title="No pudimos cargar el catálogo" alert>
        <p>El servidor no respondió. Revisá tu conexión y probá de nuevo.</p>
        <button type="button" className="button" onClick={reload}>Reintentar</button>
      </Message>
    );
  }

  return (
    <div className="page">
      <div className="chapter" style={{ '--chapter': category ? categoryColor(category.idCategory) : 'var(--blue)' }}>
        <h1>{title}</h1>
        <p role="status">{total} {total === 1 ? 'producto' : 'productos'}</p>
      </div>

      <div className="filters">
        <label>Marca
          <select name="marca" value={params.get('marca') || ''} onChange={(e) => change('marca', e.target.value)}>
            <option value="">Todas</option>
            {brands.map((b) => <option key={b}>{b}</option>)}
          </select>
        </label>
        <label>Ordenar por
          <select name="orden" value={params.get('orden') || 'nombre'} onChange={(e) => change('orden', e.target.value)}>
            <option value="nombre">Nombre</option>
            <option value="precio-asc">Menor precio</option>
            <option value="precio-desc">Mayor precio</option>
          </select>
        </label>
      </div>

      {products.length === 0 && <p className="empty">Todavía no hay productos cargados.</p>}
      {products.length > 0 && total === 0 && (
        <div className="empty">
          <p>No encontramos productos con esa búsqueda o filtro.</p>
          <button type="button" className="button secondary" onClick={() => setParams({})}>Quitar filtros</button>
        </div>
      )}

      <ul className="plates">
        {items.map((p) => (
          <li key={p.idProduct} className="plate">
            <p className="code">{p.code}</p>
            <Link to={`/producto/${p.idProduct}`} className="plate-link">
              <ProductPhoto src={p.imageUrl} />
              <h2>{p.productName}</h2>
            </Link>
            <p className="brand">{p.brand}</p>
            <div className="plate-foot">
              <p className="price">{money(finalPrice(p))}{isByMeter(p.productName) && <span> por metro</span>}</p>
              {isByMeter(p.productName)
                ? <Link className="button secondary" to={`/producto/${p.idProduct}`}>Elegir metros</Link>
                : <AddButton idProduct={p.idProduct} name={p.productName} />}
            </div>
          </li>
        ))}
      </ul>

      {pages > 1 && (
        <nav className="pager" aria-label="Páginas">
          <button type="button" className="button secondary" disabled={page === 1} onClick={() => change('pagina', String(page - 1))}>Anterior</button>
          <span>Página {page} de {pages}</span>
          <button type="button" className="button secondary" disabled={page === pages} onClick={() => change('pagina', String(page + 1))}>Siguiente</button>
        </nav>
      )}
    </div>
  );
}
