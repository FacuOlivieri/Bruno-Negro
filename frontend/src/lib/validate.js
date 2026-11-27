// El backend no valida nada: esto es lo único que frena datos vacíos (y se puede saltear).
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function validateLogin({ email = '', password = '' }) {
  const errors = {};
  if (!EMAIL.test(email.trim())) errors.email = 'Escribí un email válido, por ejemplo nombre@correo.com.';
  if (!password) errors.password = 'Escribí tu contraseña.';
  return errors;
}

export function validateRegister(data) {
  const errors = validateLogin(data);
  if ((data.password || '').length < 8) errors.password = 'Usá al menos 8 caracteres.';
  if (!data.firstName?.trim()) errors.firstName = 'Escribí tu nombre.';
  if (!data.surname?.trim()) errors.surname = 'Escribí tu apellido.';
  if (!/^\+?[\d\s()-]{6,20}$/.test(data.cellPhone?.trim() || '')) errors.cellPhone = 'Escribí un teléfono, solo números.';
  if (!data.address?.trim()) errors.address = 'Escribí tu dirección.';
  return errors;
}
