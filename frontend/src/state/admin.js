import { useSyncExternalStore } from 'react';

// Token del administrador (JWT de auth-service). Va aparte de la sesión de clientes (state/session.jsx).
// Es un store chico y no un Provider porque api/http.js tiene que leerlo fuera de React.
const KEY = 'bn.admin.token';
const listeners = new Set();

function read() {
  try {
    return localStorage.getItem(KEY);
  } catch {
    return null;
  }
}

// notice: por qué se perdió la sesión (la muestra la pantalla de ingreso).
let state = { token: read(), notice: '' };

function change(token, notice = '') {
  state = { token, notice };
  try {
    if (token) localStorage.setItem(KEY, token);
    else localStorage.removeItem(KEY);
  } catch {
    // Sin almacenamiento (modo privado): el token dura hasta recargar la página.
  }
  listeners.forEach((listener) => listener());
}

export const getAdminToken = () => state.token;
export const getAdminNotice = () => state.notice;
export const adminSignIn = (token) => change(token);
export const adminSignOut = (notice) => change(null, notice);

const subscribe = (listener) => {
  listeners.add(listener);
  return () => listeners.delete(listener);
};
export const useAdmin = () => useSyncExternalStore(subscribe, () => state);
