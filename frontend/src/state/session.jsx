import { createContext, useContext, useSyncExternalStore } from 'react';

// Datos del cliente en sesión, sin el token: el JWT va en una cookie HttpOnly que JavaScript no lee.
// Es un store y no solo estado de React porque api/http.js lo consulta fuera de React.
const KEY = 'bn.sesion';
const SessionContext = createContext(null);
const listeners = new Set();

function readClient() {
  try {
    // La clave anterior guardaba el token y esa sesión no tiene cookie: se borra.
    localStorage.removeItem('bn.cliente');
    return JSON.parse(localStorage.getItem(KEY));
  } catch {
    return null;
  }
}

// notice: por qué se perdió la sesión (la muestra la pantalla de ingreso).
let state = { client: readClient(), notice: '' };

function change(client, notice = '') {
  state = { client, notice };
  try {
    if (client) localStorage.setItem(KEY, JSON.stringify(client));
    else localStorage.removeItem(KEY);
  } catch {
    // Sin almacenamiento (modo privado): la sesión dura hasta recargar la página.
  }
  listeners.forEach((listener) => listener());
}

const subscribe = (listener) => {
  listeners.add(listener);
  return () => listeners.delete(listener);
};
const signOut = () => change(null);

export const getClient = () => state.client;
export const getClientNotice = () => state.notice;
export const clientSignIn = (client) => change(client);
export const clientSignOut = (notice) => change(null, notice);

export function SessionProvider({ children }) {
  const { client, notice } = useSyncExternalStore(subscribe, () => state);
  return <SessionContext value={{ client, notice, signIn: clientSignIn, signOut }}>{children}</SessionContext>;
}

export const useSession = () => useContext(SessionContext);
