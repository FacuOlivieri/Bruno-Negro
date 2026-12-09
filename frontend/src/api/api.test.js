import { afterEach, describe, expect, test, vi } from 'vitest';
import { request } from './http';
import { adminLogin } from './admin';
import { adminSignIn, adminSignOut, getAdminNotice, isAdminSignedIn } from '../state/admin';
import { addToCart, changeQuantity, findCart, getOrCreateCart } from './carts';
import { clientSignIn, clientSignOut, getClient, getClientNotice } from '../state/session';
import { fetchMe, login, register, updateMe } from './clients';
import { listSales } from './sales';
import { createCategory, createProduct, deleteCategory, deleteProduct, updateProduct, uploadImage } from './products';

// Solo se reemplaza fetch (la red); el resto es código real.
function fakeNetwork(...replies) {
  const calls = [];
  vi.stubGlobal('fetch', vi.fn(async (url, options = {}) => {
    calls.push(`${options.method || 'GET'} ${url}`);
    const [status, body] = replies.shift();
    return new Response(body === undefined ? null : JSON.stringify(body), { status });
  }));
  return calls;
}
const cart = (over) => ({ idCart: 7, idUser: 1, productList: [], total: 0, ...over });
afterEach(() => {
  vi.unstubAllGlobals();
  adminSignOut();
  clientSignOut();
});

describe('request', () => {
  test('reads the error message from either field the services use', async () => {
    fakeNetwork([404, { mensaje: 'No está' }]);
    await expect(request('/x')).rejects.toMatchObject({ status: 404, message: 'No está' });
  });
  test('reports a network failure as status 0', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => { throw new TypeError('offline'); }));
    await expect(request('/x')).rejects.toMatchObject({ status: 0 });
  });
  test('accepts an empty 204 response', async () => {
    fakeNetwork([204]);
    await expect(request('/x', { method: 'DELETE' })).resolves.toBeNull();
  });
});

describe('carts', () => {
  const noCart = { message: 'No existe carrito para el usuario 1' };
  test('does not mistake another 404 (a missing product) for a missing cart', async () => {
    const calls = fakeNetwork([404, { message: 'No se encontro el producto 3' }]);
    await expect(getOrCreateCart(1)).rejects.toMatchObject({ status: 404 });
    expect(calls).toHaveLength(1);
  });
  test('creates a cart only when the client has none', async () => {
    const calls = fakeNetwork([404, noCart], [201, cart()]);
    expect((await getOrCreateCart(1)).idCart).toBe(7);
    expect(calls).toEqual([
      'GET /gw/cart-service/api/carts/find/user?idUser=1',
      'POST /gw/cart-service/api/carts/create',
    ]);
  });
  test('creates one cart when asked twice at the same time', async () => {
    const calls = fakeNetwork([404, noCart], [201, cart()]);
    await Promise.all([getOrCreateCart(1), getOrCreateCart(1)]);
    expect(calls).toHaveLength(2);
  });
  test('reports a client without a cart as null, without creating one', async () => {
    const calls = fakeNetwork([404, noCart]);
    await expect(findCart(1)).resolves.toBeNull();
    expect(calls).toHaveLength(1);
  });
  test('treats the fallback cart (idCart 0) as a failure', async () => {
    fakeNetwork([200, cart({ idCart: 0 })]);
    await expect(addToCart(7, 2, 1)).rejects.toThrow('No pudimos');
  });
  test('raises a quantity by adding the difference', async () => {
    const calls = fakeNetwork([200, cart()]);
    await changeQuantity(7, { idProduct: 2, productQuantity: 3 }, 5);
    expect(calls).toEqual(['PUT /gw/cart-service/api/carts/add/7']);
    expect(JSON.parse(fetch.mock.calls[0][1].body)).toEqual({ idProduct: 2, quantity: 2 });
  });
  test('lowers a quantity by removing and adding again', async () => {
    const calls = fakeNetwork([200, cart()], [200, cart()]);
    await changeQuantity(7, { idProduct: 2, productQuantity: 5 }, 3);
    expect(calls).toEqual([
      'DELETE /gw/cart-service/api/carts/delete/7/product/2',
      'PUT /gw/cart-service/api/carts/add/7',
    ]);
  });
  test('says the item was removed when the second step fails', async () => {
    fakeNetwork([200, cart()], [500, {}]);
    await expect(changeQuantity(7, { idProduct: 2, productQuantity: 5 }, 3))
      .rejects.toMatchObject({ removed: { idProduct: 2, quantity: 3 } });
  });
  test('does nothing for the same or an invalid quantity', async () => {
    const calls = fakeNetwork();
    for (const q of [3, 0, -1, 1.5, NaN]) await changeQuantity(7, { idProduct: 2, productQuantity: 3 }, q);
    expect(calls).toEqual([]);
  });
});

