import { request } from './http';

const BASE = '/product-service/api';

export const getProducts = () => request(`${BASE}/products/find/all`);
export const getProduct = (id) => request(`${BASE}/products/find/${encodeURIComponent(id)}`);
export const getCategories = () => request(`${BASE}/categories/find/all`);
