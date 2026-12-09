import { useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router';
import { adminLogin } from '../../api/admin';
import { adminSignIn, useAdmin } from '../../state/admin';

const FIELDS = {
  username: { label: 'Usuario', autoComplete: 'username', autoCapitalize: 'none', spellCheck: false },
  password: { label: 'Contraseña', type: 'password', autoComplete: 'current-password' },
};
const MISSING = { username: 'Escribí tu usuario.', password: 'Escribí tu contraseña.' };

export default function Login() {
  const { notice } = useAdmin();
  const navigate = useNavigate();
  const { state } = useLocation();
  const [errors, setErrors] = useState({});
  const [failure, setFailure] = useState('');
  const [sending, setSending] = useState(false);
  const [show, setShow] = useState(false);

  useEffect(() => { document.title = 'Ingresar | Administración | Bruno Negro'; }, []);

  async function submit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const data = Object.fromEntries(new FormData(form));
    data.username = data.username.trim();
    const found = Object.fromEntries(Object.keys(FIELDS).filter((n) => !data[n]).map((n) => [n, MISSING[n]]));
    setErrors(found);
    setFailure('');
    const first = Object.keys(FIELDS).find((n) => found[n]);
    if (first) {
      form.elements[first].focus();
      return;
    }
    setSending(true);
    try {
      await adminLogin(data.username, data.password);
      adminSignIn();
      navigate(state?.from || '/admin', { replace: true });
    } catch (error) {
      setFailure(error.message);
      setSending(false);
    }
  }

  return (
    <div className="page narrow">
      <h1>Ingresar</h1>
      <p>Acceso solo para administradores.</p>
      {notice && <p className="warning" role="alert">{notice}</p>}
      <form onSubmit={submit} noValidate>
        {Object.entries(FIELDS).map(([name, { label, type = 'text', ...props }]) => {
          const isPassword = name === 'password';
          return (
            <div className="field" key={name}>
              <label htmlFor={name}>{label}</label>
              <input
                {...props} id={name} name={name} required
                type={isPassword && show ? 'text' : type}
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
          {sending ? 'Enviando…' : 'Ingresar'}
        </button>
      </form>
    </div>
  );
}
