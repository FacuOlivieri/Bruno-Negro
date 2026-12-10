import { finalPrice } from './price';

export const PAGE_SIZE = 24;
const COLORS = ['#0e8c7f', '#b3362c', '#8a6100', '#5b4b9a', '#35566b'];

export const categoryColor = (idCategory) => COLORS[Math.abs(idCategory - 1) % COLORS.length];

// El backend guarda las categorías en mayúsculas.
export const titleCase = (text = '') =>
  text.charAt(0).toLocaleUpperCase('es-AR') + text.slice(1).toLocaleLowerCase('es-AR');

// Convención de nombres: el backend no tiene unidad de venta.
export const isByMeter = (productName = '') => productName.toLowerCase().includes('(por metro)');

const plain = (text) => (text || '').normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase();

const SORTS = {
  nombre: (a, b) => a.productName.localeCompare(b.productName, 'es-AR'),
  'precio-asc': (a, b) => finalPrice(a) - finalPrice(b),
  'precio-desc': (a, b) => finalPrice(b) - finalPrice(a),
};

// Opciones del filtro "Marca" (tienda y admin): sin repetidos ni vacías.
export const brandsOf = (products) => [...new Set(products.map((p) => p.brand).filter(Boolean))].sort();

export function queryProducts(products, { q, category, brand, sort, page } = {}) {
  const needle = plain(q).trim();
  const matches = products
    .filter((p) => !category || String(p.category?.idCategory) === String(category))
    .filter((p) => !brand || p.brand === brand)
    .filter((p) => !needle || plain(`${p.productName} ${p.code}`).includes(needle))
    .sort(SORTS[sort] || SORTS.nombre);
  const pages = Math.max(1, Math.ceil(matches.length / PAGE_SIZE));
  const current = Math.min(pages, Math.max(1, Math.trunc(Number(page)) || 1));
  return {
    items: matches.slice((current - 1) * PAGE_SIZE, current * PAGE_SIZE),
    total: matches.length,
    pages,
    page: current,
  };
}