describe('clients', () => {
  test('shows the backend message when the credentials are wrong', async () => {
    fakeNetwork([401, { message: 'Email o contraseña incorrectos.' }]);
    await expect(login('a@b.com', 'x')).rejects.toMatchObject({ status: 401, message: 'Email o contraseña incorrectos.' });
  });
  test('returns the client without the token, with a single call', async () => {
    const calls = fakeNetwork([200, { client: { idClient: 1 }, token: 'jwt' }]);
    await expect(login('a@b.com', 'x')).resolves.toEqual({ idClient: 1 });
    expect(calls).toEqual(['POST /gw/client-service/api/clients/loginRequest']);
  });
  test('marks the email field when the backend says it already exists', async () => {
    const calls = fakeNetwork([409, { message: 'Ya hay una cuenta con ese email.' }]);
    await expect(register({ email: 'a@b.com' })).rejects.toMatchObject({ status: 409, field: 'email' });
    expect(calls).toHaveLength(1);
  });
  test('registers a new client and logs in to get the cookie', async () => {
    const calls = fakeNetwork([201, { idClient: 2 }], [200, { client: { idClient: 2 }, token: 'jwt' }]);
    await expect(register({ email: 'a+b@c.com', password: '1234' })).resolves.toEqual({ idClient: 2 });
    expect(calls).toEqual([
      'POST /gw/client-service/api/clients/create',
      'POST /gw/client-service/api/clients/loginRequest',
    ]);
  });
  test('does not mark a field when the server is down', async () => {
    fakeNetwork([503, {}]);
    const error = await register({ email: 'a@b.com' }).catch((e) => e);
    expect(error.status).toBe(503);
    expect(error.field).toBeUndefined();
  });
});

// El JWT va en una cookie HttpOnly: el front solo manda el header que el gateway exige para usarla.
const csrfOnly = (i = 0) => {
  const { headers } = fetch.mock.calls[i][1];
  expect(headers['X-Requested-With']).toBe('XMLHttpRequest');
  expect(headers.Authorization).toBeUndefined();
};

