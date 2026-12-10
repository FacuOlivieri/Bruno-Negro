package com.brunonegro.product_service.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

//Cambio masivo de descuentos: va idCategory o brand. Un descuento en null no se toca; en 0 se quita
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkDiscountRequestDTO {

    private Integer idCategory;
    private String brand;
    private Float firstDescount;
    private Float secondDescount;
    private Float thirdDescount;
}
