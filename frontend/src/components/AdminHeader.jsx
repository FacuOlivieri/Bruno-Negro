import { Link, NavLink, useNavigate } from 'react-router';
import { expireAdminCookie } from '../api/http';
import { adminSignOut } from '../state/admin';

export default function AdminHeader() {
  const navigate = useNavigate();
  return (
    <header className="header admin-header">
      <Link className="logo" to="/admin">Bruno Negro</Link>
      <span className="admin-tag">Administración</span>
      <nav className="admin-nav" aria-label="Administración">
        <NavLink to="/admin" end>Productos</NavLink>
        <NavLink to="/admin/categorias">Categorías</NavLink>
        <NavLink to="/admin/precios">Precios</NavLink>
        <NavLink to="/admin/ventas">Ventas</NavLink>
      </nav>
      <span className="admin-exit">
        <Link to="/">Ver la tienda</Link>
        <button type="button" className="link" onClick={() => { adminSignOut(); expireAdminCookie(); navigate('/ingresar'); }}>Salir</button>
      </span>
    </header>
  );
}
