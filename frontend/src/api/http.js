import { adminSignOut, getAdminToken } from '../state/admin';

// Única puerta al backend: /gw lo reenvía Vite (desarrollo) o Caddy (producción) al API Gateway.
const BASE = '/gw';

export class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

export async function request(path, { method = 'GET', body } = {}) {
  // El token del admin va solo en las escrituras de product-service: un token vencido hace que
  // el servicio responda 401 incluso en rutas públicas, así que las lecturas no lo llevan.
  const token = method !== 'GET' && path.startsWith('/product-service') ? getAdminToken() : null;
  // Con FormData el navegador arma solo el Content-Type (lleva el separador del multipart).
  const headers = {
    ...(body && !(body instanceof FormData) && { 'Content-Type': 'application/json' }),
    ...(token && { Authorization: `Bearer ${token}` }),
  };
  let response;
  try {
    response = await fetch(BASE + path, {
      method,
      headers: Object.keys(headers).length ? headers : undefined,
      body: body instanceof FormData || !body ? body : JSON.stringify(body),
    });
  } catch {
    throw new ApiError(0, 'No pudimos conectar con el servidor.');
  }
  const data = await response.json().catch(() => null);
  if (token && (response.status === 401 || response.status === 403)) {
    adminSignOut(response.status === 401
      ? 'Tu sesión venció, ingresá de nuevo.'
      : 'Ese usuario no tiene permiso de administrador.');
  }
  if (!response.ok) {
    // product-service usa "mensaje" y el resto "message".
    throw new ApiError(response.status, data?.mensaje || data?.message || 'El servidor no pudo completar el pedido.');
  }
  return data;
}
