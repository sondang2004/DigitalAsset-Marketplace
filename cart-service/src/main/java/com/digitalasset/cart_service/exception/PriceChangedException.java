package com.digitalasset.cart_service.exception;

public class PriceChangedException extends RuntimeException {
    public PriceChangedException(String message) {
        super(message);
    }
}
