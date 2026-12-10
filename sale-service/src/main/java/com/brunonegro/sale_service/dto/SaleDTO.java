package com.brunonegro.sale_service.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import java.math.BigDecimal;
import lombok.*;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class SaleDTO {

    private Long idSale;
    private LocalDate saleDate;
    private ClientForSaleResponseDTO clientData;       //Foto del comprador guardada en la venta (vacia en las ventas viejas)
    private Long idCart;                               //Carrito de origen, solo como referencia
    @JsonSetter(nulls = Nulls.FAIL)    //Como cuando era primitivo: null es un 400, y si falta queda en 0
    @Builder.Default
    private BigDecimal totalPrice = BigDecimal.ZERO;   //Total congelado al momento de la venta
    private List<SaleDetailDTO> details;               //Lineas congeladas al momento de la venta
}