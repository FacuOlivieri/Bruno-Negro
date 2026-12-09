import { useSyncExternalStore } from 'react';

// Marca de que el administrador ingresó; su JWT va en una cookie HttpOnly. Aparte de la sesión de clientes
// (state/session.jsx). Es un store chico y no un Provider porque api/http.js lo consulta fuera de React.
const KEY = 'bn.admin';
const listeners = new Set();

function read() {
  try {
    // La clave anterior guardaba el token: se borra.
    localStorage.removeItem('bn.admin.token');
    return localStorage.getItem(KEY) === '1';
  } catch {
    return false;
  }
}

// notice: por qué se perdió la sesión (la muestra la pantalla de ingreso).
let state = { signedIn: read(), notice: '' };

function change(signedIn, notice = '') {
  state = { signedIn, notice };
  try {
    if (signedIn) localStorage.setItem(KEY, '1');
    else localStorage.removeItem(KEY);
  } catch {
    // Sin almacenamiento (modo privado): la marca dura hasta recargar la página.
  }
  listeners.forEach((listener) => listener());
}

export const isAdminSignedIn = () => state.signedIn;
export const getAdminNotice = () => state.notice;
export const adminSignIn = () => change(true);
export const adminSignOut = (notice) => change(false, notice);

const subscribe = (listener) => {
  listeners.add(listener);
  return () => listeners.delete(listener);
};
export const useAdmin = () => useSyncExternalStore(subscribe, () => state);
