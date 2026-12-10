-- Importes de DOUBLE a DECIMAL(15,2), para instalaciones creadas antes del cambio a BigDecimal.
-- Hibernate (ddl-auto: update) no cambia el tipo de una columna que ya existe: hay que correr esto a mano, una vez.
-- Hacer un respaldo antes (ver README). No borra filas; un valor con mas de 2 decimales queda redondeado.
-- Nombres de las bases de docker-compose.yml. Sin Docker, la de ventas se llama BN_sales.
-- BN_carritos no guarda importes.

ALTER TABLE BN_productos.product
    MODIFY unit_price DECIMAL(15,2) NOT NULL;

ALTER TABLE BN_ventas.sale
    MODIFY total_price DECIMAL(15,2) NOT NULL;

ALTER TABLE BN_ventas.sale_detail
    MODIFY unit_price DECIMAL(15,2) NOT NULL,
    MODIFY subtotal   DECIMAL(15,2) NOT NULL;

-- list_price solo existe si la base ya corrio la version que guarda el precio de lista; si no esta,
-- Hibernate la crea sola como DECIMAL. Admite NULL: las ventas viejas no la tienen.
SET @alter := IF(
    EXISTS (SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'BN_ventas' AND table_name = 'sale_detail' AND column_name = 'list_price'),
    'ALTER TABLE BN_ventas.sale_detail MODIFY list_price DECIMAL(15,2) NULL',
    'DO 0');
PREPARE stmt FROM @alter;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
