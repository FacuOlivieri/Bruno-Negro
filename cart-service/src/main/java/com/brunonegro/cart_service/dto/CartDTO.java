package com.brunonegro.cart_service.dto;

import java.math.BigDecimal;
import com.brunonegro.cart_service.model.ProductDetail;
import lombok.*;

import java.util.List;

@Getter @Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CartDTO {

    private Long idCart;
    private Long idUser;
    private List<ProductDetailDTO> productList;
    private BigDecimal total;
    private String purchaseKey;
}