package com.brunonegro.product_service.exception;

public class InvalidBulkUpdateException extends RuntimeException {

    public InvalidBulkUpdateException(String message) {
        super(message);
    }
}
