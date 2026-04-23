package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.dto.request.SecurityLogRequest;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.service.SecurityLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal")
@RequiredArgsConstructor
public class InternalLogController {
    private final SecurityLogService securityLogService;

    @PostMapping("/logs")
    public ApiResponse<Void> createLog(@RequestBody SecurityLogRequest request) {
        securityLogService.saveLog(request);
        return ApiResponse.success(null);
    }
}
