import { ApiError, request } from './http';
import { getGuestCart, setGuestCart } from '../state/guest';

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

// Carrito de invitado: la cookie bn_guest_token identifica al visitante y el id del carrito queda en localStorage.
// Dos pedidos simultáneos pedirían dos identidades y armarían dos carritos: se comparte el que está en curso.
let guestOpening = null;
export function getOrCreateGuestCart() {
  const idCart = getGuestCart();
  if (idCart) return Promise.resolve({ idCart });
  guestOpening ??= request('/client-service/api/clients/guest', { method: 'POST' })
    .then(() => cartRequest('/create', { method: 'POST', body: {} }))
    .then((cart) => {
      setGuestCart(cart.idCart);
      return cart;
    })
    .finally(() => { guestOpening = null; });
  return guestOpening;
}

// 401/403: la cookie venció o el carrito ya no es de este visitante (http.js ya olvidó el id). No hay carrito.
export async function findGuestCart() {
  const idCart = getGuestCart();
  if (!idCart) return null;
  try {
    return await cartRequest(`/find/${idCart}`);
  } catch (error) {
    if (error.status === 401 || error.status === 403) return null;
    throw error;
  }
}

// Si la cookie o el carrito ya no sirven, se arma otro y se reintenta una sola vez.
export async function addToGuestCart(idProduct, quantity) {
  try {
    const { idCart } = await getOrCreateGuestCart();
    return await addToCart(idCart, idProduct, quantity);
  } catch (error) {
    if (error.status !== 401 && error.status !== 403) throw error;
    const { idCart } = await getOrCreateGuestCart();
    return addToCart(idCart, idProduct, quantity);
  }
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

// buyer: firstName, surname, email, cellPhone, address. La venta los guarda como foto.
export const createSale = (idCart, buyer) =>
  request(`/sale-service/api/sales/create?idCarrito=${idCart}`, { method: 'POST', body: buyer });
