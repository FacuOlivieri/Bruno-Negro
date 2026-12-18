package com.brunonegro.sale_service.exception;

public class SaleAlreadyRegisteredException extends RuntimeException {

    public SaleAlreadyRegisteredException() {
        super("Este pedido ya se registró");
    }
}
