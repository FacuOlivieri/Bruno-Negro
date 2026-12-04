import { request } from './http';

const BASE = '/client-service/api/clients';

// El backend responde 401 si los datos no coinciden y devuelve el cliente si coinciden.
export const login = (email, password) =>
  request(`${BASE}/loginRequest`, { method: 'POST', body: { email, password } });

export async function register(client) {
  try {
    return await request(`${BASE}/create`, { method: 'POST', body: client });
  } catch (error) {
    // 409: el email ya existe; se marca el campo para que el formulario lo señale.
    if (error.status === 409) error.field = 'email';
    throw error;
  }
}
