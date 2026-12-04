import { Navigate, Outlet, useLocation } from 'react-router';
import { useAdmin } from '../state/admin';

// Las rutas /admin/* (menos el ingreso) piden token; sin él se vuelve al ingreso y luego a donde iba.
export default function RequireAdmin() {
  const { token } = useAdmin();
  const { pathname, search } = useLocation();
  if (!token) return <Navigate to="/admin/ingresar" replace state={{ from: pathname + search }} />;
  return <Outlet />;
}
