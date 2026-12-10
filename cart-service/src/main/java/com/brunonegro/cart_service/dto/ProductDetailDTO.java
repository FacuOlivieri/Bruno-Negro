package com.brunonegro.cart_service.dto;

import java.math.BigDecimal;
import com.brunonegro.cart_service.model.Cart;
import jakarta.persistence.*;
import lombok.*;

@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class ProductDetailDTO {

    private Long idProductDetail;
    private int detailIndex;
    private Long idProduct;
    private int productQuantity;

    //Datos vivos del product-service, NO se persisten en la BD del carrito
    private String productName;
    //En 0 mientras no se calculen (linea cruda o producto no disponible)
    @Builder.Default
    private BigDecimal unitPrice = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal subtotal = BigDecimal.ZERO;

    //Precio de lista y descuentos detras de unitPrice: sale-service los congela con la venta. null si el producto no existe
    private BigDecimal listPrice;
    private Float firstDescount;
    private Float secondDescount;
    private Float thirdDescount;

    //false si el producto ya no existe en el product-service: la linea sigue en el carrito pero no se cobra
    private boolean available;

}
