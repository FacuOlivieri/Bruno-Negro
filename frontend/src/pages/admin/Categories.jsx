import { useEffect, useState } from 'react';
import { createCategory, deleteCategory, updateCategory } from '../../api/products';
import ConfirmDialog from '../../components/ConfirmDialog';
import { Loading, Message } from '../../components/ui';
import { categoryColor, titleCase } from '../../lib/catalog';
import { validateCategory } from '../../lib/validate';
import { useCatalog } from '../../state/catalog';

export default function Categories() {
  const { status, products, categories, reload } = useCatalog();
  const [name, setName] = useState('');
  const [editing, setEditing] = useState(null); // { id, name }
  const [error, setError] = useState('');
  const [pending, setPending] = useState(null);
  const [busy, setBusy] = useState(false);
  const [failure, setFailure] = useState('');

  useEffect(() => { document.title = 'Categorías | Administración | Bruno Negro'; }, []);

  const count = (id) => products.filter((p) => p.category?.idCategory === id).length;
  const taken = (except) => categories.filter((c) => c.idCategory !== except).map((c) => c.name.trim().toLowerCase());

  // Una sola acción a la vez: guardar es crear, renombrar o eliminar, y todas terminan recargando el catálogo.
  async function run(action) {
    setBusy(true);
    try {
      await action();
      await reload();
      return true;
    } catch (e) {
      setError(e.message);
      setFailure(e.message);
      return false;
    } finally {
      setBusy(false);
    }
  }

  async function add(event) {
    event.preventDefault();
    const problem = validateCategory(name, taken());
    setError(problem);
    if (problem) return;
    if (await run(() => createCategory(name.trim()))) setName('');
  }

  async function rename(event) {
    event.preventDefault();
    const problem = validateCategory(editing.name, taken(editing.id));
    setError(problem);
    if (problem) return;
    if (await run(() => updateCategory(editing.id, editing.name.trim()))) setEditing(null);
  }

  async function confirmDelete() {
    setFailure('');
    if (await run(() => deleteCategory(pending.idCategory))) setPending(null);
  }

  if (status === 'loading' && categories.length === 0) return <Loading text="Cargando las categorías…" />;
  if (status === 'error') {
    return (
      <Message title="No pudimos cargar las categorías" alert>
        <button type="button" className="button" onClick={reload}>Reintentar</button>
      </Message>
    );
  }

  return (
    <div className="page narrow">
      <div className="chapter" style={{ '--chapter': 'var(--blue)' }}>
        <h1>Categorías</h1>
        <p role="status">{categories.length} {categories.length === 1 ? 'categoría' : 'categorías'}</p>
      </div>

      <form className="category-add" onSubmit={add} noValidate>
        <div className="field">
          <label htmlFor="new-category">Nueva categoría</label>
          <input
            id="new-category" value={name} autoComplete="off"
            aria-invalid={error && !editing ? 'true' : undefined} aria-describedby={error && !editing ? 'category-error' : undefined}
            onChange={(e) => { setName(e.target.value); setError(''); }}
          />
        </div>
        <button type="submit" className="button" disabled={busy}>Agregar</button>
      </form>
      {error && !editing && <p className="error" id="category-error" role="alert">{error}</p>}

      {categories.length === 0 && <p className="empty">Todavía no hay categorías.</p>}
      <ul className="category-list">
        {categories.map((c) => {
          const n = count(c.idCategory);
          const isEditing = editing?.id === c.idCategory;
          return (
            <li key={c.idCategory}>
              <span className="swatch" style={{ background: categoryColor(c.idCategory) }} />
              {isEditing ? (
                <form className="category-edit" onSubmit={rename} noValidate>
                  <label className="sr-only" htmlFor={`rename-${c.idCategory}`}>Nombre de la categoría</label>
                  <input
                    id={`rename-${c.idCategory}`} value={editing.name} autoComplete="off" autoFocus
                    aria-invalid={error ? 'true' : undefined} aria-describedby={error ? 'rename-error' : undefined}
                    onChange={(e) => { setEditing({ ...editing, name: e.target.value }); setError(''); }}
                  />
                  <button type="submit" className="button" disabled={busy}>Guardar</button>
                  <button type="button" className="button secondary" onClick={() => { setEditing(null); setError(''); }}>Cancelar</button>
                  {error && <p className="error" id="rename-error" role="alert">{error}</p>}
                </form>
              ) : (
                <>
                  <span className="category-name">{titleCase(c.name)}</span>
                  <span className="category-count">{n} {n === 1 ? 'producto' : 'productos'}</span>
                  <span className="row-actions">
                    <button type="button" className="button secondary" onClick={() => { setError(''); setEditing({ id: c.idCategory, name: titleCase(c.name) }); }}>
                      Renombrar<span className="sr-only"> {titleCase(c.name)}</span>
                    </button>
                    {n === 0
                      ? (
                        <button type="button" className="button secondary" onClick={() => { setFailure(''); setPending(c); }}>
                          Eliminar<span className="sr-only"> {titleCase(c.name)}</span>
                        </button>
                      )
                      : <span className="category-locked">Tiene productos</span>}
                  </span>
                </>
              )}
            </li>
          );
        })}
      </ul>

      {pending && (
        <ConfirmDialog
          title="¿Eliminar esta categoría?" confirmLabel="Eliminar categoría"
          busy={busy} error={failure} onConfirm={confirmDelete} onCancel={() => setPending(null)}
        >
          <p><strong>{titleCase(pending.name)}</strong> no tiene productos. No se puede deshacer.</p>
        </ConfirmDialog>
      )}
    </div>
  );
}
