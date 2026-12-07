package com.brunonegro.sale_service.exception;

import feign.FeignException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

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

    @ExceptionHandler(ClientNotFoundException.class)
    public ResponseEntity<ErrorHandler> handleClientNotFound(ClientNotFoundException exception, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    //////////////////////////////////////////   400   //////////////////////////////////////////

    @ExceptionHandler(EmptyCartException.class)
    public ResponseEntity<ErrorHandler> handleEmptyCart(EmptyCartException exception, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    //JSON mal formado o incompleto (ej: falta un campo primitivo como totalPrice): es culpa del que llama, no un 500
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorHandler> handleNotReadable(HttpMessageNotReadableException exception, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "El body de la request es invalido o esta incompleto");
    }

    //////////////////////////////////////////   401 / 403   //////////////////////////////////////////

    //cart-service o client-service rechazaron el token reenviado (ej: el carrito es de otro): no es un 502
    @ExceptionHandler({FeignException.Unauthorized.class, FeignException.Forbidden.class})
    public ResponseEntity<ErrorHandler> handleFeignAuth(FeignException exception, HttpServletRequest request) {
        return build(HttpStatus.valueOf(exception.status()), "Access denied");
    }

    //////////////////////////////////////////   502 / 500   //////////////////////////////////////////

    /*
     * Fallas remotas que el service no tradujo: cart-service o client-service caido,
     * timeout, o una respuesta con un status inesperado. El que llama no hizo nada mal,
     * asi que no puede recibir un 4xx.
     */
    @ExceptionHandler(FeignException.class)
    public ResponseEntity<ErrorHandler> handleFeign(FeignException exception, HttpServletRequest request) {
        return build(HttpStatus.BAD_GATEWAY, "Downstream service is unavailable");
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