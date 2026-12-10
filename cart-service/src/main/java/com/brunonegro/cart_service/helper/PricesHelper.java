package com.brunonegro.cart_service.helper;

import com.brunonegro.cart_service.dto.ProductDTO;
import com.brunonegro.cart_service.dto.ProductDetailDTO;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public final class PricesHelper {

    private static final int PRICE_SCALE = 2;

    private PricesHelper() {
    }

    //Precio unitario final: los tres descuentos encadenados, cada uno sobre lo que quedo del anterior
    public static BigDecimal calculatePriceWithDescount(ProductDTO product) {
        BigDecimal price = product.getUnitPrice();

        price = applyDescount(price, product.getFirstDescount());
        price = applyDescount(price, product.getSecondDescount());
        price = applyDescount(price, product.getThirdDescount());

        return round(price);
    }

    //Descuenta un porcentaje del precio; si el descuento no es valido devuelve el precio intacto
    private static BigDecimal applyDescount(BigDecimal price, float descount) {
        if (descount <= 0 || descount > 100) {
            return price;
        }
        //Float.toString da el porcentaje tal como se cargo; pasar por binario meteria centavos de error
        BigDecimal rate = new BigDecimal(Float.toString(descount)).movePointLeft(2);
        return price.multiply(BigDecimal.ONE.subtract(rate));
    }

    //Subtotal de una linea: precio unitario final por cantidad
    public static BigDecimal calculateSubtotal(BigDecimal unitPrice, int quantity) {
        return round(unitPrice.multiply(BigDecimal.valueOf(quantity)));
    }

    //Total del carrito: suma de los subtotales de todas las lineas
    public static BigDecimal calculateTotal(List<ProductDetailDTO> productList) {
        BigDecimal total = productList.stream()
                .map(ProductDetailDTO::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return round(total);
    }

    //Redondea un importe a 2 decimales (HALF_UP, o sea 0.005 sube a 0.01)
    public static BigDecimal round(BigDecimal amount) {
        return amount.setScale(PRICE_SCALE, RoundingMode.HALF_UP);
    }

}
