// El backend también valida (400); esto avisa antes de enviar y señala el campo.
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const EMAIL_ERROR = 'Escribí un email válido, por ejemplo nombre@correo.com.';

// El ingreso es único: con @ es el email de un cliente (se valida como tal), sin @ es el usuario del administrador.
export function validateLogin({ identifier = '', password = '' }) {
  const errors = {};
  const id = identifier.trim();
  if (!id) errors.identifier = 'Escribí tu email o usuario.';
  else if (id.includes('@') && !EMAIL.test(id)) errors.identifier = EMAIL_ERROR;
  if (!password) errors.password = 'Escribí tu contraseña.';
  return errors;
}

export function validateRegister(data) {
  const errors = {};
  if (!EMAIL.test((data.email || '').trim())) errors.email = EMAIL_ERROR;
  if ((data.password || '').length < 8) errors.password = 'Usá al menos 8 caracteres.';
  if (!data.firstName?.trim()) errors.firstName = 'Escribí tu nombre.';
  if (!data.surname?.trim()) errors.surname = 'Escribí tu apellido.';
  if (!/^\+?[\d\s()-]{6,20}$/.test(data.cellPhone?.trim() || '')) errors.cellPhone = 'Escribí un teléfono, solo números.';
  if (!data.address?.trim()) errors.address = 'Escribí tu dirección.';
  return errors;
}

// Datos de contacto del checkout: los mismos que el registro, sin la contraseña.
export function validateBuyer(data) {
  const errors = {};
  if (!data.firstName?.trim()) errors.firstName = 'Escribí tu nombre.';
  if (!data.surname?.trim()) errors.surname = 'Escribí tu apellido.';
  if (!EMAIL.test(data.email?.trim() || '')) errors.email = EMAIL_ERROR;
  if (!/^\+?[\d\s()-]{6,20}$/.test(data.cellPhone?.trim() || '')) errors.cellPhone = 'Escribí un teléfono, solo números.';
  if (!data.address?.trim()) errors.address = 'Escribí tu dirección.';
  return errors;
}

// Acepta coma o punto decimal; devuelve NaN si no es un número.
export const toNumber = (text) => (String(text).trim() === '' ? NaN : Number(String(text).trim().replace(',', '.')));

export function validateProduct(values, otherCodes = []) {
  const errors = {};
  const code = values.code.trim();
  if (!code) errors.code = 'Escribí el código del producto.';
  else if (otherCodes.includes(code.toLowerCase())) errors.code = 'Ya hay otro producto con ese código.';
  if (!values.productName.trim()) errors.productName = 'Escribí el nombre del producto.';
  if (!values.idCategory) errors.idCategory = 'Elegí una categoría.';
  const price = toNumber(values.unitPrice);
  if (!(price > 0)) errors.unitPrice = 'Escribí un precio mayor a cero, por ejemplo 1250,50.';
  ['firstDescount', 'secondDescount', 'thirdDescount'].forEach((name) => {
    const d = values[name].trim() === '' ? 0 : toNumber(values[name]);
    if (!(d >= 0 && d <= 100)) errors[name] = 'Escribí un porcentaje entre 0 y 100.';
  });
  return errors;
}

export function validateBulkPrice(target, percentage) {
  const errors = {};
  if (!target) errors.target = 'Elegí una categoría o una marca.';
  const p = toNumber(percentage);
  if (!(Number.isFinite(p) && p !== 0 && p > -100)) errors.percentage = 'Escribí un porcentaje distinto de 0 y mayor que -100.';
  return errors;
}

// Un descuento vacío no se toca; 0 lo quita.
export function validateBulkDiscounts(target, values) {
  const errors = {};
  if (!target) errors.target = 'Elegí una categoría o una marca.';
  const filled = Object.entries(values).filter(([, text]) => text.trim() !== '');
  if (filled.length === 0) errors.discounts = 'Cargá al menos un descuento.';
  filled.forEach(([name, text]) => {
    const d = toNumber(text);
    if (!(d >= 0 && d <= 100)) errors[name] = 'Escribí un porcentaje entre 0 y 100.';
  });
  return errors;
}

export const validateCategory =(name = '', otherNames = []) => {
  if (!name.trim()) return 'Escribí el nombre de la categoría.';
  if (otherNames.includes(name.trim().toLowerCase())) return 'Ya existe una categoría con ese nombre.';
  return '';
};

export const MAX_IMAGE_BYTES = 5 * 1024 * 1024;

// El backend vuelve a revisar el contenido; esto solo evita subir un archivo que seguro se rechaza.
export function validateImageFile(file) {
  if (!/^image\/(png|jpeg|gif|webp)$/.test(file.type)) return 'Elegí una imagen PNG, JPG, GIF o WEBP.';
  if (file.size > MAX_IMAGE_BYTES) return 'La imagen pesa más de 5 MB. Elegí una más liviana.';
  return '';
}
