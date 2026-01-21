package com.digitalasset.auth_service.model;

public class BaseResponse<T> {
    private int status;
    private String message;
    private T data;

    public BaseResponse() {}

    public BaseResponse(int status, T data, String message) {
        this.status = status;
        this.data = data;
        this.message = message;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    public static <T> BaseResponse<T> success(T data) {
        return new BaseResponse<>(200, data, "OK");
    }

    public static <T> BaseResponse<T> success(T data, String message) {
        return new BaseResponse<>(200, data, message);
    }

    public static <T> BaseResponse<T> error(int status, String message) {
        return new BaseResponse<>(status, null, message);
    }
}
