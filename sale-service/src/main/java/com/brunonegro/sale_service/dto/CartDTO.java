package com.brunonegro.sale_service.dto;

import java.math.BigDecimal;
import lombok.*;

import java.util.List;

@Builder @Getter @Setter @AllArgsConstructor @NoArgsConstructor
public class CartDTO {

    private Long idCart;
    private Long idUser;
    private List<ProductDetailDTO> productList;
    private BigDecimal total;
    //Cambia cada vez que cambia el contenido del carrito. Null si es un carrito viejo que todavia no cambio
    private String purchaseKey;

}
