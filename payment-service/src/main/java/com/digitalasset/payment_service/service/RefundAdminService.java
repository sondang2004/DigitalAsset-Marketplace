package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.client.UserServiceClient;
import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.Payment;
import com.digitalasset.payment_service.domain.entity.RefundRequest;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.domain.enums.PaymentStatus;
import com.digitalasset.payment_service.domain.enums.RefundStatus;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.RefundRequestResponse;
import com.digitalasset.payment_service.dto.response.UserInfoResponse;
import com.digitalasset.payment_service.repository.OrderRepository;
import com.digitalasset.payment_service.repository.PaymentRepository;
import com.digitalasset.payment_service.repository.RefundRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefundAdminService {

    private final RefundRequestRepository refundRequestRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final StripeIntegrationService stripeIntegrationService;
    private final UserServiceClient userServiceClient;

    public Page<RefundRequestResponse> getRefunds(RefundStatus status, String search, Pageable pageable) {
        Page<RefundRequest> refunds;
        if (status == null) {
            refunds = refundRequestRepository.findAll(pageable);
        } else {
            refunds = refundRequestRepository.findByStatus(status, pageable);
        }
        if (search != null && !search.isBlank()) {

            refunds = new PageImpl<>(
                refunds.getContent().stream()
                        .filter(r -> r.getOrder().getId().toString().contains(search)
                                || r.getUserId().contains(search)
                                || (r.getOrder().getUserId().contains(search)))
                        .collect(Collectors.toList()),
                pageable,
                refunds.getTotalElements()
            );
        }
        return refunds.map(this::toResponse);
    }

    @Transactional
    public void approveRefund(UUID refundId, String adminId) {
        RefundRequest refundRequest = refundRequestRepository.findById(refundId)
                .orElseThrow(() -> new IllegalArgumentException("Refund request not found"));
        if (refundRequest.getStatus() != RefundStatus.PENDING) {
            throw new IllegalStateException("Refund request already processed");
        }

        Order order = refundRequest.getOrder();
        if (order.getStatus() != OrderStatus.PAID) {
            throw new IllegalStateException("Order is not in refundable state");
        }

        Payment payment = paymentRepository.findByOrderId(order.getId())
                .orElseThrow(() -> new IllegalStateException("Payment not found"));

        // Gọi Stripe refund
        stripeIntegrationService.refundPayment(payment.getProviderTransactionId(), order.getTotalAmount(), refundRequest.getReason());

        // Cập nhật trạng thái
        order.setStatus(OrderStatus.REFUNDED);
        orderRepository.save(order);

        payment.setStatus(PaymentStatus.REFUNDED);
        paymentRepository.save(payment);

        refundRequest.setStatus(RefundStatus.APPROVED);
        refundRequest.setResolvedAt(LocalDateTime.now());
        refundRequest.setResolvedBy(adminId);
        refundRequestRepository.save(refundRequest);

        log.info("Refund approved by admin {} for refundId {}", adminId, refundId);
    }

    @Transactional
    public void rejectRefund(UUID refundId, String adminId, String rejectionReason) {
        RefundRequest refundRequest = refundRequestRepository.findById(refundId)
                .orElseThrow(() -> new IllegalArgumentException("Refund request not found"));
        if (refundRequest.getStatus() != RefundStatus.PENDING) {
            throw new IllegalStateException("Refund request already processed");
        }

        refundRequest.setStatus(RefundStatus.REJECTED);
        refundRequest.setResolutionNote(rejectionReason);
        refundRequest.setResolvedBy(adminId);
        refundRequest.setResolvedAt(LocalDateTime.now());
        refundRequestRepository.save(refundRequest);

        log.info("Refund rejected by admin {} for refundId {}, reason: {}", adminId, refundId, rejectionReason);
    }

    private RefundRequestResponse toResponse(RefundRequest request) {
        Order order = request.getOrder();
        String userEmail = null;
        String userName = null;
        try {
            ApiResponse<UserInfoResponse> userResp = userServiceClient.getUserInfo(UUID.fromString(order.getUserId()));
            if (userResp != null && userResp.getCode() == 200 && userResp.getResult() != null) {
                userEmail = userResp.getResult().getEmail();
                userName = userResp.getResult().getFirstName() + " " + userResp.getResult().getLastName();
            }
        } catch (Exception e) {
            log.warn("Cannot fetch user info for userId {}", order.getUserId());
        }
        return RefundRequestResponse.builder()
                .id(request.getId())
                .orderId(order.getId())
                .userId(order.getUserId())
                .userEmail(userEmail)
                .userName(userName)
                .orderAmount(order.getTotalAmount())
                .reason(request.getReason())
                .status(request.getStatus())
                .requestedAt(request.getRequestedAt())
                .resolutionNote(request.getResolutionNote())
                .resolvedBy(request.getResolvedBy())
                .build();
    }
}