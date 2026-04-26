package com.digitalasset.product_service.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorCode {

    INTERNAL_SERVER_ERROR(500, "Unknow Exception", HttpStatus.INTERNAL_SERVER_ERROR),
    UNAUTHORIZED(401, "Unauthorized", HttpStatus.UNAUTHORIZED),
    PROFILE_NOT_FOUND(404, "Profile not found", HttpStatus.NOT_FOUND),

    EMAIL_EXISTED(400, "Email existed, please choose another one", HttpStatus.BAD_REQUEST),
    USER_EXISTED(400, "Username existed, please choose another one", HttpStatus.BAD_REQUEST),
    USERNAME_IS_MISSING(400, "Please enter username", HttpStatus.BAD_REQUEST),
    USER_NOT_EXISTED(404, "User not existed", HttpStatus.NOT_FOUND),

    // Product Service Errors
    PRODUCT_NOT_FOUND(404, "Product not found", HttpStatus.NOT_FOUND),
    CATEGORY_NOT_FOUND(404, "Category not found", HttpStatus.NOT_FOUND),
    UNAUTHORIZED_ACTION(403, "Access Denied: You do not own this product", HttpStatus.FORBIDDEN),
    INVALID_PRODUCT_STATE(400, "Invalid product state for this action", HttpStatus.BAD_REQUEST),
    INVALID_FILE_FORMAT(400, "Invalid or unauthorized file format", HttpStatus.BAD_REQUEST),
    FILE_TOO_LARGE(400, "File is too large", HttpStatus.BAD_REQUEST),
    RATE_LIMIT_EXCEEDED(429, "Too many file upload requests. Please try again later.", HttpStatus.TOO_MANY_REQUESTS),

    ACCESS_DENIED(403, "Access denied", HttpStatus.FORBIDDEN),
    PRODUCT_NOT_PURCHASED(403, "You haven't purchased this product", HttpStatus.FORBIDDEN),
    INVALID_PREVIEW_FILE_TYPE(400, "Preview file must be image or video", HttpStatus.BAD_REQUEST),
    INVALID_SOURCE_FILE_TYPE(400, "Source file type not supported", HttpStatus.BAD_REQUEST),
    FILE_ALREADY_DELIVERED(409, "This file has already been delivered to a customer and cannot be resold", HttpStatus.CONFLICT),
    ;

    private final int code;
    private final String message;
    private final HttpStatus httpStatus;

    ErrorCode(int code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

}
