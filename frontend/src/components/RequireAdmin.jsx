import { Navigate, Outlet, useLocation } from 'react-router';
import { useAdmin } from '../state/admin';

// Las rutas /admin/* piden sesión; sin ella se vuelve al ingreso (el mismo de los clientes) y luego a donde iba.
export default function RequireAdmin() {
  const { signedIn } = useAdmin();
  const { pathname, search } = useLocation();
  if (!signedIn) return <Navigate to="/ingresar" replace state={{ from: pathname + search }} />;
  return <Outlet />;
}
