-- Clave de compra para los carritos creados antes de que existiera (sin clave, la venta no se protege de duplicados).
-- Correr una vez, con el cart-service nuevo ya arrancado: Hibernate crea la columna sola.
-- No toca los carritos que ya tienen clave: repetirlo no hace daño.
UPDATE BN_carritos.cart SET purchase_key = UUID() WHERE purchase_key IS NULL;
