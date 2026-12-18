import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router';
import { createSale } from '../api/carts';
import { useSession } from '../state/session';
import { useCart } from '../state/cart';
import { money } from '../lib/price';
import { validateBuyer } from '../lib/validate';
import { Loading, Message } from '../components/ui';
import { FIELDS } from './Account';

const UNCERTAIN = 'Es posible que tu pedido ya se haya registrado. No lo cargues de nuevo sin consultarnos.';

// Mismos largos máximos que el backend (BuyerDTO).
const BUYER_FIELDS = { firstName: 100, surname: 100, email: 254, cellPhone: 30, address: 200 };

export default function Checkout() {
  const { client } = useSession();
  const { cart, status, busy, reload } = useCart();
  const [sale, setSale] = useState(null);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState('');
  // La respuesta se perdió o el servidor falló: no se sabe si la venta quedó registrada.
  const [uncertain, setUncertain] = useState(false);
  const [errors, setErrors] = useState({});
  const inFlight = useRef(false);

  useEffect(() => { document.title = 'Confirmar pedido | Bruno Negro'; }, []);

  async function confirm(event) {
    event.preventDefault();
    if (inFlight.current) return;
    const form = event.currentTarget;
    const buyer = Object.fromEntries(new FormData(form));
    Object.keys(buyer).forEach((k) => { buyer[k] = buyer[k].trim(); });
    const found = validateBuyer(buyer);
    setErrors(found);
    setError('');
    const first = Object.keys(BUYER_FIELDS).find((n) => found[n]);
    if (first) {
      form.elements[first].focus();
      return;
    }
    inFlight.current = true;
    setUncertain(false);
    setSending(true);
    try {
      setSale(await createSale(cart.idCart, buyer));
      window.scrollTo(0, 0);
    } catch (failure) {
      setUncertain(failure.status === 0 || failure.status >= 500);
      // 400: el backend dice qué dato está mal. 409: hay productos que ya no están disponibles.
      setError(failure.status === 400 || failure.status === 409 ? failure.message : 'No pudimos confirmar el pedido. Revisá tu carrito antes de volver a intentar.');
    } finally {
      // El backend vacía el carrito al registrar la venta.
      await reload();
      inFlight.current = false;
      setSending(false);
    }
  }

  if (sale) {
    return (
      <div className="page narrow">
        <h1>Pedido de demostración registrado</h1>
        <p role="status">Venta número <strong>{sale.idSale}</strong>. No se cobra ni se entrega nada.</p>
        <Summary lines={sale.details} total={sale.totalPrice} />
        <Link className="button" to="/productos">Volver al catálogo</Link>
      </div>
    );
  }

  if (status === 'error') {
    return (
      <Message title="No pudimos cargar tu carrito" alert>
        {error && <p>{uncertain ? UNCERTAIN : error}</p>}
        <button type="button" className="button" onClick={reload}>Reintentar</button>
      </Message>
    );
  }
  if (status === 'loading' && !cart) return <Loading />;
  if (!cart?.productList.length) {
    return (
      <Message title="No hay nada para confirmar">
        {error && <p className="error" role="alert">{uncertain ? UNCERTAIN : error}</p>}
        <Link className="button" to="/productos">Ver el catálogo</Link>
      </Message>
    );
  }

  const hasUnavailable = cart.productList.some((line) => !line.available);

  return (
    <form className="page narrow" onSubmit={confirm} noValidate>
      <h1>Confirmar pedido</h1>
      <h2>Tus datos</h2>
      {Object.entries(BUYER_FIELDS).map(([name, maxLength]) => {
        const { label, type = 'text', ...props } = FIELDS[name];
        return (
          <div className="field" key={name}>
            <label htmlFor={name}>{label}</label>
            <input
              {...props} id={name} name={name} type={type} required maxLength={maxLength}
              autoComplete={name === 'email' ? 'email' : props.autoComplete}
              defaultValue={client?.[name] ?? ''}
              aria-invalid={errors[name] ? 'true' : undefined}
              aria-describedby={errors[name] ? `${name}-error` : undefined}
              onChange={() => errors[name] && setErrors({ ...errors, [name]: undefined })}
            />
            {errors[name] && <p className="error" id={`${name}-error`}>{errors[name]}</p>}
          </div>
        );
      })}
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
        <button type="submit" className="button" disabled={sending || busy || hasUnavailable}>
          {sending ? 'Confirmando…' : 'Confirmar pedido de demostración'}
        </button>
      </div>
    </form>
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
