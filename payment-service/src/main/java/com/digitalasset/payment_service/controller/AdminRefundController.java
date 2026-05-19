package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.domain.enums.RefundStatus;
import com.digitalasset.payment_service.dto.request.RejectRefundRequest;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.RefundRequestResponse;
import com.digitalasset.payment_service.service.RefundAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/refunds")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ADMIN')")
@Tag(name = "Admin Refund API")
public class AdminRefundController {

    private final RefundAdminService refundAdminService;

    @GetMapping
    @Operation(summary = "Lấy danh sách yêu cầu hoàn tiền theo trạng thái")
    public ApiResponse<Page<RefundRequestResponse>> getRefunds(
            @RequestParam(required = false) RefundStatus status,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20) Pageable pageable) {
        Page<RefundRequestResponse> refunds = refundAdminService.getRefunds(status, search, pageable);
        return ApiResponse.success(refunds);
    }

    @PostMapping("/{refundId}/approve")
    public ApiResponse<Void> approveRefund(@PathVariable UUID refundId, @AuthenticationPrincipal Jwt jwt) {
        String adminId = jwt.getSubject();
        refundAdminService.approveRefund(refundId, adminId);
        return ApiResponse.<Void>builder()
                .code(200)
                .message("Refund approved and processed")
                .result(null)
                .build();
    }

    @PostMapping("/{refundId}/reject")
    public ApiResponse<Void> rejectRefund(
            @PathVariable UUID refundId,
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody @Valid RejectRefundRequest request) {
        String adminId = jwt.getSubject();
        String reason = request.getReason() != null ? request.getReason() : "No reason provided";
        refundAdminService.rejectRefund(refundId, adminId, reason);
        return ApiResponse.<Void>builder()
                .code(200)
                .message("Refund rejected")
                .result(null)
                .build();
    }
}