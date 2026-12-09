import { describe, expect, test } from 'vitest';
import { finalPrice, money, round2 } from './price';
import { categoryColor, isByMeter, queryProducts, titleCase } from './catalog';
import { toNumber, validateCategory, validateImageFile, validateLogin, validateProduct, validateRegister } from './validate';

const product = (over) => ({
  idProduct: 1, code: 'A-1', productName: 'Térmica', brand: 'Sica', unitPrice: 100,
  category: { idCategory: 1, name: 'TÉRMICAS' }, firstDescount: 0, secondDescount: 0, thirdDescount: 0, ...over,
});

describe('finalPrice (same result as PricesHelper in cart-service)', () => {
  test('chains the three discounts', () => {
    expect(finalPrice(product({ unitPrice: 10000, firstDescount: 10, secondDescount: 5 }))).toBe(8550);
    expect(finalPrice(product({ unitPrice: 1000, firstDescount: 50, secondDescount: 50, thirdDescount: 50 }))).toBe(125);
  });
  test('ignores discounts outside (0, 100]', () => {
    expect(finalPrice(product({ firstDescount: -5, secondDescount: 150, thirdDescount: 0 }))).toBe(100);
  });
  test('rounds half up like BigDecimal', () => {
    expect(round2(1.005)).toBe(1.01);
    expect(round2(2.675)).toBe(2.68);
  });
  test('formats pesos for es-AR', () => {
    expect(money(8550.5).replace(/\s/g, ' ')).toBe('$ 8.550,50');
  });
});

describe('queryProducts', () => {
  const list = [
    product({ idProduct: 1, code: 'TER-1', productName: 'Llave térmica', unitPrice: 300 }),
    product({ idProduct: 2, code: 'CAB-1', productName: 'Cable rojo', brand: '', unitPrice: 100, category: { idCategory: 2, name: 'CABLES' } }),
    product({ idProduct: 3, code: 'FIC-1', productName: 'Ficha macho', brand: 'Richi', unitPrice: 200, category: { idCategory: 3, name: 'FICHAS' } }),
  ];
  const ids = (params) => queryProducts(list, params).items.map((p) => p.idProduct);

  test('searches name and code ignoring accents and case', () => {
    expect(ids({ q: 'TERMICA' })).toEqual([1]);
    expect(ids({ q: 'cab-1' })).toEqual([2]);
  });
  test('filters by category and brand', () => {
    expect(ids({ category: '3' })).toEqual([3]);
    expect(ids({ brand: 'Sica' })).toEqual([1]);
  });
  test('sorts by name by default and by final price on request', () => {
    expect(ids({})).toEqual([2, 3, 1]);
    expect(ids({ sort: 'precio-asc' })).toEqual([2, 3, 1]);
    expect(ids({ sort: 'precio-desc' })).toEqual([1, 3, 2]);
  });
  test('paginates 24 per page and clamps the page', () => {
    const many = Array.from({ length: 50 }, (_, i) => product({ idProduct: i }));
    expect(queryProducts(many, { page: 3 })).toMatchObject({ total: 50, pages: 3, page: 3 });
    expect(queryProducts(many, { page: 3 }).items).toHaveLength(2);
    expect(queryProducts(many, { page: 99 }).page).toBe(3);
    expect(queryProducts(many, { page: 'abc' }).page).toBe(1);
  });
});

describe('catalog helpers', () => {
  test('detects products sold by meter from the name', () => {
    expect(isByMeter('Cable unipolar rojo 2,5 mm² (por metro)')).toBe(true);
    expect(isByMeter('Cable unipolar rojo 2,5 mm² (rollo 100 m)')).toBe(false);
  });
  test('shows backend category names in sentence case', () => {
    expect(titleCase('TÉRMICAS')).toBe('Térmicas');
  });
  test('gives each category a stable color', () => {
    expect(categoryColor(1)).toBe(categoryColor(6));
    expect(categoryColor(1)).not.toBe(categoryColor(2));
  });
});

describe('validateLogin', () => {
  test('accepts a username without @ and a client email', () => {
    expect(validateLogin({ identifier: 'admin', password: 'x' })).toEqual({});
    expect(validateLogin({ identifier: ' ana@mail.com ', password: 'x' })).toEqual({});
  });
  test('requires the identifier and the password', () => {
    expect(Object.keys(validateLogin({ identifier: ' ', password: '' })).sort()).toEqual(['identifier', 'password']);
  });
  test('validates it as an email only when it has an @', () => {
    expect(validateLogin({ identifier: 'ana@', password: 'x' }).identifier).toMatch(/email válido/);
  });
});

describe('validateRegister', () => {
  const ok = { firstName: 'Ana', surname: 'Pérez', email: 'ana@mail.com', password: '12345678', cellPhone: '11 5555-5555', address: 'Calle 1' };
  test('accepts complete data', () => expect(validateRegister(ok)).toEqual({}));
  test('flags every bad field', () => {
    const errors = validateRegister({ ...ok, firstName: ' ', email: 'ana', password: '123', cellPhone: 'abc' });
    expect(Object.keys(errors).sort()).toEqual(['cellPhone', 'email', 'firstName', 'password']);
  });
});

describe('validateProduct', () => {
  const ok = {
    code: 'TER-1', productName: 'Llave térmica', brand: '', description: '', unitPrice: '1250,50',
    idCategory: '2', imageUrl: '/productos/a.jpg', firstDescount: '', secondDescount: '10', thirdDescount: '',
  };
  test('accepts complete data, with a decimal comma and empty discounts', () => {
    expect(validateProduct(ok)).toEqual({});
    expect(toNumber('1250,50')).toBe(1250.5);
  });
  test('flags every bad field', () => {
    const errors = validateProduct({ ...ok, code: ' ', productName: '', idCategory: '', unitPrice: '0', firstDescount: '120' });
    expect(Object.keys(errors).sort()).toEqual(['code', 'firstDescount', 'idCategory', 'productName', 'unitPrice']);
  });
  test('rejects a code another product already uses, ignoring case', () => {
    expect(validateProduct(ok, ['ter-1']).code).toMatch(/otro producto/);
  });
});

describe('validateCategory', () => {
  test('requires a name that is not taken', () => {
    expect(validateCategory(' ')).toMatch(/Escribí/);
    expect(validateCategory('Cables', ['cables'])).toMatch(/Ya existe/);
    expect(validateCategory('Cables', ['fichas'])).toBe('');
  });
});

describe('validateImageFile', () => {
  const file = (type, size = 1000) => ({ type, size });
  test('accepts the image types the backend stores', () => {
    ['image/png', 'image/jpeg', 'image/gif', 'image/webp'].forEach((t) => expect(validateImageFile(file(t))).toBe(''));
  });
  test('rejects other types and files over 5 MB', () => {
    expect(validateImageFile(file('application/pdf'))).toMatch(/PNG, JPG/);
    expect(validateImageFile(file('image/svg+xml'))).toMatch(/PNG, JPG/);
    expect(validateImageFile(file('image/png', 5 * 1024 * 1024 + 1))).toMatch(/5 MB/);
  });
});
