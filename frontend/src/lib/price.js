// Copia de PricesHelper (cart-service) para que el catálogo muestre el mismo precio que el carrito.
// El backend calcula con BigDecimal: acá se usan enteros, porque con decimales de JavaScript se cuela un centavo.
const micro = (n) => BigInt(n.toFixed(6).replace('.', ''));

// Aplica porcentajes encadenados (negativo baja) y redondea HALF_UP a dos decimales.
export function applyPercentages(price, percentages) {
  // El tope evita notación exponencial (1e21), que BigInt no entiende. NaN e Infinity tampoco pasan.
  if (![price, ...percentages].every((n) => Math.abs(n) < 1e15)) return NaN;
  const hundred = 100_000_000n;
  let value = micro(price);
  let one = 1_000_000n;
  for (const percentage of percentages) {
    value *= hundred + micro(percentage);
    one *= hundred;
  }
  const cent = one / 100n;
  return Number((value + cent / 2n) / cent) / 100;
}

export const round2 = (amount) => applyPercentages(amount, []);

export function finalPrice({ unitPrice, firstDescount, secondDescount, thirdDescount }) {
  const discounts = [firstDescount, secondDescount, thirdDescount].filter((d) => d > 0 && d <= 100);
  return applyPercentages(unitPrice, discounts.map((d) => -d));
}

const pesos = new Intl.NumberFormat('es-AR', { style: 'currency', currency: 'ARS' });
export const money = (amount) => pesos.format(amount);
