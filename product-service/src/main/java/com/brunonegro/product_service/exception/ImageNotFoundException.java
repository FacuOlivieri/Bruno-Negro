package com.brunonegro.product_service.exception;

public class ImageNotFoundException extends RuntimeException {

    public ImageNotFoundException(String name) {
        super("No se encontro la imagen " + name);
    }
}