describe('client account', () => {
  const me = { idClient: 1, firstName: 'Ana' };
  const logout = 'DELETE /gw/client-service/api/clients/logout';

  test('fetchMe reads the profile with the CSRF header', async () => {
    clientSignIn({ idClient: 1 });
    const calls = fakeNetwork([200, me]);
    await expect(fetchMe(1)).resolves.toEqual(me);
    expect(calls).toEqual(['GET /gw/client-service/api/clients/find/1']);
    csrfOnly();
  });
  test('updateMe sends the body with the CSRF header', async () => {
    clientSignIn({ idClient: 1 });
    const calls = fakeNetwork([200, me]);
    await expect(updateMe(1, { firstName: 'Ana', password: '' })).resolves.toEqual(me);
    expect(calls).toEqual(['PUT /gw/client-service/api/clients/update/1']);
    csrfOnly();
    expect(JSON.parse(fetch.mock.calls[0][1].body)).toEqual({ firstName: 'Ana', password: '' });
  });
  test('updateMe marks the email field on a 409', async () => {
    clientSignIn({ idClient: 1 });
    fakeNetwork([409, { message: 'Ya hay una cuenta con ese email.' }]);
    await expect(updateMe(1, {})).rejects.toMatchObject({ status: 409, field: 'email' });
    expect(getClient()).toEqual({ idClient: 1 });
  });
  test('a 401 clears the client session, expires the cookie and says it expired', async () => {
    clientSignIn({ idClient: 1 });
    const calls = fakeNetwork([401, {}], [204]);
    await expect(fetchMe(1)).rejects.toMatchObject({ status: 401 });
    expect(getClient()).toBeNull();
    expect(getClientNotice()).toBe('Tu sesión venció, ingresá de nuevo.');
    expect(calls[1]).toBe(logout);
  });
  test('a 403 clears the client session and says the account is not theirs', async () => {
    clientSignIn({ idClient: 1 });
    const calls = fakeNetwork([403, {}], [204]);
    await expect(updateMe(2, {})).rejects.toMatchObject({ status: 403 });
    expect(getClient()).toBeNull();
    expect(getClientNotice()).toBe('Esa cuenta no es tuya.');
    expect(calls[1]).toBe(logout);
  });
  test('a 401 from a public route keeps the session', async () => {
    clientSignIn({ idClient: 1 });
    const calls = fakeNetwork([401, {}]);
    await expect(request('/product-service/api/products/find/all')).rejects.toMatchObject({ status: 401 });
    expect(calls).toHaveLength(1);
    expect(getClient()).toEqual({ idClient: 1 });
  });
  test('a 401 on the account leaves the admin signed in', async () => {
    clientSignIn({ idClient: 1 });
    adminSignIn();
    fakeNetwork([401, {}], [204]);
    await expect(fetchMe(1)).rejects.toMatchObject({ status: 401 });
    expect(isAdminSignedIn()).toBe(true);
  });
});

describe('admin products', () => {
  test('writes through the product-service routes with the request body', async () => {
    const calls = fakeNetwork([201, { idProduct: 9 }], [200, {}], [204], [201, {}], [204]);
    await createProduct({ code: 'A' });
    await updateProduct(9, { code: 'B' });
    await deleteProduct(9);
    await createCategory('Cables');
    await deleteCategory(4);
    expect(calls).toEqual([
      'POST /gw/product-service/api/products/create',
      'PUT /gw/product-service/api/products/update/9',
      'DELETE /gw/product-service/api/products/delete/9',
      'POST /gw/product-service/api/categories/create',
      'DELETE /gw/product-service/api/categories/delete/4',
    ]);
    expect(JSON.parse(fetch.mock.calls[3][1].body)).toEqual({ name: 'Cables' });
  });
});

describe('uploadImage', () => {
  test('sends the file as multipart and returns the public address', async () => {
    const calls = fakeNetwork([201, { fileName: 'abc.png' }]);
    const url = await uploadImage(new File(['x'], 'foto.png', { type: 'image/png' }));
    expect(calls).toEqual(['POST /gw/product-service/api/products/images']);
    expect(url).toBe('/gw/product-service/api/products/images/abc.png');
    const [, options] = fetch.mock.calls[0];
    expect(options.body).toBeInstanceOf(FormData);
    expect(options.body.get('file').name).toBe('foto.png');
    // Sin Content-Type propio: el navegador agrega el separador del multipart.
    expect(options.headers).toEqual({ 'X-Requested-With': 'XMLHttpRequest' });
  });
  test('shows the backend message when the file is rejected', async () => {
    fakeNetwork([400, { mensaje: 'El archivo no es una imagen valida' }]);
    await expect(uploadImage(new File(['x'], 'a.png'))).rejects.toMatchObject({ status: 400, message: 'El archivo no es una imagen valida' });
  });
});

