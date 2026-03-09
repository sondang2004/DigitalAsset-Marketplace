package com.digitalasset.download_service.exception;

import com.digitalasset.download_service.dto.response.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import reactor.core.publisher.Mono;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(RuntimeException.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleRuntimeException(RuntimeException ex) {
        log.error("Internal Runtime Error: ", ex);

        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
        String message = ex.getMessage();

        if (message.contains("Access Denied")) {
            status = HttpStatus.FORBIDDEN;
        } else if (message.contains("Account Suspended") || message.contains("Download Blocked")) {
            status = HttpStatus.TOO_MANY_REQUESTS;
        } else if (message.contains("not found")) {
            status = HttpStatus.NOT_FOUND;
        }

        ApiResponse<Void> response = ApiResponse.<Void>builder()
                .code(status.value())
                .message(message)
                .build();

        return Mono.just(new ResponseEntity<>(response, status));
    }

    @ExceptionHandler(Exception.class)
    public Mono<ResponseEntity<ApiResponse<Void>>> handleGeneralException(Exception ex) {
        log.error("Unhandled Exception: ", ex);
        ApiResponse<Void> response = ApiResponse.<Void>builder()
                .code(500)
                .message("An unexpected error occurred.")
                .build();
        return Mono.just(new ResponseEntity<>(response, HttpStatus.INTERNAL_SERVER_ERROR));
    }
}
