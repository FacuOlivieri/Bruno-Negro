import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { createProduct, updateProduct, uploadImage } from '../../api/products';
import { Loading, Message, ProductPhoto } from '../../components/ui';
import { titleCase } from '../../lib/catalog';
import { finalPrice, money, round2 } from '../../lib/price';
import { toNumber, validateImageFile, validateProduct } from '../../lib/validate';
import { useCatalog } from '../../state/catalog';

const EMPTY = {
  code: '', productName: '', brand: '', description: '', unitPrice: '', idCategory: '', imageUrl: '',
  firstDescount: '', secondDescount: '', thirdDescount: '',
};
const DISCOUNTS = [['firstDescount', 'Primer descuento'], ['secondDescount', 'Segundo descuento'], ['thirdDescount', 'Tercer descuento']];
const text = (v) => (v == null ? '' : String(v));

const fromProduct = (p) => ({
  code: text(p.code), productName: text(p.productName), brand: text(p.brand), description: text(p.description),
  unitPrice: text(p.unitPrice).replace('.', ','), idCategory: text(p.category?.idCategory), imageUrl: text(p.imageUrl),
  firstDescount: p.firstDescount ? text(p.firstDescount) : '',
  secondDescount: p.secondDescount ? text(p.secondDescount) : '',
  thirdDescount: p.thirdDescount ? text(p.thirdDescount) : '',
});

const percent = (v) => (v.trim() === '' ? 0 : toNumber(v));

export default function ProductForm() {
  const { id } = useParams();
  const { status, products, categories, reload } = useCatalog();
  const editing = id !== undefined;
  const product = editing ? products.find((p) => String(p.idProduct) === id) : null;

  if (status === 'loading' && products.length === 0) return <Loading text="Cargando…" />;
  if (status === 'error') {
    return (
      <Message title="No pudimos cargar el catálogo" alert>
        <button type="button" className="button" onClick={reload}>Reintentar</button>
      </Message>
    );
  }
  if (editing && !product) {
    return (
      <Message title="Ese producto no existe">
        <Link className="button" to="/admin">Volver a productos</Link>
      </Message>
    );
  }
  // key: al pasar de un producto a otro se vuelve a empezar con sus datos.
  return <Form key={id ?? 'nuevo'} product={product} products={products} categories={categories} reload={reload} />;
}

