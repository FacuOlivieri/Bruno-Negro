import { request } from './http';

const BASE = '/client-service/api/clients';

// El backend responde 401 si los datos no coinciden. Si coinciden deja el token en una cookie HttpOnly
// y devuelve { client, token }: el front guarda solo el cliente.
export async function login(email, password) {
  const { client } = await request(`${BASE}/loginRequest`, { method: 'POST', body: { email, password } });
  return client;
}

// 409: el email ya existe; se marca el campo para que el formulario lo señale.
function markEmail(error) {
  if (error.status === 409) error.field = 'email';
  throw error;
}

export async function register(client) {
  await request(`${BASE}/create`, { method: 'POST', body: client }).catch(markEmail);
  // El alta no crea sesión: se ingresa con los mismos datos para obtener la cookie.
  return login(client.email, client.password);
}

export const fetchMe = (id) => request(`${BASE}/find/${id}`);

export const updateMe = (id, data) =>
  request(`${BASE}/update/${id}`, { method: 'PUT', body: data }).catch(markEmail);
