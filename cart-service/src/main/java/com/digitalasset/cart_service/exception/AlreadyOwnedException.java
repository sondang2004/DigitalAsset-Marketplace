package com.digitalasset.cart_service.exception;

public class AlreadyOwnedException extends RuntimeException {
    public AlreadyOwnedException(String message) {
        super(message);
    }
}