describe('admin session', () => {
  const logout = 'DELETE /gw/auth-service/auth/logout';

  test('writes to product-service carry the CSRF header, including the image upload', async () => {
    adminSignIn();
    fakeNetwork([201, {}], [200, {}], [204], [201, { fileName: 'a.png' }]);
    await createProduct({ code: 'A' });
    await updateProduct(9, { code: 'B' });
    await deleteProduct(9);
    await uploadImage(new File(['x'], 'a.png'));
    for (let i = 0; i < 4; i++) csrfOnly(i);
  });
  test('a 401 without a session does not call logout', async () => {
    const calls = fakeNetwork([401, {}]);
    await expect(createProduct({ code: 'A' })).rejects.toMatchObject({ status: 401 });
    expect(calls).toHaveLength(1);
  });
  test('a 401 signs out, expires the cookie and says the session expired', async () => {
    adminSignIn();
    const calls = fakeNetwork([401, { message: 'Unauthorized' }], [204]);
    await expect(deleteProduct(9)).rejects.toMatchObject({ status: 401 });
    expect(isAdminSignedIn()).toBe(false);
    expect(getAdminNotice()).toBe('Tu sesión venció, ingresá de nuevo.');
    expect(calls[1]).toBe(logout);
  });
  test('a 403 signs out and says the user is not an administrator', async () => {
    adminSignIn();
    const calls = fakeNetwork([403, {}], [204]);
    await expect(createCategory('Cables')).rejects.toMatchObject({ status: 403 });
    expect(isAdminSignedIn()).toBe(false);
    expect(getAdminNotice()).toBe('Ese usuario no tiene permiso de administrador.');
    expect(calls[1]).toBe(logout);
  });
  test('a 401 from another service leaves the admin signed in', async () => {
    adminSignIn();
    fakeNetwork([401, {}]);
    await expect(login('a@b.com', 'x')).rejects.toMatchObject({ status: 401 });
    expect(isAdminSignedIn()).toBe(true);
  });
  test('a 401 reading sales signs out the admin and leaves the client signed in', async () => {
    adminSignIn();
    clientSignIn({ idClient: 1 });
    const calls = fakeNetwork([401, {}], [204]);
    await expect(listSales()).rejects.toMatchObject({ status: 401 });
    expect(calls).toEqual(['GET /gw/sale-service/api/sales/find/all', logout]);
    expect(isAdminSignedIn()).toBe(false);
    expect(getAdminNotice()).toBe('Tu sesión venció, ingresá de nuevo.');
    expect(getClient()).toEqual({ idClient: 1 });
  });
  test('a 403 reading sales says the user is not an administrator', async () => {
    adminSignIn();
    fakeNetwork([403, {}], [204]);
    await expect(listSales()).rejects.toMatchObject({ status: 403 });
    expect(getAdminNotice()).toBe('Ese usuario no tiene permiso de administrador.');
  });
  test('a 401 reading sales without an admin session does not sign out the client', async () => {
    clientSignIn({ idClient: 1 });
    const calls = fakeNetwork([401, {}]);
    await expect(listSales()).rejects.toMatchObject({ status: 401 });
    expect(calls).toHaveLength(1);
    expect(getClient()).toEqual({ idClient: 1 });
  });
  test('signing in again removes the notice', () => {
    adminSignOut('Tu sesión venció, ingresá de nuevo.');
    adminSignIn();
    expect(getAdminNotice()).toBe('');
  });
  test('admin login does not hand the token to the caller', async () => {
    const calls = fakeNetwork([200, { username: 'admin', msg: 'ok', token: 'jwt-new' }]);
    await expect(adminLogin('admin', 'x')).resolves.toBeUndefined();
    expect(calls).toEqual(['POST /gw/auth-service/auth/login']);
    csrfOnly();
  });
  test('admin login shows a clear message for wrong credentials', async () => {
    fakeNetwork([401, { status: 401, message: 'Bad credentials', error: 'Unauthorized' }]);
    await expect(adminLogin('admin', 'x')).rejects.toMatchObject({ status: 401, message: 'Usuario o contraseña incorrectos.' });
    expect(isAdminSignedIn()).toBe(false);
  });
});
