import { useEffect, useRef, useState } from 'react';
import { Link, Navigate, useLocation } from 'react-router';
import { createSale } from '../api/carts';
import { useSession } from '../state/session';
import { useCart } from '../state/cart';
import { money } from '../lib/price';
import { Loading, Message } from '../components/ui';

export default function Checkout() {
  const { client } = useSession();
  const { pathname } = useLocation();
  const { cart, status, busy, reload } = useCart();
  const [sale, setSale] = useState(null);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState('');
  const inFlight = useRef(false);

  useEffect(() => { document.title = 'Confirmar pedido | Bruno Negro'; }, []);

  async function confirm() {
    if (inFlight.current) return;
    inFlight.current = true;
    setSending(true);
    setError('');
    try {
      setSale(await createSale(cart.idCart));
      window.scrollTo(0, 0);
    } catch (failure) {
      // 409: el backend explica el motivo (hay productos que ya no están disponibles).
      setError(failure.status === 409 ? failure.message : 'No pudimos confirmar el pedido. Revisá tu carrito antes de volver a intentar.');
    } finally {
      // El backend vacía el carrito al registrar la venta.
      await reload();
      inFlight.current = false;
      setSending(false);
    }
  }

  if (!client) return <Navigate to="/ingresar" replace state={{ from: pathname }} />;

  if (sale) {
    return (
      <div className="page narrow">
        <h1>Pedido de demostración registrado</h1>
        <p role="status">Venta número <strong>{sale.idSale}</strong>. No se cobra ni se entrega nada.</p>
        <Summary lines={sale.details} total={sale.totalPrice} />
        <Link className="button" to="/">Volver al catálogo</Link>
      </div>
    );
  }

  if (status === 'error') {
    return (
      <Message title="No pudimos cargar tu carrito" alert>
        {error && <p>{error}</p>}
        <button type="button" className="button" onClick={reload}>Reintentar</button>
      </Message>
    );
  }
  if (status === 'loading' && !cart) return <Loading />;
  if (!cart?.productList.length) {
    return (
      <Message title="No hay nada para confirmar">
        {error && <p className="error" role="alert">{error}</p>}
        <Link className="button" to="/">Ver el catálogo</Link>
      </Message>
    );
  }

  const hasUnavailable = cart.productList.some((line) => !line.available);

  return (
    <div className="page narrow">
      <h1>Confirmar pedido</h1>
      <h2>Tus datos</h2>
      <dl className="facts">
        <dt>Nombre</dt><dd>{client.firstName} {client.surname}</dd>
        <dt>Teléfono</dt><dd>{client.cellPhone}</dd>
        <dt>Dirección</dt><dd>{client.address}</dd>
      </dl>
      <h2>Resumen</h2>
      <Summary lines={cart.productList} total={cart.total} />
      {hasUnavailable && (
        <p className="warning" role="alert">
          Hay productos que ya no están disponibles. <Link to="/carrito">Volvé al carrito</Link> para quitarlos.
        </p>
      )}
      <p className="error" role="alert">{error}</p>
      <div className="totals">
        <Link to="/carrito">Volver al carrito</Link>
        <button type="button" className="button" disabled={sending || busy || hasUnavailable} onClick={confirm}>
          {sending ? 'Confirmando…' : 'Confirmar pedido de demostración'}
        </button>
      </div>
    </div>
  );
}

function Summary({ lines, total }) {
  return (
    <table className="summary">
      <thead><tr><th scope="col">Producto</th><th scope="col">Cantidad</th><th scope="col">Subtotal</th></tr></thead>
      <tbody>
        {lines.map((line) => (
          <tr key={line.idProduct}>
            <td>{line.productName}</td><td>{line.productQuantity}</td><td>{money(line.subtotal)}</td>
          </tr>
        ))}
      </tbody>
      <tfoot><tr><th scope="row" colSpan="2">Total</th><td>{money(total)}</td></tr></tfoot>
    </table>
  );
}
