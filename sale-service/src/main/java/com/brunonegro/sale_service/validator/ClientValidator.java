package com.brunonegro.sale_service.validator;

import com.brunonegro.sale_service.dto.ClientForSaleResponseDTO;
import com.brunonegro.sale_service.exception.ClientNotFoundException;
import com.brunonegro.sale_service.exception.ServiceUnavailableException;
import com.brunonegro.sale_service.repository.IClientAPI;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;


//Vive aparte de SaleService: las anotaciones de Resilience4j solo actuan si la llamada pasa por el proxy de Spring
@Component
public class ClientValidator {

    @Autowired
    private IClientAPI clientAPI;

    //Pide los datos del cliente para la venta; el 404 de Feign lo traducimos a ClientNotFoundException
    @CircuitBreaker(name="client-service")
    @Retry(name="client-service", fallbackMethod = "fallbackClientServiceUnavailable")
    public ClientForSaleResponseDTO findOrThrow(Long idClient) {
        try {
            return clientAPI.findForSaleById(idClient);
        } catch (FeignException.NotFound e) {
            throw new ClientNotFoundException(idClient);
        }
    }

    public ClientForSaleResponseDTO fallbackClientServiceUnavailable(Long idClient, FeignException exception) {
        //Un 401/403 no es una caida del servicio: no se convierte en 503
        if (exception instanceof FeignException.Unauthorized || exception instanceof FeignException.Forbidden) {
            throw exception;
        }
        throw new ServiceUnavailableException("Client-Service");
    }

}
