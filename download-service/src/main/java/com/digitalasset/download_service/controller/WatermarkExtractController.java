package com.digitalasset.download_service.controller;

import com.digitalasset.download_service.drm.ForensicExtractionService;
import com.digitalasset.download_service.dto.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/watermark")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class WatermarkExtractController {

    private final ForensicExtractionService extractionService;

    @PostMapping(value = "/extract", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Mono<ApiResponse<Map<String, Object>>> extractWatermark(@RequestPart("file") FilePart filePart) {
        return filePart.content()
                .map(dataBuffer -> {
                    byte[] bytes = new byte[dataBuffer.readableByteCount()];
                    dataBuffer.read(bytes);
                    return bytes;
                })
                .collectList()
                .map(list -> {
                    // Gộp các buffer lại
                    int total = list.stream().mapToInt(arr -> arr.length).sum();
                    byte[] full = new byte[total];
                    int pos = 0;
                    for (byte[] arr : list) {
                        System.arraycopy(arr, 0, full, pos, arr.length);
                        pos += arr.length;
                    }
                    String filename = filePart.filename();
                    var result = extractionService.extractIdentity(full, filename);
                    if (result == null) {
                        return ApiResponse.<Map<String, Object>>builder()
                                .code(HttpStatus.NOT_FOUND.value())
                                .message("No watermark found in file")
                                .build();
                    }
                    Map<String, Object> data = new HashMap<>();
                    data.put("userId", result.userId().toString());
                    data.put("productId", result.productId().toString());
                    data.put("timestamp", result.timestamp());
                    data.put("deviceFingerprint", result.deviceFingerprint());
                    data.put("originalFileHash", result.originalFileHash());
                    return ApiResponse.<Map<String, Object>>builder()
                            .code(HttpStatus.OK.value())
                            .message("Watermark extracted successfully")
                            .result(data)
                            .build();
                })
                .defaultIfEmpty(ApiResponse.<Map<String, Object>>builder()
                        .code(HttpStatus.BAD_REQUEST.value())
                        .message("File is empty")
                        .build());
    }
}