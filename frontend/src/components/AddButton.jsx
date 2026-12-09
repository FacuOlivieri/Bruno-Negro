import { useState } from 'react';
import { useCart } from '../state/cart';

// Agrega al carrito: el del cliente en sesión o, si no hay, el de invitado.
export default function AddButton({ idProduct, quantity = 1, label = 'Agregar', name }) {
  const { add, busy } = useCart();
  const [result, setResult] = useState(null);
  const [sending, setSending] = useState(false);
  const valid = Number.isInteger(quantity) && quantity > 0;

  async function click() {
    if (!valid) {
      setResult({ error: 'La cantidad tiene que ser un número entero mayor que cero.' });
      return;
    }
    setSending(true);
    setResult(null);
    try {
      await add(idProduct, quantity);
      setResult({ ok: 'Agregado al carrito' });
    } catch (error) {
      setResult({ error: error.message });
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
