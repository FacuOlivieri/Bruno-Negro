import { request } from './http';

const BASE = '/product-service/api';

export const getProducts = () => request(`${BASE}/products/find/all`);
export const getProduct = (id) => request(`${BASE}/products/find/${encodeURIComponent(id)}`);
export const getCategories = () => request(`${BASE}/categories/find/all`);

// Administración: el gateway autoriza estas escrituras con la cookie del admin.
const send = (path, method, body) => request(`${BASE}${path}`, { method, body });

export const createProduct = (product) => send('/products/create', 'POST', product);
export const updateProduct = (id, product) => send(`/products/update/${id}`, 'PUT', product);
export const deleteProduct = (id) => send(`/products/delete/${id}`, 'DELETE');
// Cambios masivos: target es { idCategory } o { brand }; responden cuántos productos cambiaron.
export const updateBulkPrices = (target, percentage) => send('/products/bulk/prices', 'PUT', { ...target, percentage });
export const updateBulkDiscounts = (target, discounts) => send('/products/bulk/discounts', 'PUT', { ...target, ...discounts });
export const createCategory = (name) => send('/categories/create', 'POST', { name });
export const updateCategory = (id, name) => send(`/categories/update/${id}`, 'PUT', { name });
export const deleteCategory = (id) => send(`/categories/delete/${id}`, 'DELETE');

// Sube la foto elegida y devuelve la dirección pública para guardar en el producto.
export async function uploadImage(file) {
  const body = new FormData();
  body.append('file', file);
  const { fileName } = await request(`${BASE}/products/images`, { method: 'POST', body });
  return `/gw${BASE}/products/images/${fileName}`;
}
