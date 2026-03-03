package com.digitalasset.user_service.exception;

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
    REQUEST_ALREADY_EXISTS(409, "Request already exists", HttpStatus.CONFLICT),
    REQUEST_NOT_FOUND(404, "Request not found", HttpStatus.NOT_FOUND),
    REQUEST_ALREADY_PROCESSED(409, "Request already processed", HttpStatus.CONFLICT),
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
