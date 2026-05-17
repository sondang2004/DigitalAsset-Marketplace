package com.digitalasset.download_service.controller;

import com.digitalasset.download_service.client.ProductServiceClient;
import com.digitalasset.download_service.client.UserServiceClient;
import com.digitalasset.download_service.drm.ForensicExtractionService;
import com.digitalasset.download_service.dto.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/watermark")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class WatermarkExtractController {

    private final ForensicExtractionService extractionService;
    private final UserServiceClient userServiceClient;
    private final ProductServiceClient productServiceClient;

    @PostMapping(value = "/extract", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Mono<ApiResponse<Map<String, Object>>> extractWatermark(@RequestPart("file") FilePart filePart) {
        return DataBufferUtils.join(filePart.content())
                .map(dataBuffer -> {
                    byte[] bytes = new byte[dataBuffer.readableByteCount()];
                    dataBuffer.read(bytes);
                    DataBufferUtils.release(dataBuffer);
                    return bytes;
                })
                .flatMap(fileBytes -> {
                    String filename = filePart.filename();
                    var extractionResult = extractionService.extractIdentity(fileBytes, filename);
                    if (extractionResult == null) {
                        return Mono.just(ApiResponse.<Map<String, Object>>builder()
                                .code(HttpStatus.NOT_FOUND.value())
                                .message("No watermark found in file")
                                .build());
                    }

                    Map<String, Object> data = new HashMap<>();
                    data.put("userId", extractionResult.userId().toString());
                    data.put("productId", extractionResult.productId().toString());
                    data.put("timestamp", extractionResult.timestamp());
                    data.put("deviceFingerprint", extractionResult.deviceFingerprint());
                    data.put("originalFileHash", extractionResult.originalFileHash());

                    UUID userId = extractionResult.userId();
                    UUID productId = extractionResult.productId();

                    // Gọi Feign blocking trên thread pool riêng, trả về Mono<String> không null
                    Mono<String> userEmailMono = Mono.fromCallable(() -> {
                                var response = userServiceClient.getUserInfo(userId);
                                if (response != null && response.getResult() != null) {
                                    return response.getResult().getEmail();
                                }
                                return "N/A";
                            })
                            .subscribeOn(Schedulers.boundedElastic())
                            .onErrorResume(e -> {
                                log.error("Failed to fetch user email for userId: {}", userId, e);
                                return Mono.just("N/A");
                            });

                    Mono<String> productNameMono = Mono.fromCallable(() -> {
                                var response = productServiceClient.getProduct(productId);
                                if (response != null && response.getResult() != null) {
                                    return response.getResult().getTitle();
                                }
                                return "N/A";
                            })
                            .subscribeOn(Schedulers.boundedElastic())
                            .onErrorResume(e -> {
                                log.error("Failed to fetch product name for productId: {}", productId, e);
                                return Mono.just("N/A");
                            });

                    return Mono.zip(userEmailMono, productNameMono)
                            .map(tuple -> {
                                data.put("userEmail", tuple.getT1());
                                data.put("productName", tuple.getT2());
                                return ApiResponse.<Map<String, Object>>builder()
                                        .code(HttpStatus.OK.value())
                                        .message("Watermark extracted successfully")
                                        .result(data)
                                        .build();
                            });
                })
                .switchIfEmpty(Mono.just(ApiResponse.<Map<String, Object>>builder()
                        .code(HttpStatus.BAD_REQUEST.value())
                        .message("File is empty")
                        .build()));
    }
}