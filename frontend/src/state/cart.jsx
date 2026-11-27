import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import * as api from '../api/carts';
import { useSession } from './session';

const CartContext = createContext(null);

export function CartProvider({ children }) {
  const { client } = useSession();
  const idUser = client?.idClient;
  const [state, setState] = useState({ idUser: null, cart: null, status: 'idle' });
  const [busy, setBusy] = useState(false);
  const version = useRef(0);

  // Cada escritura invalida las lecturas en curso, para que una respuesta vieja no pise una nueva.
  const store = useCallback((forUser, cart, status = 'ready') => {
    version.current += 1;
    setState({ idUser: forUser, cart, status });
  }, []);

  const reload = useCallback(async () => {
    if (!idUser) return;
    const mine = ++version.current;
    setState((s) => ({ idUser, cart: s.idUser === idUser ? s.cart : null, status: 'loading' }));
    let next;
    try {
      next = { cart: await api.findCart(idUser), status: 'ready' };
    } catch {
      next = { cart: null, status: 'error' };
    }
    if (mine === version.current) setState({ idUser, ...next });
  }, [idUser]);

  useEffect(() => { reload(); }, [reload]);

  // Un cambio por vez. Si falla, se vuelve a leer el carrito para no mostrar datos viejos.
  async function mutate(action) {
    setBusy(true);
    try {
      return await action();
    } catch (error) {
      await reload();
      throw error;
    } finally {
      setBusy(false);
    }
  }

  const mine = state.idUser === idUser;
  const cart = mine ? state.cart : null;

  const value = {
    cart,
    busy,
    status: !idUser ? 'idle' : mine ? state.status : 'loading',
    lines: cart?.productList.length || 0,
    reload,
    // "who" permite agregar justo después de ingresar, antes de que React actualice la sesión.
    add: (idProduct, quantity, who = client) => mutate(async () => {
      const current = await api.getOrCreateCart(who.idClient);
      const next = await api.addToCart(current.idCart, idProduct, quantity);
      store(who.idClient, next);
    }),
    setQuantity: (line, quantity) => mutate(async () => {
      await api.changeQuantity(cart.idCart, line, quantity);
      await reload();
    }),
    remove: (idProduct) => mutate(async () => {
      store(idUser, await api.removeFromCart(cart.idCart, idProduct));
    }),
    clear: () => mutate(async () => {
      await api.clearCart(cart.idCart);
      await reload();
    }),
  };

  return <CartContext value={value}>{children}</CartContext>;
}

export const useCart = () => useContext(CartContext);
