package com.brunonegro.sale_service.validator;

import com.brunonegro.sale_service.dto.CartDTO;
import com.brunonegro.sale_service.exception.CartNotFoundException;
import com.brunonegro.sale_service.exception.ServiceUnavailableException;
import com.brunonegro.sale_service.repository.ICartAPI;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;


//Vive aparte de SaleService: las anotaciones de Resilience4j solo actuan si la llamada pasa por el proxy de Spring
@Component
public class CartValidator {

    @Autowired
    private ICartAPI cartAPI;

    //Pide el carrito; el 404 de Feign lo traducimos a CartNotFoundException
    @CircuitBreaker(name="cart-service")
    @Retry(name="cart-service", fallbackMethod = "fallbackCartServiceUnavailable")
    public CartDTO findOrThrow(Long idCart) {
        try {
            return cartAPI.findById(idCart);
        } catch (FeignException.NotFound e) {
            throw new CartNotFoundException(idCart);
        }
    }

    public CartDTO fallbackCartServiceUnavailable(Long idCart, FeignException exception) {
        //Un 401/403 no es una caida del servicio: no se convierte en 503
        if (exception instanceof FeignException.Unauthorized || exception instanceof FeignException.Forbidden) {
            throw exception;
        }
        throw new ServiceUnavailableException("Cart-Service");
    }

}
