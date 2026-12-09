import { request } from './http';

// El backend deja el token en una cookie HttpOnly (el body también lo trae, pero el front no lo usa),
// o responde 401 si los datos no coinciden.
export async function adminLogin(username, password) {
  try {
    await request('/auth-service/auth/login', { method: 'POST', body: { username, password } });
  } catch (error) {
    if (error.status === 401) error.message = 'Usuario o contraseña incorrectos.';
    throw error;
  }
}
