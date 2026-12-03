// Carga productos de ejemplo por la API. Se puede correr varias veces: no repite códigos.
// Uso: npm run seed            (6 productos con foto)
//      npm run seed -- 200     (suma 200 productos genéricos para probar la paginación; solo en local)
const GATEWAY = process.env.GATEWAY_URL || 'http://localhost:8085';
const API = `${GATEWAY}/product-service/api`;

async function call(path, body) {
  const response = await fetch(API + path, body && {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body),
  });
  const data = await response.json().catch(() => null);
  if (!response.ok) {
    throw Object.assign(new Error(`${response.status} en ${path}: ${data?.mensaje || data?.message || ''}`), { status: response.status });
  }
  return data;
}

const sample = (code, category, brand, productName, unitPrice, image, description) => ({
  code, category, brand, productName, unitPrice, imageUrl: image && `/productos/${image}.png`,
  description: `${description} Producto y precio de ejemplo.`,
});

const products = [
  sample('DIS-785625', 'DISYUNTORES', 'Sica', 'Disyuntor diferencial Sica 2x25 A', 38900, 'disyuntor-sica-2x25', 'Interruptor diferencial bipolar de 25 A y 30 mA.'),
  sample('TER-001', 'TÉRMICAS', 'Sica', 'Llave térmica Sica', 12450, 'termica-sica', 'Llave térmica bipolar.'),
  sample('CAB-025R-M', 'CABLES', '', 'Cable unipolar rojo 2,5 mm² (por metro)', 780, 'cable-rojo-2-5', 'Cable rojo de 2,5 mm², se vende en metros enteros.'),
  sample('CAB-025R-100', 'CABLES', '', 'Cable unipolar rojo 2,5 mm² (rollo 100 m)', 64200, 'cable-rojo-2-5', 'Rollo de 100 metros de cable rojo de 2,5 mm².'),
  sample('FIC-H10', 'FICHAS', 'Richi', 'Ficha hembra Richi 10 A 250 V', 3180, 'ficha-richi-hembra', 'Ficha hembra de prolongación, 10 A, 250 V, IP20.'),
  sample('FIC-M10', 'FICHAS', 'Richi', 'Ficha macho Richi', 2760, 'ficha-richi-macho', 'Ficha macho de tres patas.'),
];

const extra = Number(process.argv[2]) || 0;
if (extra && !/\/\/(localhost|127\.0\.0\.1)[:/]/.test(`${GATEWAY}/`)) {
  throw new Error('Los productos genéricos son solo para pruebas locales.');
}
for (let i = 1; i <= extra; i++) {
  products.push(sample(`PRUEBA-${String(i).padStart(4, '0')}`, 'PRUEBAS', '', `Producto de prueba ${i}`, 1000 + i, '', 'Solo para probar la paginación.'));
}

const categories = new Map((await call('/categories/find/all')).map((c) => [c.name, c.idCategory]));
let created = 0;
for (const { category, ...product } of products) {
  try {
    await call(`/products/find/code?code=${encodeURIComponent(product.code)}`);
    continue; // ya existe
  } catch (error) {
    if (error.status !== 404) throw error;
  }
  if (!categories.has(category)) {
    categories.set(category, (await call('/categories/create', { name: category })).idCategory);
  }
  await call('/products/create', {
    ...product, idCategory: categories.get(category), firstDescount: 0, secondDescount: 0, thirdDescount: 0,
  });
  created++;
}
console.log(`Listo: ${created} productos nuevos, ${products.length - created} ya existían.`);
