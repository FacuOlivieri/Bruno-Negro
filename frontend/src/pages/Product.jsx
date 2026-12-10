import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router';
import { getProduct } from '../api/products';
import { categoryColor, isByMeter, titleCase } from '../lib/catalog';
import { finalPrice, money } from '../lib/price';
import AddButton from '../components/AddButton';
import { Loading, Message, ProductPhoto } from '../components/ui';

export default function Product() {
  const { id } = useParams();
  // key: al cambiar de producto se reinicia el estado.
  return <ProductDetail key={id} id={id} />;
}

function ProductDetail({ id }) {
  const [state, setState] = useState({ status: 'loading' });
  const [attempt, setAttempt] = useState(0);
  const [quantity, setQuantity] = useState('1');

  useEffect(() => {
    let current = true;
    setState({ status: 'loading' });
    getProduct(id).then(
      (product) => current && setState({ status: 'ready', product }),
      (error) => current && setState({ status: error.status === 404 || error.status === 400 ? 'missing' : 'error' }),
    );
    return () => { current = false; };
  }, [id, attempt]);

  const { status, product } = state;
  useEffect(() => { if (product) document.title = `${product.productName} | Bruno Negro`; }, [product]);

  if (status === 'loading') return <Loading text="Cargando el producto…" />;
  if (status === 'missing') {
    return <Message title="Ese producto no existe"><Link className="button" to="/productos">Ir al catálogo</Link></Message>;
  }
  if (status === 'error') {
    return (
      <Message title="No pudimos cargar el producto" alert>
        <button type="button" className="button" onClick={() => setAttempt((n) => n + 1)}>Reintentar</button>
      </Message>
    );
  }

  const byMeter = isByMeter(product.productName);
  const { idCategory, name } = product.category;

  return (
    <article className="page product" style={{ '--chapter': categoryColor(idCategory) }}>
      <div className="product-photo"><ProductPhoto src={product.imageUrl} alt={product.productName} /></div>
      <div className="product-info">
        <p className="code">{product.code}</p>
        <h1>{product.productName}</h1>
        <dl className="facts">
          {product.brand && <><dt>Marca</dt><dd>{product.brand}</dd></>}
          <dt>Categoría</dt>
          <dd><Link to={`/productos?categoria=${idCategory}`}>{titleCase(name)}</Link></dd>
        </dl>
        <p className="price large">{money(finalPrice(product))}{byMeter && <span> por metro</span>}</p>
        <div className="buy">
          <label>{byMeter ? 'Metros' : 'Cantidad'}
            <input type="number" min="1" step="1" inputMode="numeric" value={quantity} onChange={(e) => setQuantity(e.target.value)} />
          </label>
          <AddButton idProduct={product.idProduct} quantity={Number(quantity)} label="Agregar al carrito" />
        </div>
        {product.description && <p className="description">{product.description}</p>}
      </div>
    </article>
  );
}
