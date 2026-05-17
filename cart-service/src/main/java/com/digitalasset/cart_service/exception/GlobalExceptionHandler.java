package com.digitalasset.cart_service.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(CartCapacityExceededException.class)
    public ResponseEntity<Object> handleCartCapacityExceeded(CartCapacityExceededException ex) {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, "CART_CAPACITY_EXCEEDED", ex.getMessage());
    }

    @ExceptionHandler(DuplicateProductException.class)
    public ResponseEntity<Object> handleDuplicateProduct(DuplicateProductException ex) {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, "DUPLICATE_PRODUCT", ex.getMessage());
    }

    @ExceptionHandler(ProductUnavailableException.class)
    public ResponseEntity<Object> handleProductUnavailable(ProductUnavailableException ex) {
        return buildErrorResponse(HttpStatus.CONFLICT, "PRODUCT_UNAVAILABLE", ex.getMessage());
    }

    @ExceptionHandler(AlreadyOwnedException.class)
    public ResponseEntity<Object> handleAlreadyOwned(AlreadyOwnedException ex) {
        return buildErrorResponse(HttpStatus.FORBIDDEN, "ALREADY_OWNED", ex.getMessage());
    }

    @ExceptionHandler(PriceChangedException.class)
    public ResponseEntity<Object> handlePriceChanged(PriceChangedException ex) {
        return buildErrorResponse(HttpStatus.CONFLICT, "PRICE_CHANGED", ex.getMessage());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Object> handleResourceNotFound(ResourceNotFoundException ex) {
        return buildErrorResponse(HttpStatus.NOT_FOUND, "NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler(AppException.class)
    public ResponseEntity<Object> handleAppException(AppException ex) {
        ErrorCode errorCode = ex.getErrorCode();
        return buildErrorResponse(errorCode.getHttpStatus(), errorCode.name(), errorCode.getMessage());
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Object> handleRuntimeException(RuntimeException ex) {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, "BAD_REQUEST", ex.getMessage());
    }

    private ResponseEntity<Object> buildErrorResponse(HttpStatus status, String code, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("code", code);
        body.put("message", message);

        return new ResponseEntity<>(body, status);
    }
}
