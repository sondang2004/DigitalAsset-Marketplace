package com.digitalasset.user_service.internal.dto;

import lombok.Data;

@Data
public class UserContextRequest {
    private String userId;
    private String deviceHash;
    private String ip;
    private String action;
}
