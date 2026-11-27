// Copia de PricesHelper (cart-service) para que el catálogo muestre el mismo precio que el carrito.
export function round2(amount) {
  // Redondeo decimal HALF_UP: Math.round(1.005 * 100) daría 1.00.
  return Number(Math.round(Number(`${amount}e2`)) + 'e-2');
}

export function finalPrice({ unitPrice, firstDescount, secondDescount, thirdDescount }) {
  const price = [firstDescount, secondDescount, thirdDescount].reduce(
    // fround: en Java el factor (1 - descuento / 100) se calcula en float.
    (current, d) => (d > 0 && d <= 100 ? current * Math.fround(1 - Math.fround(d / 100)) : current),
    unitPrice,
  );
  return round2(price);
}

const pesos = new Intl.NumberFormat('es-AR', { style: 'currency', currency: 'ARS' });
export const money = (amount) => pesos.format(amount);
