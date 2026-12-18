package com.brunonegro.sale_service.exception;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    //////////////////////////////////////////   404   //////////////////////////////////////////

    @ExceptionHandler(SaleNotFoundException.class)
    public ResponseEntity<ErrorHandler> handleSaleNotFound(SaleNotFoundException exception, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(CartNotFoundException.class)
    public ResponseEntity<ErrorHandler> handleCartNotFound(CartNotFoundException exception, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    //////////////////////////////////////////   409   //////////////////////////////////////////

    //El carrito tiene una linea de un producto que ya no existe: se corta antes de guardar la venta
    @ExceptionHandler(UnavailableProductException.class)
    public ResponseEntity<ErrorHandler> handleUnavailableProduct(UnavailableProductException exception, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, exception.getMessage());
    }

    //Dos pedidos a la vez por el mismo carrito: la base acepto uno solo
    @ExceptionHandler(SaleAlreadyRegisteredException.class)
    public ResponseEntity<ErrorHandler> handleSaleAlreadyRegistered(SaleAlreadyRegisteredException exception, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, exception.getMessage());
    }

    //////////////////////////////////////////   400   //////////////////////////////////////////

    @ExceptionHandler(EmptyCartException.class)
    public ResponseEntity<ErrorHandler> handleEmptyCart(EmptyCartException exception, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    //Los datos del comprador no pasan @Valid: se devuelven los mensajes de cada campo
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorHandler> handleInvalidBuyer(MethodArgumentNotValidException exception, HttpServletRequest request) {
        String messages = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getDefaultMessage())
                .collect(Collectors.joining(". "));
        return build(HttpStatus.BAD_REQUEST, messages);
    }

    //JSON mal formado o incompleto (ej: falta un campo primitivo como totalPrice): es culpa del que llama, no un 500
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorHandler> handleNotReadable(HttpMessageNotReadableException exception, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "El body de la request es invalido o esta incompleto");
    }

    //////////////////////////////////////////   401 / 403   //////////////////////////////////////////

    //cart-service rechazo el token reenviado (ej: el carrito es de otro): no es un 502
    @ExceptionHandler({FeignException.Unauthorized.class, FeignException.Forbidden.class})
    public ResponseEntity<ErrorHandler> handleFeignAuth(FeignException exception, HttpServletRequest request) {
        return build(HttpStatus.valueOf(exception.status()), "Access denied");
    }

    //////////////////////////////////////////   503   //////////////////////////////////////////

    //cart-service caido despues de los reintentos (lo lanza el fallback del validator)
    @ExceptionHandler(ServiceUnavailableException.class)
    public ResponseEntity<ErrorHandler> handleServiceUnavailable(ServiceUnavailableException exception, HttpServletRequest request) {
        return build(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
    }

    //Circuito abierto: ni se llama al otro servicio, y el fallback no la atrapa porque no es una FeignException
    @ExceptionHandler(CallNotPermittedException.class)
    public ResponseEntity<ErrorHandler> handleCircuitOpen(CallNotPermittedException exception, HttpServletRequest request) {
        return build(HttpStatus.SERVICE_UNAVAILABLE, "Downstream service is unavailable, try again later");
    }

    //////////////////////////////////////////   502 / 500   //////////////////////////////////////////

    /*
     * Fallas remotas que el service no tradujo: cart-service caido,
     * timeout, o una respuesta con un status inesperado. El que llama no hizo nada mal,
     * asi que no puede recibir un 4xx.
     */
    @ExceptionHandler(FeignException.class)
    public ResponseEntity<ErrorHandler> handleFeign(FeignException exception, HttpServletRequest request) {
        return build(HttpStatus.BAD_GATEWAY, "Downstream service is unavailable");
    }

    //Sin esto, una ruta inexistente (ej: /v3/api-docs con Swagger apagado) cae en el handler generico y sale como 500
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorHandler> handleNoResource(NoResourceFoundException exception, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "La ruta solicitada no existe");
    }

    //Lo resuelve Spring Security (401 o 403); sin esto el handler de abajo lo convertiria en un 500
    @ExceptionHandler(AccessDeniedException.class)
    public void handleAccessDenied(AccessDeniedException exception) {
        throw exception;
    }

    //Ultimo recurso: nada sale de este servicio fuera del contrato ErrorHandler
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorHandler> handleUnexpected(Exception exception, HttpServletRequest request) {
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error");
    }

    //////////////////////////////////////////   Builder Helper   //////////////////////////////////////////

    private ResponseEntity<ErrorHandler> build(HttpStatus status, String message) {
        ErrorHandler error = ErrorHandler.builder()
                .statusCode(status.value())
                .error(status.getReasonPhrase())
                .message(message)
                .build();

        return ResponseEntity.status(status).body(error);
    }
}