function Form({ product, products, categories, reload }) {
  const navigate = useNavigate();
  const [values, setValues] = useState(product ? fromProduct(product) : EMPTY);
  const [errors, setErrors] = useState({});
  const [failure, setFailure] = useState('');
  const [sending, setSending] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [imageError, setImageError] = useState('');
  const title = product ? 'Editar producto' : 'Nuevo producto';

  useEffect(() => { document.title = `${title} | Administración | Bruno Negro`; }, [title]);

  const set = (name) => (e) => {
    setValues({ ...values, [name]: e.target.value });
    if (errors[name]) setErrors({ ...errors, [name]: undefined });
  };

  async function pickImage(event) {
    const input = event.target;
    const file = input.files[0];
    if (!file) return;
    const problem = validateImageFile(file);
    setImageError(problem);
    if (!problem) {
      setUploading(true);
      try {
        const imageUrl = await uploadImage(file);
        setValues((v) => ({ ...v, imageUrl }));
      } catch (error) {
        setImageError(error.message);
      }
      setUploading(false);
    }
    input.value = ''; // permite volver a elegir el mismo archivo
  }

  async function submit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const others = products.filter((p) => p.idProduct !== product?.idProduct).map((p) => p.code.trim().toLowerCase());
    const found = validateProduct(values, others);
    setErrors(found);
    setFailure('');
    const first = Object.keys(EMPTY).find((n) => found[n]);
    if (first) {
      form.elements[first].focus();
      return;
    }
    const body = {
      code: values.code.trim(), productName: values.productName.trim(), brand: values.brand.trim(),
      description: values.description.trim(), imageUrl: values.imageUrl.trim(),
      unitPrice: toNumber(values.unitPrice), idCategory: Number(values.idCategory),
      firstDescount: percent(values.firstDescount), secondDescount: percent(values.secondDescount),
      thirdDescount: percent(values.thirdDescount),
    };
    setSending(true);
    try {
      if (product) await updateProduct(product.idProduct, body);
      else await createProduct(body);
      await reload();
      navigate('/admin', { state: { notice: product ? 'Guardamos los cambios.' : 'Agregamos el producto al catálogo.' } });
    } catch (error) {
      setFailure(error.message);
      setSending(false);
    }
  }

  const price = toNumber(values.unitPrice);
  const preview = price > 0 && DISCOUNTS.every(([n]) => { const d = percent(values[n]); return d >= 0 && d <= 100; })
    ? finalPrice({
      // El backend guarda el precio con dos decimales: la vista previa parte de ese mismo valor.
      unitPrice: round2(price), firstDescount: percent(values.firstDescount),
      secondDescount: percent(values.secondDescount), thirdDescount: percent(values.thirdDescount),
    })
    : null;

  const field = (name, label, props = {}) => (
    <div className="field" key={name}>
      <label htmlFor={name}>{label}</label>
      <input
        id={name} name={name} value={values[name]} onChange={set(name)} spellCheck="false" autoComplete="off"
        aria-invalid={errors[name] ? 'true' : undefined} aria-describedby={errors[name] ? `${name}-error` : undefined}
        {...props}
      />
      {errors[name] && <p className="error" id={`${name}-error`}>{errors[name]}</p>}
    </div>
  );

  return (
    <div className="page">
      <p><Link to="/admin">← Productos</Link></p>
      <div className="chapter" style={{ '--chapter': 'var(--blue)' }}><h1>{title}</h1></div>
      <form className="admin-form" onSubmit={submit} noValidate>
        <div className="form-grid">
          {field('code', 'Código')}
          {field('productName', 'Nombre')}
          {field('brand', 'Marca (opcional)')}
          <div className="field">
            <label htmlFor="idCategory">Categoría</label>
            <select
              id="idCategory" name="idCategory" value={values.idCategory} onChange={set('idCategory')}
              aria-invalid={errors.idCategory ? 'true' : undefined} aria-describedby={errors.idCategory ? 'idCategory-error' : undefined}
            >
              <option value="">Elegí una categoría</option>
              {categories.map((c) => <option key={c.idCategory} value={c.idCategory}>{titleCase(c.name)}</option>)}
            </select>
            {errors.idCategory && <p className="error" id="idCategory-error">{errors.idCategory}</p>}
          </div>
          {field('unitPrice', 'Precio de lista (pesos)', { inputMode: 'decimal' })}
        </div>

        <fieldset>
          <legend>Descuentos en cadena (%)</legend>
          <p className="hint">Se aplican uno después del otro sobre el precio de lista. Dejá vacío para no aplicar.</p>
          <div className="form-grid three">
            {DISCOUNTS.map(([name, label]) => field(name, label, { inputMode: 'decimal' }))}
          </div>
          <p className="final-price" role="status">
            Precio final: <strong>{preview == null ? '—' : money(preview)}</strong>
          </p>
        </fieldset>

        <div className="field">
          <label htmlFor="description">Descripción (opcional)</label>
          <textarea id="description" name="description" rows="5" value={values.description} onChange={set('description')} />
        </div>

        <div className="image-row">
          <div className="field">
            <label htmlFor="image">Foto (opcional)</label>
            <input
              id="image" type="file" accept="image/png,image/jpeg,image/gif,image/webp"
              onChange={pickImage} disabled={uploading} aria-describedby="image-hint"
            />
            <p className="hint" id="image-hint">Elegí una imagen de tu computadora: PNG, JPG, GIF o WEBP, hasta 5 MB.</p>
            <p role="status">{uploading ? 'Subiendo la foto…' : ''}</p>
            {imageError && <p className="error" role="alert">{imageError}</p>}
            {values.imageUrl && !uploading && (
              <button type="button" className="link" onClick={() => setValues({ ...values, imageUrl: '' })}>Quitar la foto</button>
            )}
          </div>
          <div className="product-photo image-preview" aria-label="Vista previa de la foto">
            <ProductPhoto src={values.imageUrl.trim() || null} />
          </div>
        </div>

        <p className="error" role="alert">{failure}</p>
        <div className="form-actions">
          <button type="submit" className="button" disabled={sending || uploading}>{sending ? 'Guardando…' : 'Guardar'}</button>
          <Link className="button secondary" to="/admin">Cancelar</Link>
        </div>
      </form>
    </div>
  );
}
