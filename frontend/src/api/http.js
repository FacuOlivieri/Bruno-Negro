import { adminSignOut, isAdminSignedIn } from '../state/admin';
import { forgetGuestCart } from '../state/guest';
import { clientSignOut, getClient } from '../state/session';

// Única puerta al backend: /gw lo reenvía Vite (desarrollo) o Caddy (producción) al API Gateway.
const BASE = '/gw';

export class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

// El navegador no puede borrar una cookie HttpOnly: se lo pide al servicio que la creó.
// Si el pedido falla, la cookie vence sola junto con el token.
export const expireAdminCookie = () => request('/auth-service/auth/logout', { method: 'DELETE' }).catch(() => {});
export const expireClientCookie = () => request('/client-service/api/clients/logout', { method: 'DELETE' }).catch(() => {});

export async function request(path, { method = 'GET', body } = {}) {
  // El JWT viaja en una cookie HttpOnly que el gateway convierte en Authorization solo donde hace falta.
  // Estas reglas dicen qué sesión se cierra ante un 401 o 403. Admin: escrituras de product-service y la
  // lectura de ventas (el gateway le manda ahí solo la cookie del admin). Cliente: su cuenta, su carrito y la compra.
  const salesRead = method === 'GET' && /^\/sale-service\/api\/sales\/find(\/|$)/.test(path);
  const admin = salesRead || (method !== 'GET' && path.startsWith('/product-service'));
  const own = !salesRead && /^\/(client-service\/api\/clients\/(find|update)\/\d+$|cart-service\/|sale-service\/)/.test(path);
  const signedIn = admin ? isAdminSignedIn() : own && Boolean(getClient());
  // Carrito y compra: sin cliente, quien llama es el invitado (cookie bn_guest_token).
  const cartOrSale = !salesRead && /^\/(cart|sale)-service\//.test(path);
  const guest = cartOrSale && !getClient();
  // X-Requested-With: sin él el gateway ignora la cookie (protección CSRF).
  // Con FormData el navegador arma solo el Content-Type (lleva el separador del multipart).
  const headers = {
    'X-Requested-With': 'XMLHttpRequest',
    ...(body && !(body instanceof FormData) && { 'Content-Type': 'application/json' }),
  };
  let response;
  try {
    response = await fetch(BASE + path, {
      method,
      headers,
      body: body instanceof FormData || !body ? body : JSON.stringify(body),
    });
  } catch {
    throw new ApiError(0, 'No pudimos conectar con el servidor.');
  }
  const data = await response.json().catch(() => null);
  // La cookie del invitado venció o el carrito ya no es suyo: se olvida el id y se arma otro al agregar.
  if (guest && (response.status === 401 || response.status === 403)) forgetGuestCart();
  if (signedIn && (response.status === 401 || response.status === 403)) {
    // En carrito y compra, si la cookie del cliente venció el gateway usa la del invitado y el 403 también es "venció".
    const expired = response.status === 401 || cartOrSale;
    const notice = 'Tu sesión venció, ingresá de nuevo.';
    if (admin) {
      adminSignOut(expired ? notice : 'Ese usuario no tiene permiso de administrador.');
      expireAdminCookie();
    } else {
      clientSignOut(expired ? notice : 'Esa cuenta no es tuya.');
      expireClientCookie();
    }
  }
  if (!response.ok) {
    // product-service usa "mensaje" y el resto "message".
    throw new ApiError(response.status, data?.mensaje || data?.message || 'El servidor no pudo completar el pedido.');
  }
  return data;
}
