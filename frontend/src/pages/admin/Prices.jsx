import { useEffect, useState } from 'react';
import { updateBulkDiscounts, updateBulkPrices } from '../../api/products';
import ConfirmDialog from '../../components/ConfirmDialog';
import { Loading, Message } from '../../components/ui';
import { brandsOf, titleCase } from '../../lib/catalog';
import { applyPercentages, finalPrice, money } from '../../lib/price';
import { toNumber, validateBulkDiscounts, validateBulkPrice } from '../../lib/validate';
import { useCatalog } from '../../state/catalog';

const DISCOUNTS = [['firstDescount', 'Primer descuento'], ['secondDescount', 'Segundo descuento'], ['thirdDescount', 'Tercer descuento']];
const NO_DISCOUNTS = { firstDescount: '', secondDescount: '', thirdDescount: '' };

export default function Prices() {
  const { status, products, categories, reload } = useCatalog();
  const [selected, setSelected] = useState(''); // "c:<idCategory>" o "m:<marca>": así nunca van las dos
  const [percentage, setPercentage] = useState('');
  const [discounts, setDiscounts] = useState(NO_DISCOUNTS);
  const [errors, setErrors] = useState({});
  const [pending, setPending] = useState(null);
  const [busy, setBusy] = useState(false);
  const [failure, setFailure] = useState('');
  const [notice, setNotice] = useState('');

  useEffect(() => { document.title = 'Precios | Administración | Bruno Negro'; }, []);

  const brands = brandsOf(products);
  const key = selected.slice(2);
  const byBrand = selected.startsWith('m:');
  const matches = !selected
    ? []
    : products.filter((p) => (byBrand ? p.brand === key : String(p.category?.idCategory) === key));
  const target = byBrand ? { brand: key } : { idCategory: Number(key) };
  const name = byBrand
    ? `la marca ${key}`
    : `la categoría ${titleCase(categories.find((c) => String(c.idCategory) === key)?.name)}`;

  // Revisa el formulario y, si está bien, abre la confirmación con un producto de ejemplo.
  function review(event, found, change) {
    event.preventDefault();
    setNotice('');
    if (!found.target && matches.length === 0) found.target = 'No hay productos para cambiar.';
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    setFailure('');
    setPending(change());
  }

  function submitPrice(event) {
    review(event, validateBulkPrice(selected, percentage), () => {
      const value = toNumber(percentage);
      const sample = matches[0];
      return {
        title: value > 0 ? '¿Subir los precios?' : '¿Bajar los precios?',
        summary: `${value > 0 ? 'Sube' : 'Baja'} un ${Math.abs(value)}% el precio de lista.`,
        before: sample.unitPrice,
        after: applyPercentages(sample.unitPrice, [value]),
        sample,
        run: () => updateBulkPrices(target, value),
        clear: () => setPercentage(''),
      };
    });
  }

  function submitDiscounts(event) {
    review(event, validateBulkDiscounts(selected, discounts), () => {
      const filled = DISCOUNTS.filter(([field]) => discounts[field].trim() !== '');
      const body = Object.fromEntries(filled.map(([field]) => [field, toNumber(discounts[field])]));
      const sample = matches[0];
      return {
        title: '¿Cambiar los descuentos?',
        summary: `${filled.map(([field, label]) => `${label}: ${body[field]}%`).join(' · ')}. Los vacíos no se tocan.`,
        before: finalPrice(sample),
        after: finalPrice({ ...sample, ...body }),
        sample,
        run: () => updateBulkDiscounts(target, body),
        clear: () => setDiscounts(NO_DISCOUNTS),
      };
    });
  }

  async function apply() {
    setBusy(true);
    setFailure('');
    try {
      const count = await pending.run();
      await reload();
      pending.clear();
      setPending(null);
      setNotice(`Actualizamos ${count} ${count === 1 ? 'producto' : 'productos'}.`);
    } catch (error) {
      setFailure(error.message);
    }
    setBusy(false);
  }

  if (status === 'loading' && products.length === 0) return <Loading text="Cargando los productos…" />;
  if (status === 'error') {
    return (
      <Message title="No pudimos cargar los productos" alert>
        <button type="button" className="button" onClick={reload}>Reintentar</button>
      </Message>
    );
  }

  const field = (id, label, value, onChange) => (
    <div className="field" key={id}>
      <label htmlFor={id}>{label}</label>
      <input
        // El teclado decimal del celular no trae el signo menos: el porcentaje de precio usa el completo.
        id={id} value={value} inputMode={id === 'percentage' ? 'text' : 'decimal'} autoComplete="off"
        aria-invalid={errors[id] ? 'true' : undefined} aria-describedby={errors[id] ? `${id}-error` : undefined}
        onChange={(e) => { onChange(e.target.value); setErrors({}); }}
      />
      {errors[id] && <p className="error" id={`${id}-error`}>{errors[id]}</p>}
    </div>
  );

  return (
    <div className="page">
      <p className="notice" role="status">{notice}</p>
      <div className="chapter" style={{ '--chapter': 'var(--blue)' }}>
        <h1>Precios</h1>
        <p role="status">{selected ? `${matches.length} ${matches.length === 1 ? 'producto' : 'productos'}` : 'Cambios masivos'}</p>
      </div>

      <div className="admin-form">
        <div className="field">
          <label htmlFor="target">Categoría o marca</label>
          <select
            id="target" value={selected} onChange={(e) => { setSelected(e.target.value); setErrors({}); setNotice(''); }}
            aria-invalid={errors.target ? 'true' : undefined} aria-describedby={errors.target ? 'target-error' : undefined}
          >
            <option value="">Elegí qué productos cambiar</option>
            <optgroup label="Categorías">
              {categories.map((c) => <option key={c.idCategory} value={`c:${c.idCategory}`}>{titleCase(c.name)}</option>)}
            </optgroup>
            <optgroup label="Marcas">
              {brands.map((b) => <option key={b} value={`m:${b}`}>{b}</option>)}
            </optgroup>
          </select>
          {errors.target && <p className="error" id="target-error">{errors.target}</p>}
        </div>

        <form onSubmit={submitPrice} noValidate>
          <fieldset>
            <legend>Precio de lista</legend>
            <p className="hint">Un número positivo sube el precio, uno negativo lo baja. Por ejemplo: 10 o -5.</p>
            {field('percentage', 'Porcentaje (%)', percentage, setPercentage)}
            <p><button type="submit" className="button">Ajustar precios</button></p>
          </fieldset>
        </form>

        <form onSubmit={submitDiscounts} noValidate>
          <fieldset>
            <legend>Descuentos en cadena (%)</legend>
            <p className="hint">Lo que dejes vacío no se toca. Para quitar un descuento escribí 0.</p>
            <div className="form-grid three">
              {DISCOUNTS.map(([id, label]) => field(id, label, discounts[id], (v) => setDiscounts({ ...discounts, [id]: v })))}
            </div>
            <p className="error" role="alert">{errors.discounts}</p>
            <p><button type="submit" className="button">Actualizar descuentos</button></p>
          </fieldset>
        </form>
      </div>

      {pending && (
        <ConfirmDialog
          title={pending.title} confirmLabel={`Cambiar ${matches.length} ${matches.length === 1 ? 'producto' : 'productos'}`}
          busyLabel="Guardando…" busy={busy} error={failure} onConfirm={apply} onCancel={() => setPending(null)}
        >
          <p>Se cambia <strong>{name}</strong>. {pending.summary}</p>
          <p>Por ejemplo, {pending.sample.productName}: {money(pending.before)} → <strong>{money(pending.after)}</strong></p>
          <p>No hay forma de deshacerlo.</p>
        </ConfirmDialog>
      )}
    </div>
  );
}
