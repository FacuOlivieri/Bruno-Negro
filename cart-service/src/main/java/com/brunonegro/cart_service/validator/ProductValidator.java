package com.brunonegro.cart_service.validator;

import com.brunonegro.cart_service.dto.ProductDTO;
import com.brunonegro.cart_service.exception.ProductNotFoundException;
import com.brunonegro.cart_service.exception.ServiceUnavailableException;
import com.brunonegro.cart_service.repository.IProductAPI;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;


//Vive aparte de CartService: las anotaciones de Resilience4j solo actuan si la llamada pasa por el proxy de Spring
@Component
public class ProductValidator {

    @Autowired
    private IProductAPI productAPI;

    //Pide un producto; el 404 de Feign lo traducimos a ProductNotFoundException
    @CircuitBreaker(name="product-service")
    @Retry(name="product-service", fallbackMethod = "fallbackFindOrThrow")
    public ProductDTO findOrThrow(Long idProduct) {
        try {
            return productAPI.findById(idProduct);
        } catch (FeignException.NotFound e) {
            throw new ProductNotFoundException(idProduct);
        }
    }

    //Pide todos los productos en una sola llamada y los devuelve en un mapa por idProduct
    @CircuitBreaker(name="product-service")
    @Retry(name="product-service", fallbackMethod = "fallbackFindAllByIds")
    public Map<Long, ProductDTO> findAllByIds(List<Long> ids) {
        //Carrito vacio: no hace falta molestar al product-service
        if (ids.isEmpty()) {
            return new HashMap<>();
        }
        return productAPI.findAllByIds(ids).stream()
                .collect(Collectors.toMap(ProductDTO::getIdProduct, Function.identity()));
    }


    ///////////////////////////////// Fallbacks //////////////////////////////

    public ProductDTO fallbackFindOrThrow(Long idProduct, FeignException exception) {
        //Un 401/403 no es una caida del servicio: no se convierte en 503
        if (exception instanceof FeignException.Unauthorized || exception instanceof FeignException.Forbidden) {
            throw exception;
        }
        throw new ServiceUnavailableException("Product-Service");
    }

    public Map<Long, ProductDTO> fallbackFindAllByIds(List<Long> ids, FeignException exception) {
        //Un 401/403 no es una caida del servicio: no se convierte en 503
        if (exception instanceof FeignException.Unauthorized || exception instanceof FeignException.Forbidden) {
            throw exception;
        }
        throw new ServiceUnavailableException("Product-Service");
    }

}
