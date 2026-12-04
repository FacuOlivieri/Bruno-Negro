import { useEffect, useState } from 'react';
import { Navigate, useLocation } from 'react-router';
import * as api from '../api/clients';
import { Loading } from '../components/ui';
import { validateRegister } from '../lib/validate';
import { useSession } from '../state/session';
import { FIELDS } from './Account';

const NAMES = ['firstName', 'surname', 'email', 'password', 'cellPhone', 'address'];

export default function MyAccount() {
  const { client } = useSession();
  const { pathname } = useLocation();
  // Una sesión guardada antes de que existiera el token no sirve: sin token el 403 no cierra la sesión.
  if (!client?.token) return <Navigate to="/ingresar" replace state={{ from: pathname }} />;
  return <Profile client={client} />;
}

function Profile({ client }) {
  const { signIn } = useSession();
  // null mientras carga; si el pedido falla se usa lo que hay en la sesión para no dejar la pantalla vacía.
  const [profile, setProfile] = useState(null);
  const [errors, setErrors] = useState({});
  const [failure, setFailure] = useState('');
  const [saved, setSaved] = useState(false);
  const [sending, setSending] = useState(false);
  const [show, setShow] = useState(false);

  useEffect(() => { document.title = 'Mi cuenta | Bruno Negro'; }, []);
  useEffect(() => {
    api.fetchMe(client.idClient).then(setProfile, () => setProfile(client));
  }, [client.idClient]);

  async function submit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const data = Object.fromEntries(new FormData(form));
    Object.keys(data).forEach((k) => { if (k !== 'password') data[k] = data[k].trim(); });
    const found = validateRegister(data);
    // La contraseña es opcional: vacía el backend mantiene la actual; con texto se exigen 8 caracteres.
    if (!data.password) delete found.password;
    setErrors(found);
    setFailure('');
    setSaved(false);
    const first = NAMES.find((n) => found[n]);
    if (first) {
      form.elements[first].focus();
      return;
    }
    setSending(true);
    try {
      const updated = await api.updateMe(client.idClient, data);
      // El update no devuelve token nuevo: se conserva el de la sesión.
      signIn({ ...client, ...updated });
      setProfile({ ...client, ...updated });
      form.elements.password.value = '';
      setSaved(true);
    } catch (error) {
      if (error.field) {
        setErrors({ [error.field]: error.message });
        form.elements[error.field].focus();
      } else {
        setFailure(error.message);
      }
    }
    setSending(false);
  }

  if (!profile) return <div className="page narrow"><Loading text="Cargando tu cuenta…" /></div>;

  return (
    <div className="page narrow">
      <h1>Mi cuenta</h1>
      <form onSubmit={submit} noValidate>
        {NAMES.map((name) => {
          const { label, type = 'text', ...props } = FIELDS[name];
          const isPassword = name === 'password';
          return (
            <div className="field" key={name}>
              <label htmlFor={name}>{isPassword ? 'Contraseña nueva (opcional)' : label}</label>
              <input
                {...props} id={name} name={name} required={!isPassword}
                type={isPassword && show ? 'text' : type}
                defaultValue={isPassword ? '' : profile[name] ?? ''}
                autoComplete={isPassword ? 'new-password' : props.autoComplete}
                aria-invalid={errors[name] ? 'true' : undefined}
                aria-describedby={errors[name] ? `${name}-error` : undefined}
                onChange={() => errors[name] && setErrors({ ...errors, [name]: undefined })}
              />
              {isPassword && (
                <button type="button" className="link" aria-pressed={show} onClick={() => setShow(!show)}>
                  Mostrar contraseña
                </button>
              )}
              {errors[name] && <p className="error" id={`${name}-error`} role="alert">{errors[name]}</p>}
            </div>
          );
        })}
        <p className="error" role="alert">{failure}</p>
        <p className="ok" role="status">{saved ? 'Guardamos tus datos.' : ''}</p>
        <button type="submit" className="button wide" disabled={sending}>
          {sending ? 'Guardando…' : 'Guardar cambios'}
        </button>
      </form>
    </div>
  );
}
