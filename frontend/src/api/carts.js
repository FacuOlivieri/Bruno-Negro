import { ApiError, request } from './http';

const BASE = '/cart-service/api/carts';

// El fallback del circuit breaker responde 200 con idCart 0: es una falla, no un carrito vacío.
async function cartRequest(path, options) {
  const cart = await request(BASE + path, options);
  if (!cart?.idCart) throw new ApiError(503, 'No pudimos actualizar tu carrito. Probá de nuevo.');
  return cart;
}

export async function findCart(idUser) {
  try {
    return await cartRequest(`/find/user?idUser=${idUser}`);
  } catch (error) {
    // También hay 404 si falta un producto del carrito; crear otro carrito ahí lo duplicaría.
    if (error.status === 404 && /no existe carrito/i.test(error.message)) return null;
    throw error;
  }
}

// Dos pedidos simultáneos crearían dos carritos para el mismo cliente: se comparte el que está en curso.
const opening = new Map();
export function getOrCreateCart(idUser) {
  if (!opening.has(idUser)) {
    const cart = findCart(idUser)
      .then((found) => found || cartRequest('/create', { method: 'POST', body: { idUser } }))
      .finally(() => opening.delete(idUser));
    opening.set(idUser, cart);
  }
  return opening.get(idUser);
}

export const addToCart = (idCart, idProduct, quantity) =>
  cartRequest(`/add/${idCart}`, { method: 'PUT', body: { idProduct, quantity } });

export const removeFromCart = (idCart, idProduct) =>
  cartRequest(`/delete/${idCart}/product/${idProduct}`, { method: 'DELETE' });

export const clearCart = (idCart) => request(`${BASE}/clear/${idCart}`, { method: 'DELETE' });

// El backend solo suma cantidades. Para bajar: quitar y volver a agregar.
export async function changeQuantity(idCart, { idProduct, productQuantity }, quantity) {
  if (!Number.isInteger(quantity) || quantity < 1 || quantity === productQuantity) return;
  if (quantity > productQuantity) {
    await addToCart(idCart, idProduct, quantity - productQuantity);
    return;
  }
  await removeFromCart(idCart, idProduct);
  try {
    await addToCart(idCart, idProduct, quantity);
  } catch (error) {
    error.message = 'El producto se quitó del carrito y no pudimos volver a agregarlo.';
    error.removed = { idProduct, quantity };
    throw error;
  }
}

export const createSale = (idCart) =>
  request(`/sale-service/api/sales/create?idCarrito=${idCart}`, { method: 'POST' });
