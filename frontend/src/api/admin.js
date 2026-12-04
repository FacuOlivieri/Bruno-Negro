import { request } from './http';

// El backend responde { username, msg, token }, o 401 si los datos no coinciden.
export async function adminLogin(username, password) {
  try {
    const { token } = await request('/auth-service/auth/login', { method: 'POST', body: { username, password } });
    return token;
  } catch (error) {
    if (error.status === 401) error.message = 'Usuario o contraseña incorrectos.';
    throw error;
  }
}
