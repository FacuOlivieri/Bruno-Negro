import { request } from './http';

const BASE = '/client-service/api/clients';

// El backend responde 401 si los datos no coinciden. Si coinciden devuelve { client, token };
// el token queda guardado junto al cliente en la sesión (todavía no se manda en los pedidos:
// las rutas de la tienda son públicas y un token vencido las rompería).
export async function login(email, password) {
  const { client, token } = await request(`${BASE}/loginRequest`, { method: 'POST', body: { email, password } });
  return { ...client, token };
}

export async function register(client) {
  try {
    await request(`${BASE}/create`, { method: 'POST', body: client });
  } catch (error) {
    // 409: el email ya existe; se marca el campo para que el formulario lo señale.
    if (error.status === 409) error.field = 'email';
    throw error;
  }
  // El alta no devuelve token: se ingresa con los mismos datos para obtenerlo.
  return login(client.email, client.password);
}
