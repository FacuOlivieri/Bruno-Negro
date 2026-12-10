import { useEffect } from 'react';
import { Link } from 'react-router';
import { useCatalog } from '../state/catalog';
import { brandsOf, categoryColor, queryProducts, titleCase } from '../lib/catalog';
import { finalPrice } from '../lib/price';
import { SLIDES } from '../lib/home';
import Carousel from '../components/Carousel';
import ProductCard from '../components/ProductCard';
import { Loading, ProductPhoto } from '../components/ui';

const SHELF_SIZE = 12;

export default function Home() {
  const { status, products, categories, reload } = useCatalog();
  useEffect(() => { document.title = 'Bruno Negro | Artículos eléctricos'; }, []);

  return (
    <>
      {/* La portada no depende del catálogo: está aun cargando, vacío o con error. */}
      <Carousel label="Portada" className="hero" counter>
        {SLIDES.map((slide, i) => {
          const Title = i === 0 ? 'h1' : 'h2';
          const { label, to } = slide.action;
          return (
            <li key={slide.image} className="slide">
              <div className="slide-text">
                <Title>{slide.title}</Title>
                <p>{slide.text}</p>
                {to.startsWith('#')
                  ? <a className="button" href={to}>{label}</a>
                  : <Link className="button" to={to}>{label}</Link>}
              </div>
              <img src={slide.image} alt={slide.alt} width="1400" height="900" {...(i === 0 ? { fetchPriority: 'high' } : { loading: 'lazy' })} />
            </li>
          );
        })}
      </Carousel>

      <div className="page home">
        {status === 'loading' && <Loading text="Cargando el catálogo…" />}
        {status === 'error' && (
          <div className="empty" role="alert">
            <h2>No pudimos cargar el catálogo</h2>
            <p>El servidor no respondió. Revisá tu conexión y probá de nuevo.</p>
            <button type="button" className="button" onClick={reload}>Reintentar</button>
          </div>
        )}
        {status === 'ready' && <Showcase products={products} categories={categories} />}

        <section id="como-comprar" aria-labelledby="buy-title">
          <div className="chapter"><h2 id="buy-title">Cómo comprar en esta demo</h2></div>
          <ol className="steps">
            <li>
              <h3>Elegí</h3>
              <p>Entrá por categoría o marca, o buscá por nombre o código.</p>
            </li>
            <li>
              <h3>Sumá al carrito</h3>
              <p>Con cuenta o como invitado. Si ingresás después, lo que cargaste pasa a tu carrito.</p>
            </li>
            <li>
              <h3>Confirmá con datos de prueba</h3>
              <p>No se cobra nada ni se toma un pedido real. No cargues datos personales verdaderos.</p>
            </li>
          </ol>
        </section>
      </div>
    </>
  );
}

function Showcase({ products, categories }) {
  const offers = products.filter((p) => finalPrice(p) < p.unitPrice).slice(0, SHELF_SIZE);
  const selection = queryProducts(products).items.slice(0, SHELF_SIZE);
  const brands = brandsOf(products);

  return (
    <>
      {categories.length > 0 && (
        <section aria-labelledby="categories-title">
          <div className="chapter"><h2 id="categories-title">Categorías</h2></div>
          <ul className="tiles">
            {categories.map((c) => {
              const own = products.filter((p) => p.category?.idCategory === c.idCategory);
              const photo = own.find((p) => p.imageUrl)?.imageUrl;
              return (
                <li key={c.idCategory}>
                  <Link className="tile" to={`/productos?categoria=${c.idCategory}`} style={{ '--chapter': categoryColor(c.idCategory) }}>
                    <span>
                      <strong>{titleCase(c.name)}</strong>
                      <span>{own.length} {own.length === 1 ? 'producto' : 'productos'}</span>
                    </span>
                    {photo && <ProductPhoto src={photo} />}
                  </Link>
                </li>
              );
            })}
          </ul>
        </section>
      )}

      {products.length === 0 && (
        <div className="empty">
          <h2>Todavía no hay productos cargados</h2>
          <p>Cuando se carguen desde el panel de administración, vas a verlos acá.</p>
        </div>
      )}

      <Shelf title="Con descuento" products={offers} showListPrice />
      <Shelf title="Del catálogo" products={selection} more />

      {brands.length > 0 && (
        <section aria-labelledby="brands-title">
          <div className="chapter"><h2 id="brands-title">Marcas</h2></div>
          <ul className="brands">
            {brands.map((b) => <li key={b}><Link to={`/productos?marca=${encodeURIComponent(b)}`}>{b}</Link></li>)}
          </ul>
        </section>
      )}
    </>
  );
}

function Shelf({ title, products, showListPrice, more }) {
  if (products.length === 0) return null;
  return (
    <section>
      <Carousel
        label={title} className="shelf"
        heading={<><h2>{title}</h2>{more && <Link to="/productos">Ver todos los productos</Link>}</>}
      >
        {products.map((p) => <ProductCard key={p.idProduct} product={p} heading="h3" showListPrice={showListPrice} />)}
      </Carousel>
    </section>
  );
}
