import { useEffect } from 'react';
import { Link, Navigate, Route, Routes, useLocation } from 'react-router';
import Header from './components/Header';
import AdminHeader from './components/AdminHeader';
import RequireAdmin from './components/RequireAdmin';
import AdminProducts from './pages/admin/Products';
import AdminCategories from './pages/admin/Categories';
import AdminSales from './pages/admin/Sales';
import ProductForm from './pages/admin/ProductForm';
import { Message } from './components/ui';
import Catalog from './pages/Catalog';
import Product from './pages/Product';
import Account from './pages/Account';
import MyAccount from './pages/MyAccount';
import Cart from './pages/Cart';
import Checkout from './pages/Checkout';

export default function App() {
  const { pathname, state } = useLocation();
  const admin = pathname.startsWith('/admin');
  // Al cambiar de pantalla se vuelve arriba.
  useEffect(() => { window.scrollTo(0, 0); }, [pathname]);

  return (
    <>
      <a className="skip" href="#contenido">Saltar al contenido</a>
      {admin ? <AdminHeader /> : <Header />}
      <p className="demo">
        {admin ? (
          <><strong>Panel de administración de demostración.</strong> Los cambios se guardan en la base de datos de
          verdad.</>
        ) : (
          <><strong>Tienda de demostración.</strong> No se toman pedidos ni pagos reales, los precios son de ejemplo
          y no hay que cargar datos personales verdaderos.</>
        )}
      </p>
      <main id="contenido">
        {!admin && <p className="notice" role="status">{state?.notice}</p>}
        <Routes>
          {/* El ingreso es uno solo (/ingresar); esto cubre los favoritos viejos */}
          <Route path="/admin/ingresar" element={<Navigate to="/ingresar" replace />} />
          <Route element={<RequireAdmin />}>
            <Route path="/admin" element={<AdminProducts />} />
            <Route path="/admin/productos/nuevo" element={<ProductForm />} />
            <Route path="/admin/productos/:id" element={<ProductForm />} />
            <Route path="/admin/categorias" element={<AdminCategories />} />
            <Route path="/admin/ventas" element={<AdminSales />} />
          </Route>
          <Route path="/" element={<Catalog />} />
          <Route path="/producto/:id" element={<Product />} />
          <Route path="/ingresar" element={<Account mode="login" />} />
          <Route path="/registro" element={<Account mode="register" />} />
          <Route path="/mi-cuenta" element={<MyAccount />} />
          <Route path="/carrito" element={<Cart />} />
          <Route path="/confirmar" element={<Checkout />} />
          <Route path="*" element={
            <Message title="Esa página no existe"><Link className="button" to="/">Ir al catálogo</Link></Message>
          } />
        </Routes>
      </main>
    </>
  );
}
