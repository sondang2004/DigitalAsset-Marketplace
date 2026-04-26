package com.digitalasset.product_service.client;

import com.digitalasset.product_service.dto.response.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "download-service", url = "${download-service.url}")
public interface DownloadServiceClient {
    @GetMapping("/api/v1/internal/check-file-hash")
    ApiResponse<Boolean> checkFileHash(@RequestParam("hash") String hash);
}
