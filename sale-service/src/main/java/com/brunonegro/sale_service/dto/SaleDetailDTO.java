package com.brunonegro.sale_service.dto;

import java.math.BigDecimal;
import lombok.*;

@Builder @AllArgsConstructor @NoArgsConstructor @Getter @Setter
public class SaleDetailDTO {

    private int detailIndex;
    private Long idProduct;
    private String productName;
    private int productQuantity;
    private BigDecimal unitPrice;
    private BigDecimal subtotal;
    //null en las ventas anteriores a guardar el precio de lista
    private BigDecimal listPrice;
    private Float firstDescount;
    private Float secondDescount;
    private Float thirdDescount;

}