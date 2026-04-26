package com.digitalasset.download_service.controller;

import com.digitalasset.download_service.dto.response.ApiResponse;
import com.digitalasset.download_service.repository.DownloadLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@Slf4j
@RestController
@RequestMapping("/api/v1/internal")
@RequiredArgsConstructor
public class InternalWatermarkController {
    private final DownloadLogRepository downloadLogRepository;

    @GetMapping("/check-file-hash")
    public Mono<ApiResponse<Boolean>> checkFileHash(@RequestParam String hash) {
        log.info("Internal request: check file hash exists: {}", hash);

        return downloadLogRepository.existsByDeliveredFileHash(hash)
                .map(exists -> ApiResponse.<Boolean>builder()
                        .code(HttpStatus.OK.value())
                        .message(exists ? "Hash already delivered" : "Hash not found")
                        .result(exists)
                        .build());
    }
}
