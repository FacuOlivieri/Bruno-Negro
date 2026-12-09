// Id del carrito del invitado. No es un secreto: sin la cookie bn_guest_token (HttpOnly) no abre nada.
// Vive en una variable y en localStorage; api/http.js lo consulta fuera de React, como la sesión.
const KEY = 'bn.carrito';

function readCartId() {
  try {
    return Number(localStorage.getItem(KEY)) || null;
  } catch {
    return null;
  }
}

let cartId = readCartId();

export const getGuestCart = () => cartId;

export function setGuestCart(id) {
  cartId = id;
  try {
    if (id) localStorage.setItem(KEY, String(id));
    else localStorage.removeItem(KEY);
  } catch {
    // Sin almacenamiento (modo privado): el carrito dura hasta recargar la página.
  }
}

export const forgetGuestCart = () => setGuestCart(null);
