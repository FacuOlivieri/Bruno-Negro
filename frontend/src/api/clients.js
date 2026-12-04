import { request } from './http';

const BASE = '/client-service/api/clients';

// El backend responde 401 si los datos no coinciden. Si coinciden devuelve { client, token };
// el token queda guardado junto al cliente en la sesión; api/http.js lo manda solo al ver o editar
// la cuenta (las rutas de la tienda son públicas y un token vencido las rompería).
export async function login(email, password) {
  const { client, token } = await request(`${BASE}/loginRequest`, { method: 'POST', body: { email, password } });
  return { ...client, token };
}

// 409: el email ya existe; se marca el campo para que el formulario lo señale.
function markEmail(error) {
  if (error.status === 409) error.field = 'email';
  throw error;
}

export async function register(client) {
  await request(`${BASE}/create`, { method: 'POST', body: client }).catch(markEmail);
  // El alta no devuelve token: se ingresa con los mismos datos para obtenerlo.
  return login(client.email, client.password);
}

export const fetchMe = (id) => request(`${BASE}/find/${id}`);

export const updateMe = (id, data) =>
  request(`${BASE}/update/${id}`, { method: 'PUT', body: data }).catch(markEmail);
