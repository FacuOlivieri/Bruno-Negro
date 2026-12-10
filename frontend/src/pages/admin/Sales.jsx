import { useCallback, useEffect, useState } from 'react';
import { listSales } from '../../api/sales';
import { Loading, Message } from '../../components/ui';
import { formatDate } from '../../lib/date';
import { money } from '../../lib/price';

const NO_BUYER = 'Sin datos del comprador';

// Las ventas anteriores a guardar al comprador llegan con sus campos en null: no es un error.
const buyerName = (buyer) => [buyer?.firstName, buyer?.surname].filter(Boolean).join(' ') || buyer?.email || NO_BUYER;
const hasContact = (buyer) => Boolean(buyer && (buyer.email || buyer.cellPhone || buyer.address));
// Las ventas anteriores a guardar el precio de lista no tienen ni precio ni descuentos.
const listPrice = (line) => (line.listPrice == null ? '—' : money(line.listPrice));
const discounts = (line) => (line.listPrice == null
  ? '—'
  : [line.firstDescount, line.secondDescount, line.thirdDescount].map((d) => `${d ?? 0}%`).join(' + '));

export default function Sales() {
  const [state, setState] = useState({ status: 'loading', sales: [] });

  useEffect(() => { document.title = 'Ventas | Administración | Bruno Negro'; }, []);

  const load = useCallback(async () => {
    setState((current) => ({ ...current, status: 'loading' }));
    try {
      const sales = await listSales();
      // Más nueva primero: el id crece con cada venta.
      setState({ status: 'ready', sales: [...sales].sort((a, b) => b.idSale - a.idSale) });
    } catch (error) {
      setState({ status: 'error', sales: [], message: error.message });
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  const { status, sales, message } = state;
  if (status === 'loading') return <Loading text="Cargando las ventas…" />;
  if (status === 'error') {
    return (
      <Message title="No pudimos cargar las ventas" alert>
        <p>{message} Probá de nuevo.</p>
        <button type="button" className="button" onClick={load}>Reintentar</button>
      </Message>
    );
  }

  return (
    <div className="page">
      <div className="chapter" style={{ '--chapter': 'var(--blue)' }}>
        <h1>Ventas</h1>
        <p role="status">{sales.length} {sales.length === 1 ? 'venta' : 'ventas'}</p>
      </div>

      {sales.length === 0 && <p className="empty">Todavía no hay ventas registradas.</p>}

      {sales.length > 0 && (
        <table className="summary sales-table">
          <thead>
            <tr>
              <th scope="col">N°</th>
              <th scope="col">Fecha</th>
              <th scope="col">Comprador</th>
              <th scope="col">Total</th>
            </tr>
          </thead>
          {/* Un tbody por venta: la fila de datos y, debajo, la que se abre con el detalle. */}
          {sales.map((sale) => (
            <tbody key={sale.idSale}>
              <tr>
                <th scope="row">{sale.idSale}</th>
                <td>{formatDate(sale.saleDate)}</td>
                <td>{buyerName(sale.clientData)}</td>
                <td className="num">{money(sale.totalPrice)}</td>
              </tr>
              <tr className="sale-more">
                <td colSpan={4}>
                  <details>
                    <summary>Ver detalle<span className="sr-only"> de la venta {sale.idSale}</span></summary>
                    {hasContact(sale.clientData) ? (
                      <dl className="facts">
                        <dt>Email</dt><dd>{sale.clientData.email || '—'}</dd>
                        <dt>Teléfono</dt><dd>{sale.clientData.cellPhone || '—'}</dd>
                        <dt>Dirección</dt><dd>{sale.clientData.address || '—'}</dd>
                      </dl>
                    ) : (
                      <p className="hint">{NO_BUYER}.</p>
                    )}
                    <table className="summary sale-lines">
                      <caption className="sr-only">Productos de la venta {sale.idSale}</caption>
                      <thead>
                        <tr>
                          <th scope="col">Producto</th>
                          <th scope="col">Cantidad</th>
                          <th scope="col">Precio de lista</th>
                          <th scope="col">Descuentos</th>
                          <th scope="col">Precio unitario</th>
                          <th scope="col">Subtotal</th>
                        </tr>
                      </thead>
                      <tbody>
                        {(sale.details || []).map((line) => (
                          <tr key={line.detailIndex}>
                            <td>{line.productName}</td>
                            <td data-label="Cantidad">{line.productQuantity}</td>
                            <td data-label="Precio de lista">{listPrice(line)}</td>
                            <td data-label="Descuentos">{discounts(line)}</td>
                            <td data-label="Precio unitario">{money(line.unitPrice)}</td>
                            <td data-label="Subtotal">{money(line.subtotal)}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </details>
                </td>
              </tr>
            </tbody>
          ))}
        </table>
      )}
    </div>
  );
}
