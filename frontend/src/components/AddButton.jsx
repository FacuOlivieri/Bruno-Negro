import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router';
import { useSession } from '../state/session';
import { useCart } from '../state/cart';

// Agrega al carrito; sin sesión, pasa por "Ingresar" y vuelve con el pedido pendiente.
export default function AddButton({ idProduct, quantity = 1, label = 'Agregar', name }) {
  const { client } = useSession();
  const { add, busy } = useCart();
  const navigate = useNavigate();
  const { pathname, search } = useLocation();
  const [result, setResult] = useState(null);
  const [sending, setSending] = useState(false);
  const valid = Number.isInteger(quantity) && quantity > 0;

  const toLogin = () =>
    navigate('/ingresar', { state: { from: pathname + search, add: { idProduct, quantity } } });

  async function click() {
    if (!valid) {
      setResult({ error: 'La cantidad tiene que ser un número entero mayor que cero.' });
      return;
    }
    if (!client) {
      toLogin();
      return;
    }
    setSending(true);
    setResult(null);
    try {
      await add(idProduct, quantity);
      setResult({ ok: 'Agregado al carrito' });
    } catch (error) {
      // Sesión vencida o ajena: api/http.js ya la cerró; se ingresa de nuevo y el producto queda pendiente.
      if (error.status === 401 || error.status === 403) toLogin();
      else setResult({ error: error.message });
    } finally {
      setSending(false);
    }
  }

  return (
    <div className="add">
      <button type="button" className="button" disabled={busy} onClick={click} aria-label={name && `${label}: ${name}`}>
        {sending ? 'Agregando…' : label}
      </button>
      <p className={result?.error ? 'error' : 'ok'} role="status">{result?.error || result?.ok}</p>
    </div>
  );
}
