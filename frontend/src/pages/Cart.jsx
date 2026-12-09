import { useEffect, useState } from 'react';
import { Link, Navigate, useLocation } from 'react-router';
import { useSession } from '../state/session';
import { useCart } from '../state/cart';
import { useCatalog } from '../state/catalog';
import { isByMeter } from '../lib/catalog';
import { money } from '../lib/price';
import { Loading, Message, ProductPhoto } from '../components/ui';

export default function Cart() {
  const { client } = useSession();
  const { pathname } = useLocation();
  const { cart, status, busy, reload, add, setQuantity, remove, clear } = useCart();
  const { products } = useCatalog();
  const [error, setError] = useState(null);

  useEffect(() => { document.title = 'Carrito | Bruno Negro'; }, []);

  // Todos los cambios pasan por acá: el error sobrevive aunque la línea desaparezca.
  async function run(action) {
    setError(null);
    try {
      await action();
    } catch (failure) {
      setError(failure);
    }
  }

  if (!client) return <Navigate to="/ingresar" replace state={{ from: pathname }} />;
  if (status === 'error') {
    return (
      <Message title="No pudimos cargar tu carrito" alert>
        <p>Tus productos no se perdieron. Probá de nuevo en un momento.</p>
        <button type="button" className="button" onClick={reload}>Reintentar</button>
      </Message>
    );
  }
  if (status === 'loading' && !cart) return <Loading text="Cargando tu carrito…" />;

  const alert = error && (
    <div className="warning" role="alert">
      <p>{error.message}</p>
      {error.removed && (
        <button type="button" className="button secondary" disabled={busy}
          onClick={() => run(() => add(error.removed.idProduct, error.removed.quantity))}>
          Volver a agregarlo
        </button>
      )}
    </div>
  );

  if (!cart?.productList.length) {
    return (
      <Message title="Tu carrito está vacío">
        {alert}
        <Link className="button" to="/">Ver el catálogo</Link>
      </Message>
    );
  }

  // Si un producto dejó de existir, su línea sigue acá hasta que el cliente la quite y no se puede comprar.
  const hasUnavailable = cart.productList.some((line) => !line.available);

  return (
    <div className="page">
      <h1>Tu carrito</h1>
      {alert}
      <ul className="lines">
        {cart.productList.map((line) => {
          const product = products.find((p) => p.idProduct === line.idProduct);
          if (!line.available) {
            return (
              <li key={line.idProduct} className="line unavailable">
                <ProductPhoto src={product?.imageUrl} />
                <p>Ya no está disponible</p>
                <button type="button" className="link" disabled={busy} aria-label={`Quitar el producto ${line.idProduct}, que ya no está disponible`}
                  onClick={() => run(() => remove(line.idProduct))}>
                  Quitar
                </button>
              </li>
            );
          }
          return (
            <li key={line.idProduct} className="line">
              <ProductPhoto src={product?.imageUrl} />
              <div>
                <Link to={`/producto/${line.idProduct}`}>{line.productName}</Link>
                <p>{money(line.unitPrice)}{isByMeter(line.productName) ? ' por metro' : ' cada uno'}</p>
              </div>
              <Quantity
                key={line.productQuantity} line={line} busy={busy}
                onSave={(quantity) => run(() => setQuantity(line, quantity))}
              />
              <p className="subtotal">{money(line.subtotal)}</p>
              <button type="button" className="link" disabled={busy} aria-label={`Quitar ${line.productName}`}
                onClick={() => run(() => remove(line.idProduct))}>
                Quitar
              </button>
            </li>
          );
        })}
      </ul>
      <div className="totals">
        <button type="button" className="link" disabled={busy}
          onClick={() => window.confirm('¿Vaciar todo el carrito?') && run(clear)}>
          Vaciar carrito
        </button>
        <p className="total" role="status">Total <strong>{money(cart.total)}</strong></p>
        {hasUnavailable ? (
          <>
            <p className="hint" id="unavailable-note">Quitá los productos que ya no están disponibles para continuar.</p>
            <button type="button" className="button" disabled aria-describedby="unavailable-note">Continuar</button>
          </>
        ) : (
          <Link className="button" to="/confirmar">Continuar</Link>
        )}
      </div>
    </div>
  );
}

function Quantity({ line, busy, onSave }) {
  const [value, setValue] = useState(String(line.productQuantity));
  const number = Number(value);
  const changed = Number.isInteger(number) && number > 0 && number !== line.productQuantity;
  const label = isByMeter(line.productName) ? 'Metros' : 'Cantidad';

  return (
    <form className="quantity" onSubmit={(e) => { e.preventDefault(); if (changed && !busy) onSave(number); }}>
      <label>{label}
        <input type="number" min="1" step="1" inputMode="numeric" value={value} onChange={(e) => setValue(e.target.value)} />
      </label>
      <button type="submit" className="button secondary" disabled={busy || !changed}
        aria-label={`Actualizar ${label.toLowerCase()} de ${line.productName}`}>
        Actualizar
      </button>
    </form>
  );
}
