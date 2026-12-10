package com.brunonegro.sale_service.dto;

import lombok.*;

@Builder @AllArgsConstructor @NoArgsConstructor @Getter @Setter
public class ProductDetailDTO {

    private Long idProductDetail;
    private int detailIndex;
    private Long idProduct;
    private int productQuantity;
    private String productName;
    private double unitPrice;
    private double subtotal;
    private Double listPrice;
    private Float firstDescount;
    private Float secondDescount;
    private Float thirdDescount;
    //false si el producto ya no existe en el product-service (lo marca cart-service)
    private boolean available;

}
