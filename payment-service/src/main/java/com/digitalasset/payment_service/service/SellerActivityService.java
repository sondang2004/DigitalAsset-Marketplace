package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.entity.SellerActivityLog;
import com.digitalasset.payment_service.dto.response.SellerActivityResponse;
import com.digitalasset.payment_service.repository.SellerActivityLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SellerActivityService {
    private final SellerActivityLogRepository activityLogRepository;

    @Transactional(readOnly = true)
    public Page<SellerActivityResponse> getSellerActivities(UUID sellerId, String type, Pageable pageable) {
        log.info("Getting activities for seller: {}, type: {}", sellerId, type);

        Page<SellerActivityLog> activities;
        if (type != null && !type.isEmpty()) {
            activities = activityLogRepository.findBySellerIdAndTypeOrderByCreatedAtDesc(sellerId, type, pageable);
        } else {
            activities = activityLogRepository.findBySellerIdOrderByCreatedAtDesc(sellerId, pageable);
        }

        return activities.map(this::toSellerActivityResponse);
    }

    private SellerActivityResponse toSellerActivityResponse(SellerActivityLog log) {
        return SellerActivityResponse.builder()
                .id(log.getId())
                .type(log.getType())
                .title(log.getTitle())
                .description(log.getDescription())
                .amount(log.getAmount())
                .status(log.getStatus())
                .referenceId(log.getReferenceId())
                .createdAt(log.getCreatedAt())
                .build();
    }

    @Transactional
    public void logNewOrder(UUID sellerId, UUID orderId, UUID productId, BigDecimal amount) {
        SellerActivityLog activityLog = SellerActivityLog.builder()
                .sellerId(sellerId)
                .type("ORDER")
                .title("Đơn hàng mới")
                .description("Có đơn hàng mới trị giá " + amount + " VNĐ")
                .amount(amount)
                .status("SUCCESS")
                .referenceId(orderId.toString())
                .build();
        activityLogRepository.save(activityLog);
        log.info("Logged new order activity for seller: {}", sellerId);
    }

    @Transactional
    public void logProductApproved(UUID sellerId, UUID productId, String productTitle) {
        SellerActivityLog activityLog = SellerActivityLog.builder()
                .sellerId(sellerId)
                .type("PRODUCT_APPROVED")
                .title("Sản phẩm được duyệt")
                .description("Sản phẩm '" + productTitle + "' đã được duyệt và hiển thị công khai")
                .status("SUCCESS")
                .referenceId(productId.toString())
                .build();
        activityLogRepository.save(activityLog);
        log.info("Logged product approved activity for seller: {}", sellerId);
    }

    @Transactional
    public void logNewReview(UUID sellerId, UUID productId, int rating, String comment) {
        SellerActivityLog activityLog = SellerActivityLog.builder()
                .sellerId(sellerId)
                .type("REVIEW")
                .title("Đánh giá mới")
                .description("Khách hàng đánh giá " + rating + " sao: " +
                        (comment != null && comment.length() > 50 ? comment.substring(0, 50) + "..." : comment))
                .status("SUCCESS")
                .referenceId(productId.toString())
                .build();
        activityLogRepository.save(activityLog);
        log.info("Logged new review activity for seller: {}", sellerId);
    }

    @Transactional
    public void logWithdrawal(UUID sellerId, UUID withdrawalId, BigDecimal amount, String status) {
        SellerActivityLog activityLog = SellerActivityLog.builder()
                .sellerId(sellerId)
                .type("WITHDRAWAL")
                .title("Yêu cầu rút tiền")
                .description("Yêu cầu rút " + amount + " VNĐ " +
                        ("COMPLETED".equals(status) ? "đã hoàn thành" : "đang xử lý"))
                .amount(amount)
                .status(status)
                .referenceId(withdrawalId.toString())
                .build();
        activityLogRepository.save(activityLog);
        log.info("Logged withdrawal activity for seller: {}", sellerId);
    }
}
