package com.brunonegro.product_service.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductRequestDTO {

    private String code;
    private String productName;
    private String description;
    //Como cuando era primitivo: si viene null es un 400, y si falta queda en 0
    @JsonSetter(nulls = Nulls.FAIL)
    @Builder.Default
    private BigDecimal unitPrice = BigDecimal.ZERO;
    private Integer idCategory;
    private String imageUrl;
    private String brand;
    private float firstDescount;
    private float secondDescount;
    private float thirdDescount;
}
