package com.brunonegro.sale_service.dto;

import lombok.*;

@Builder @AllArgsConstructor @NoArgsConstructor @Getter @Setter
public class SaleDetailDTO {

    private int detailIndex;
    private Long idProduct;
    private String productName;
    private int productQuantity;
    private double unitPrice;
    private double subtotal;
    //null en las ventas anteriores a guardar el precio de lista
    private Double listPrice;
    private Float firstDescount;
    private Float secondDescount;
    private Float thirdDescount;

}