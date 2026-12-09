import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router';
import { deleteProduct } from '../../api/products';
import ConfirmDialog from '../../components/ConfirmDialog';
import { Loading, Message, ProductPhoto } from '../../components/ui';
import { brandsOf, categoryColor, queryProducts, titleCase } from '../../lib/catalog';
import { finalPrice, money } from '../../lib/price';
import { useCatalog } from '../../state/catalog';

export default function Products() {
  const { status, products, categories, reload } = useCatalog();
  const [params, setParams] = useSearchParams();
  const { state } = useLocation();
  const navigate = useNavigate();
  const [pending, setPending] = useState(null);
  const [busy, setBusy] = useState(false);
  const [failure, setFailure] = useState('');
  const brands = brandsOf(products);
  // Una marca que ya no existe (se borró su último producto) no filtra: el select mostraría "Todas" con la tabla vacía.
  const brand = brands.includes(params.get('marca')) ? params.get('marca') : '';
  const { items, total, pages, page } = queryProducts(products, {
    q: params.get('q'), category: params.get('categoria'), brand, page: params.get('pagina'),
  });

  useEffect(() => { document.title = 'Productos | Administración | Bruno Negro'; }, []);

  function change(key, value) {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    if (key !== 'pagina') next.delete('pagina');
    setParams(next, { replace: true });
  }

  async function confirmDelete() {
    setBusy(true);
    setFailure('');
    try {
      await deleteProduct(pending.idProduct);
      await reload();
      setPending(null);
      // Reemplaza el aviso anterior (por ejemplo "Guardamos los cambios") por el de esta acción.
      navigate({ search: params.toString() }, { replace: true, state: { notice: 'Eliminamos el producto.' } });
    } catch (error) {
      setFailure(error.message);
    }
    setBusy(false);
  }

  if (status === 'loading' && products.length === 0) return <Loading text="Cargando los productos…" />;
  if (status === 'error') {
    return (
      <Message title="No pudimos cargar los productos" alert>
        <p>El servidor no respondió. Revisá tu conexión y probá de nuevo.</p>
        <button type="button" className="button" onClick={reload}>Reintentar</button>
      </Message>
    );
  }

  return (
    <div className="page">
      <p className="notice" role="status">{state?.notice}</p>
      <div className="chapter" style={{ '--chapter': 'var(--blue)' }}>
        <h1>Productos</h1>
        <p role="status">{total} {total === 1 ? 'producto' : 'productos'}</p>
      </div>

      <div className="admin-tools">
        <label>Buscar
          <input
            type="search" value={params.get('q') || ''} onChange={(e) => change('q', e.target.value)}
            placeholder="Nombre o código" autoComplete="off" spellCheck="false"
          />
        </label>
        <label>Categoría
          <select value={params.get('categoria') || ''} onChange={(e) => change('categoria', e.target.value)}>
            <option value="">Todas</option>
            {categories.map((c) => <option key={c.idCategory} value={c.idCategory}>{titleCase(c.name)}</option>)}
          </select>
        </label>
        <label>Marca
          <select value={brand} onChange={(e) => change('marca', e.target.value)}>
            <option value="">Todas</option>
            {brands.map((b) => <option key={b}>{b}</option>)}
          </select>
        </label>
        <Link className="button" to="/admin/productos/nuevo">Nuevo producto</Link>
      </div>

      {products.length === 0 && <p className="empty">Todavía no hay productos cargados.</p>}
      {products.length > 0 && total === 0 && (
        <div className="empty">
          <p>No encontramos productos con esa búsqueda o filtro.</p>
          <button type="button" className="button secondary" onClick={() => setParams({}, { replace: true })}>Quitar filtros</button>
        </div>
      )}

      {items.length > 0 && (
        <table className="summary admin-table">
          <thead>
            <tr>
              <th scope="col">Código</th>
              <th scope="col">Producto</th>
              <th scope="col">Categoría</th>
              <th scope="col">Precio final</th>
              <th scope="col"><span className="sr-only">Acciones</span></th>
            </tr>
          </thead>
          <tbody>
            {items.map((p) => (
              <tr key={p.idProduct}>
                <td className="code-cell">{p.code}</td>
                <td>
                  <div className="name-cell">
                    <span className="thumb"><ProductPhoto src={p.imageUrl} /></span>
                    <span>{p.productName}{p.brand && <small>{p.brand}</small>}</span>
                  </div>
                </td>
                <td>
                  <span className="swatch" style={{ background: categoryColor(p.category?.idCategory) }} />{' '}
                  {titleCase(p.category?.name)}
                </td>
                <td className="num">{money(finalPrice(p))}</td>
                <td className="row-actions">
                  <Link className="button secondary" to={`/admin/productos/${p.idProduct}`}>
                    Editar<span className="sr-only"> {p.productName}</span>
                  </Link>
                  <button type="button" className="button secondary" onClick={() => { setFailure(''); setPending(p); }}>
                    Eliminar<span className="sr-only"> {p.productName}</span>
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      {pages > 1 && (
        <nav className="pager" aria-label="Páginas">
          <button type="button" className="button secondary" disabled={page === 1} onClick={() => change('pagina', String(page - 1))}>Anterior</button>
          <span>Página {page} de {pages}</span>
          <button type="button" className="button secondary" disabled={page === pages} onClick={() => change('pagina', String(page + 1))}>Siguiente</button>
        </nav>
      )}

      {pending && (
        <ConfirmDialog
          title="¿Eliminar este producto?" confirmLabel="Eliminar producto"
          busy={busy} error={failure} onConfirm={confirmDelete} onCancel={() => setPending(null)}
        >
          <p><strong>{pending.code}</strong> · {pending.productName}</p>
          <p>Se quita del catálogo y no se puede deshacer. Los carritos que lo tengan van a fallar.</p>
        </ConfirmDialog>
      )}
    </div>
  );
}
