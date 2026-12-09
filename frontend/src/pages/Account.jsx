import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router';
import * as api from '../api/clients';
import { validateLogin, validateRegister } from '../lib/validate';
import { useSession } from '../state/session';
import { useCart } from '../state/cart';

export const FIELDS = {
  firstName: { label: 'Nombre', autoComplete: 'given-name' },
  surname: { label: 'Apellido', autoComplete: 'family-name' },
  email: { label: 'Email', type: 'email', autoComplete: 'username', autoCapitalize: 'none', spellCheck: false },
  password: { label: 'Contraseña', type: 'password' },
  cellPhone: { label: 'Teléfono', type: 'tel', autoComplete: 'tel' },
  address: { label: 'Dirección', autoComplete: 'street-address' },
};

export default function Account({ mode }) {
  // key: cambiar entre ingresar y registrarse limpia el formulario.
  return <AccountForm key={mode} registering={mode === 'register'} />;
}

function AccountForm({ registering }) {
  const { client: current, signIn, notice } = useSession();
  const { cart, moveGuestCart } = useCart();
  const navigate = useNavigate();
  const { state } = useLocation();
  const [errors, setErrors] = useState({});
  const [failure, setFailure] = useState('');
  const [sending, setSending] = useState(false);
  const [show, setShow] = useState(false);
  const title = registering ? 'Crear cuenta' : 'Ingresar';
  const names = registering
    ? ['firstName', 'surname', 'email', 'password', 'cellPhone', 'address']
    : ['email', 'password'];

  useEffect(() => { document.title = `${title} | Bruno Negro`; }, [title]);

  async function submit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const data = Object.fromEntries(new FormData(form));
    Object.keys(data).forEach((k) => { if (k !== 'password') data[k] = data[k].trim(); });
    const found = registering ? validateRegister(data) : validateLogin(data);
    setErrors(found);
    setFailure('');
    const first = names.find((n) => found[n]);
    if (first) {
      form.elements[first].focus();
      return;
    }
    setSending(true);
    try {
      const client = registering ? await api.register(data) : await api.login(data.email, data.password);
      signIn(client);
      // Los productos del carrito de invitado pasan al de la cuenta antes de seguir.
      let notice;
      const { moved, failed } = await moveGuestCart(client);
      if (failed) notice = 'Ingresaste, pero no pudimos pasar algunos productos de tu carrito. Quedan en el carrito de invitado.';
      else if (moved) notice = 'Pasamos los productos de tu carrito a tu cuenta.';
      navigate(state?.from || '/', { replace: true, state: { notice } });
    } catch (error) {
      if (error.field) {
        setErrors({ [error.field]: error.message });
        form.elements[error.field].focus();
      } else {
        setFailure(error.message);
      }
      setSending(false);
    }
  }

  return (
    <div className="page narrow">
      <h1>{title}</h1>
      {notice && <p className="warning" role="alert">{notice}</p>}
      {!current && cart?.productList.length > 0 && <p>Los productos de tu carrito pasan a tu cuenta al ingresar.</p>}
      {registering && <p className="warning">Es una demostración: usá datos inventados y una contraseña que no uses en otro lado.</p>}
      <form onSubmit={submit} noValidate>
        {names.map((name) => {
          const { label, type = 'text', ...props } = FIELDS[name];
          const isPassword = name === 'password';
          return (
            <div className="field" key={name}>
              <label htmlFor={name}>{label}</label>
              <input
                {...props} id={name} name={name} required
                type={isPassword && show ? 'text' : type}
                autoComplete={isPassword ? (registering ? 'new-password' : 'current-password') : props.autoComplete}
                aria-invalid={errors[name] ? 'true' : undefined}
                aria-describedby={errors[name] ? `${name}-error` : undefined}
                onChange={() => errors[name] && setErrors({ ...errors, [name]: undefined })}
              />
              {isPassword && (
                <button type="button" className="link" aria-pressed={show} onClick={() => setShow(!show)}>
                  Mostrar contraseña
                </button>
              )}
              {errors[name] && <p className="error" id={`${name}-error`}>{errors[name]}</p>}
            </div>
          );
        })}
        <p className="error" role="alert">{failure}</p>
        <button type="submit" className="button wide" disabled={sending}>
          {sending ? 'Enviando…' : title}
        </button>
      </form>
      <p>
        {registering ? '¿Ya tenés cuenta? ' : '¿No tenés cuenta? '}
        <Link to={registering ? '/ingresar' : '/registro'} state={state} replace>
          {registering ? 'Ingresar' : 'Crear cuenta'}
        </Link>
      </p>
    </div>
  );
}
