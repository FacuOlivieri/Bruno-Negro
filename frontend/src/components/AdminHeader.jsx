import { Link, NavLink } from 'react-router';

export default function AdminHeader() {
  return (
    <header className="header admin-header">
      <Link className="logo" to="/admin">Bruno Negro</Link>
      <span className="admin-tag">Administración</span>
      <nav className="admin-nav" aria-label="Administración">
        <NavLink to="/admin" end>Productos</NavLink>
        <NavLink to="/admin/categorias">Categorías</NavLink>
      </nav>
      <Link className="admin-exit" to="/">Ver la tienda</Link>
    </header>
  );
}
