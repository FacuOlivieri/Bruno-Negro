package com.brunonegro.sale_service.exception;

public class UnavailableProductException extends RuntimeException {

    public UnavailableProductException() {
        super("El carrito tiene productos que ya no estan disponibles: quitalos para continuar");
    }
}
