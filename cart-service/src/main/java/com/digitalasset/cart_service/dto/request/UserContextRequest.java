package com.digitalasset.cart_service.dto.request;

import lombok.Data;

@Data
public class UserContextRequest {
    private String userId;
    private String deviceHash;
    private String ip;
    private String action;
}
