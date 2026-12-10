package com.brunonegro.cart_service.mapper;

import java.math.BigDecimal;
import com.brunonegro.cart_service.dto.ProductDetailDTO;
import com.brunonegro.cart_service.dto.ProductDTO;
import com.brunonegro.cart_service.helper.PricesHelper;
import com.brunonegro.cart_service.model.ProductDetail;

import java.util.ArrayList;
import java.util.List;

public class ProductDetailMapper {

    //Mapea solo lo que vive en la BD del carrito (sin nombre ni precios)
    public static ProductDetailDTO toDto(ProductDetail productDetail) {
        return ProductDetailDTO.builder()
                .idProductDetail(productDetail.getIdProductDetail())
                .detailIndex(productDetail.getDetailIndex())
                .idProduct(productDetail.getIdProduct())
                .productQuantity(productDetail.getProductQuantity())
                .build();
    }

    //Mapea el detalle y le agrega el nombre del product-service y el precio ya calculado
    public static ProductDetailDTO toDto(ProductDetail productDetail, ProductDTO product, BigDecimal unitPrice) {
        ProductDetailDTO dto = toDto(productDetail);
        dto.setProductName(product.getProductName());
        dto.setUnitPrice(unitPrice);
        dto.setSubtotal(PricesHelper.calculateSubtotal(unitPrice, productDetail.getProductQuantity()));
        dto.setListPrice(product.getUnitPrice());
        dto.setFirstDescount(product.getFirstDescount());
        dto.setSecondDescount(product.getSecondDescount());
        dto.setThirdDescount(product.getThirdDescount());
        dto.setAvailable(true);
        return dto;
    }

    //Linea de un producto que ya no existe en el product-service: sin precio, para que no sume al total
    public static ProductDetailDTO toUnavailableDto(ProductDetail productDetail) {
        ProductDetailDTO dto = toDto(productDetail);
        dto.setProductName("Producto no disponible");
        dto.setUnitPrice(BigDecimal.ZERO);
        dto.setSubtotal(BigDecimal.ZERO);
        dto.setAvailable(false);
        return dto;
    }


    public static List<ProductDetailDTO> toDtoList(List<ProductDetail> productDetailList) {
        List<ProductDetailDTO> listDTO = new ArrayList<>();
        for (ProductDetail productDetail : productDetailList) {
            listDTO.add(toDto(productDetail));
        }
        return listDTO;
    }



    public static ProductDetail toEntity(ProductDetailDTO productDetailDTO) {
        return ProductDetail.builder()
                .idProductDetail(productDetailDTO.getIdProductDetail())
                .detailIndex(productDetailDTO.getDetailIndex())
                .idProduct(productDetailDTO.getIdProduct())
                .productQuantity(productDetailDTO.getProductQuantity())
                //cart
                .build();
    }

}
