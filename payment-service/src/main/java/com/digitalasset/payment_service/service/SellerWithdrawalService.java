package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.entity.WithdrawalRequest;
import com.digitalasset.payment_service.dto.response.WithdrawalResponse;
import com.digitalasset.payment_service.repository.WithdrawalRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SellerWithdrawalService {
    private final WithdrawalRequestRepository withdrawalRequestRepository;
    private final SellerActivityService sellerActivityService;

    @Transactional
    public WithdrawalResponse requestWithdrawal(UUID sellerId, WithdrawalRequest request) {
        log.info("Processing withdrawal request for seller: {}, amount: {}", sellerId, request.getAmount());

        // Kiểm tra số dư tối thiểu (giả sử tối thiểu 50,000 VND)
        if (request.getAmount().compareTo(new BigDecimal("50000")) < 0) {
            throw new IllegalArgumentException("Số tiền rút tối thiểu là 50,000 VND");
        }

        // Tạo withdrawal request
        WithdrawalRequest withdrawal = WithdrawalRequest.builder()
                .sellerId(sellerId)
                .amount(request.getAmount())
                .bankName(request.getBankName())
                .accountNumber(request.getAccountNumber())
                .accountName(request.getAccountName())
                .status("PENDING")
                .build();

        withdrawal = withdrawalRequestRepository.save(withdrawal);

        // Ghi log activity
        sellerActivityService.logWithdrawal(sellerId, withdrawal.getId(), request.getAmount(), "PENDING");

        return toResponse(withdrawal);
    }

    @Transactional(readOnly = true)
    public Page<WithdrawalResponse> getWithdrawalHistory(UUID sellerId, Pageable pageable) {
        log.info("Getting withdrawal history for seller: {}", sellerId);

        Page<WithdrawalRequest> withdrawals = withdrawalRequestRepository.findBySellerIdOrderByCreatedAtDesc(sellerId, pageable);
        return withdrawals.map(this::toResponse);
    }

    @Transactional
    public void updateWithdrawalStatus(UUID withdrawalId, String status, String transactionId, String failureReason) {
        WithdrawalRequest withdrawal = withdrawalRequestRepository.findById(withdrawalId)
                .orElseThrow(() -> new IllegalArgumentException("Withdrawal not found"));

        withdrawal.setStatus(status);
        if (transactionId != null) {
            withdrawal.setTransactionId(transactionId);
        }
        if (failureReason != null) {
            withdrawal.setFailureReason(failureReason);
        }
        if ("COMPLETED".equals(status)) {
            withdrawal.setCompletedAt(LocalDateTime.now());
        }

        withdrawalRequestRepository.save(withdrawal);

        // Ghi log activity
        sellerActivityService.logWithdrawal(withdrawal.getSellerId(), withdrawal.getId(),
                withdrawal.getAmount(), status);
    }

    private WithdrawalResponse toResponse(WithdrawalRequest withdrawal) {
        return WithdrawalResponse.builder()
                .id(withdrawal.getId())
                .amount(withdrawal.getAmount())
                .bankName(withdrawal.getBankName())
                .accountNumber(withdrawal.getAccountNumber())
                .accountName(withdrawal.getAccountName())
                .status(withdrawal.getStatus())
                .transactionId(withdrawal.getTransactionId())
                .createdAt(withdrawal.getCreatedAt())
                .completedAt(withdrawal.getCompletedAt())
                .build();
    }
}
