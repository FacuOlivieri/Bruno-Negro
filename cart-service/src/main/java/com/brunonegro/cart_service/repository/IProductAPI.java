package com.brunonegro.cart_service.repository;

import com.brunonegro.cart_service.dto.ProductDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "product-service")
public interface IProductAPI {

    @GetMapping("/api/products/find/{id}")
    public ProductDTO findById(@PathVariable Long id);

    //Todos los productos del carrito en una sola llamada; los ids que no existen no vuelven
    @GetMapping("/api/products/find/ids")
    public List<ProductDTO> findAllByIds(@RequestParam List<Long> ids);

}
