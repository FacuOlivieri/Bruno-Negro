import { Link } from 'react-router';
import { isByMeter } from '../lib/catalog';
import { finalPrice, money } from '../lib/price';
import AddButton from './AddButton';
import { ProductPhoto } from './ui';

// La ficha de producto del catálogo y de los carruseles del inicio.
export default function ProductCard({ product: p, heading: Heading = 'h2', showListPrice }) {
  const byMeter = isByMeter(p.productName);
  return (
    <li className="plate">
      <p className="code">{p.code}</p>
      <Link to={`/producto/${p.idProduct}`} className="plate-link">
        <ProductPhoto src={p.imageUrl} />
        <Heading>{p.productName}</Heading>
      </Link>
      <p className="brand">{p.brand}</p>
      {showListPrice && <p className="list-price">De lista <s>{money(p.unitPrice)}</s></p>}
      <div className="plate-foot">
        <p className="price">{money(finalPrice(p))}{byMeter && <span> por metro</span>}</p>
        {byMeter
          ? <Link className="button secondary" to={`/producto/${p.idProduct}`}>Elegir metros</Link>
          : <AddButton idProduct={p.idProduct} name={p.productName} />}
      </div>
    </li>
  );
}
