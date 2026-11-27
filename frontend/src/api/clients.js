import { ApiError, request } from './http';

const BASE = '/client-service/api/clients';
const findByEmail = (email) => request(`${BASE}/find/email?email=${encodeURIComponent(email)}`);

export async function login(email, password) {
  const valid = await request(`${BASE}/loginRequest`, { method: 'POST', body: { email, password } });
  if (valid !== true) throw new ApiError(401, 'Email o contraseña incorrectos.');
  return findByEmail(email);
}

export async function register(client) {
  // El backend acepta emails repetidos y eso rompe el login: se consulta antes.
  try {
    await findByEmail(client.email);
  } catch (error) {
    if (error.status !== 404) throw error;
    return request(`${BASE}/create`, { method: 'POST', body: client });
  }
  const taken = new ApiError(409, 'Ya hay una cuenta con ese email. Ingresá con ella.');
  taken.field = 'email';
  throw taken;
}
