package com.brunonegro.product_service.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

//Cambio masivo de precios: va idCategory o brand, nunca los dos
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkPriceRequestDTO {

    private Integer idCategory;
    private String brand;
    private Double percentage;      //positivo sube, negativo baja
}
