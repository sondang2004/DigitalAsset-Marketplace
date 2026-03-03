package com.digitalasset.cart_service.exception;

public class CartCapacityExceededException extends RuntimeException {
    public CartCapacityExceededException(String message) {
        super(message);
    }
}
