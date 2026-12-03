import { request } from './http';

const BASE = '/product-service/api';

export const getProducts = () => request(`${BASE}/products/find/all`);
export const getProduct = (id) => request(`${BASE}/products/find/${encodeURIComponent(id)}`);
export const getCategories = () => request(`${BASE}/categories/find/all`);

// Administración: el backend no pide autenticación para escribir.
const send = (path, method, body) => request(`${BASE}${path}`, { method, body });

export const createProduct = (product) => send('/products/create', 'POST', product);
export const updateProduct = (id, product) => send(`/products/update/${id}`, 'PUT', product);
export const deleteProduct = (id) => send(`/products/delete/${id}`, 'DELETE');
export const createCategory = (name) => send('/categories/create', 'POST', { name });
export const updateCategory = (id, name) => send(`/categories/update/${id}`, 'PUT', { name });
export const deleteCategory = (id) => send(`/categories/delete/${id}`, 'DELETE');
