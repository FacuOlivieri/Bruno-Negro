import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import * as api from '../api/carts';
import { forgetGuestCart } from './guest';
import { useSession } from './session';

const CartContext = createContext(null);

export function CartProvider({ children }) {
  const { client } = useSession();
  const idUser = client?.idClient;
  // El carrito es del cliente en sesión o, si no hay, del invitado.
  const owner = idUser ?? 'guest';
  const [state, setState] = useState({ owner: null, cart: null, status: 'idle' });
  const [busy, setBusy] = useState(false);
  const version = useRef(0);

  // Cada escritura invalida las lecturas en curso, para que una respuesta vieja no pise una nueva.
  const store = useCallback((forOwner, cart, status = 'ready') => {
    version.current += 1;
    setState({ owner: forOwner, cart, status });
  }, []);

  const reload = useCallback(async () => {
    const mine = ++version.current;
    setState((s) => ({ owner, cart: s.owner === owner ? s.cart : null, status: 'loading' }));
    let next;
    try {
      next = { cart: idUser ? await api.findCart(idUser) : await api.findGuestCart(), status: 'ready' };
    } catch {
      next = { cart: null, status: 'error' };
    }
    if (mine === version.current) setState({ owner, ...next });
  }, [idUser, owner]);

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

  const mine = state.owner === owner;
  const cart = mine ? state.cart : null;

  const value = {
    cart,
    busy,
    status: mine ? state.status : 'loading',
    lines: cart?.productList.length || 0,
    reload,
    add: (idProduct, quantity) => mutate(async () => {
      if (!client) {
        store(owner, await api.addToGuestCart(idProduct, quantity));
        return;
      }
      const current = await api.getOrCreateCart(idUser);
      store(idUser, await api.addToCart(current.idCart, idProduct, quantity));
    }),
    // Al ingresar: pasa las líneas del carrito de invitado al del cliente. Se llama con el carrito que se veía
    // antes de iniciar sesión. El invitado se olvida solo si pasó todo; devuelve cuántas líneas no pasaron.
    moveGuestCart: async (who) => {
      const lines = client ? [] : (cart?.productList || []).filter((line) => line.available);
      let failed = 0;
      for (const line of lines) {
        try {
          const current = await api.getOrCreateCart(who.idClient);
          store(who.idClient, await api.addToCart(current.idCart, line.idProduct, line.productQuantity));
        } catch {
          failed += 1;
        }
      }
      if (!failed) forgetGuestCart();
      return { moved: lines.length - failed, failed };
    },
    setQuantity: (line, quantity) => mutate(async () => {
      await api.changeQuantity(cart.idCart, line, quantity);
      await reload();
    }),
    remove: (idProduct) => mutate(async () => {
      store(owner, await api.removeFromCart(cart.idCart, idProduct));
    }),
    clear: () => mutate(async () => {
      await api.clearCart(cart.idCart);
      await reload();
    }),
  };

  return <CartContext value={value}>{children}</CartContext>;
}

export const useCart = () => useContext(CartContext);
