import { createContext, useContext, useSyncExternalStore } from 'react';

// Cliente en sesión, con el JWT de client-service dentro (client.token). Es un store y no solo
// estado de React porque api/http.js tiene que leer el token fuera de React.
const KEY = 'bn.cliente';
const SessionContext = createContext(null);
const listeners = new Set();

function readClient() {
  try {
    const saved = JSON.parse(localStorage.getItem(KEY));
    // Una sesión guardada antes de que existiera el token ya no sirve: el carrito y la compra lo exigen.
    return saved?.token ? saved : null;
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

export const getClientToken = () => state.client?.token;
export const getClientNotice = () => state.notice;
export const clientSignIn = (client) => change(client);
export const clientSignOut = (notice) => change(null, notice);

export function SessionProvider({ children }) {
  const { client, notice } = useSyncExternalStore(subscribe, () => state);
  return <SessionContext value={{ client, notice, signIn: clientSignIn, signOut }}>{children}</SessionContext>;
}

export const useSession = () => useContext(SessionContext);
