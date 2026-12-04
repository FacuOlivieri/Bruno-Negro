package com.brunonegro.client_service.exception;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler
    public ResponseEntity<ClientNotFoundResponse> handleException(ClientNotFoundException clientException, HttpServletRequest request){

        ClientNotFoundResponse response = ClientNotFoundResponse.builder()
                .status(HttpStatus.NOT_FOUND.value())
                .error(HttpStatus.NOT_FOUND.getReasonPhrase())
                .message(clientException.getMessage())
                .build();

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler
    public ResponseEntity<ClientNotFoundResponse> handleException(EmailAlreadyExistsException exception) {
        return build(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler
    public ResponseEntity<ClientNotFoundResponse> handleException(InvalidCredentialsException exception) {
        return build(HttpStatus.UNAUTHORIZED, exception.getMessage());
    }

    @ExceptionHandler
    public ResponseEntity<ClientNotFoundResponse> handleException(InvalidPasswordException exception) {
        return build(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler
    public ResponseEntity<ClientNotFoundResponse> handleException(MethodArgumentNotValidException exception) {
        String fields = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return build(HttpStatus.BAD_REQUEST, fields);
    }

    // The unique index on email is the last line of defence when two sign-ups race past the existence check
    @ExceptionHandler
    public ResponseEntity<ClientNotFoundResponse> handleException(DataIntegrityViolationException exception) {
        return build(HttpStatus.CONFLICT, new EmailAlreadyExistsException().getMessage());
    }

    private ResponseEntity<ClientNotFoundResponse> build(HttpStatus status, String message) {
        ClientNotFoundResponse response = ClientNotFoundResponse.builder()
                .status(status.value())
                .error(status.getReasonPhrase())
                .message(message)
                .build();
        return ResponseEntity.status(status).body(response);
    }
}
