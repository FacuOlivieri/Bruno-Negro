import { useSyncExternalStore } from 'react';

// Marca de que el administrador ingresó; su JWT va en una cookie HttpOnly. Aparte de la sesión de clientes
// (state/session.jsx). Es un store chico y no un Provider porque api/http.js lo consulta fuera de React.
const KEY = 'bn.admin';
// Lo que dura la cookie del admin (auth-service): la marca vence junto con ella, o el panel se abriría sin sesión.
const SESSION_MS = 2 * 60 * 60 * 1000;
const EXPIRED = 'Tu sesión venció, ingresá de nuevo.';
const listeners = new Set();
let timer;

// Hasta cuándo vale la marca guardada (0 si no hay).
function read() {
  try {
    // La clave anterior guardaba el token: se borra.
    localStorage.removeItem('bn.admin.token');
    const until = Number(localStorage.getItem(KEY)) || 0;
    if (until && until <= Date.now()) localStorage.removeItem(KEY);
    return until;
  } catch {
    return 0;
  }
}

// notice: por qué se perdió la sesión (la muestra la pantalla de ingreso).
const saved = read();
let state = { signedIn: saved > Date.now(), notice: saved && saved <= Date.now() ? EXPIRED : '' };
if (state.signedIn) expireAt(saved);

// Cierra la sesión sola al vencer, aunque la pantalla no vuelva a pedir nada al servidor.
function expireAt(until) {
  clearTimeout(timer);
  if (until) timer = setTimeout(expire, until - Date.now());
}

// Otra pestaña pudo volver a ingresar mientras tanto: manda la marca guardada.
function expire() {
  const stored = read();
  if (stored > Date.now()) expireAt(stored);
  else change(false, EXPIRED);
}

function change(signedIn, notice = '') {
  const until = signedIn ? Date.now() + SESSION_MS : 0;
  state = { signedIn, notice };
  expireAt(until);
  try {
    if (signedIn) localStorage.setItem(KEY, String(until));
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
