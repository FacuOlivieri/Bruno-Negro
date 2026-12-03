import { createContext, useContext, useState } from 'react';

// Sesión de demostración: se guarda el cliente en el navegador. NO es seguridad (falta autenticación).
const KEY = 'bn.cliente';
const SessionContext = createContext(null);

function readClient() {
  try {
    return JSON.parse(localStorage.getItem(KEY));
  } catch {
    return null;
  }
}

function saveClient(client) {
  try {
    if (client) localStorage.setItem(KEY, JSON.stringify(client));
    else localStorage.removeItem(KEY);
  } catch {
    // Sin almacenamiento (modo privado): la sesión dura hasta recargar la página.
  }
}

export function SessionProvider({ children }) {
  const [client, setClient] = useState(readClient);
  const change = (next) => {
    saveClient(next);
    setClient(next);
  };
  return (
    <SessionContext value={{ client, signIn: change, signOut: () => change(null) }}>
      {children}
    </SessionContext>
  );
}

export const useSession = () => useContext(SessionContext);
