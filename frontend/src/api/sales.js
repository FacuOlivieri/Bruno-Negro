import { request } from './http';

// Solo el administrador: el gateway usa su cookie en esta ruta. Sin ventas responde una lista vacía.
export const listSales = () => request('/sale-service/api/sales/find/all');
