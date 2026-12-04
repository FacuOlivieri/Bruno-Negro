package com.brunonegro.client_service.exception;

public class EmailAlreadyExistsException extends RuntimeException {

    public EmailAlreadyExistsException() {
        super("Ya hay una cuenta con ese email. Ingresá con ella.");
    }
}
