package com.brunonegro.cart_service.dto;

import lombok.*;

@Getter @Setter @AllArgsConstructor @NoArgsConstructor
@Builder
public class ProductDTO {

    private Long idProduct;
    private String code;
    private String productName;
    private String description;
    private double unitPrice;
    private CategoryDTO category;
    private String imageUrl;
    private String brand;
    private float firstDescount;
    private float secondDescount;
    private float thirdDescount;

}
