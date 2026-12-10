package com.brunonegro.sale_service.dto;

import java.math.BigDecimal;
import lombok.*;

@Builder @AllArgsConstructor @NoArgsConstructor @Getter @Setter
public class ProductDetailDTO {

    private Long idProductDetail;
    private int detailIndex;
    private Long idProduct;
    private int productQuantity;
    private String productName;
    private BigDecimal unitPrice;
    private BigDecimal subtotal;
    private BigDecimal listPrice;
    private Float firstDescount;
    private Float secondDescount;
    private Float thirdDescount;
    //false si el producto ya no existe en el product-service (lo marca cart-service)
    private boolean available;

}
