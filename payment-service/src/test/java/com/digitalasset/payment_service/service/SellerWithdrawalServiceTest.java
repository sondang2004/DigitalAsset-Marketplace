package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.entity.WithdrawalRequest;
import com.digitalasset.payment_service.dto.response.WithdrawalResponse;
import com.digitalasset.payment_service.repository.WithdrawalRequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerWithdrawalServiceTest {

    @Mock
    private WithdrawalRequestRepository withdrawalRequestRepository;

    @Mock
    private SellerActivityService sellerActivityService;

    @InjectMocks
    private SellerWithdrawalService sellerWithdrawalService;

    private final UUID sellerId = UUID.randomUUID();

    @Test
    void requestWithdrawal_WhenAmountIsValid_ShouldCreatePendingWithdrawal() {
        WithdrawalRequest request = WithdrawalRequest.builder()
                .amount(new BigDecimal("50000"))
                .bankName("Bank")
                .accountNumber("123456")
                .accountName("Seller")
                .build();
        when(withdrawalRequestRepository.save(any(WithdrawalRequest.class))).thenAnswer(invocation -> {
            WithdrawalRequest withdrawal = invocation.getArgument(0);
            withdrawal.setId(UUID.randomUUID());
            return withdrawal;
        });

        WithdrawalResponse response = sellerWithdrawalService.requestWithdrawal(sellerId, request);

        assertThat(response.getAmount()).isEqualByComparingTo("50000");
        assertThat(response.getStatus()).isEqualTo("PENDING");
        verify(withdrawalRequestRepository).save(argThat(withdrawal ->
                sellerId.equals(withdrawal.getSellerId()) && "PENDING".equals(withdrawal.getStatus())));
        verify(sellerActivityService).logWithdrawal(eq(sellerId), any(UUID.class), eq(new BigDecimal("50000")), eq("PENDING"));
    }

    @Test
    void requestWithdrawal_WhenAmountBelowMinimum_ShouldThrow() {
        WithdrawalRequest request = WithdrawalRequest.builder()
                .amount(new BigDecimal("49999"))
                .build();

        assertThatThrownBy(() -> sellerWithdrawalService.requestWithdrawal(sellerId, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("50,000");

        verify(withdrawalRequestRepository, never()).save(any());
        verify(sellerActivityService, never()).logWithdrawal(any(), any(), any(), any());
    }

    @Test
    void getWithdrawalHistory_ShouldReturnMappedPage() {
        WithdrawalRequest withdrawal = WithdrawalRequest.builder()
                .id(UUID.randomUUID())
                .sellerId(sellerId)
                .amount(new BigDecimal("75000"))
                .status("PENDING")
                .build();
        PageRequest pageable = PageRequest.of(0, 10);
        when(withdrawalRequestRepository.findBySellerIdOrderByCreatedAtDesc(sellerId, pageable))
                .thenReturn(new PageImpl<>(List.of(withdrawal)));

        Page<WithdrawalResponse> result = sellerWithdrawalService.getWithdrawalHistory(sellerId, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getAmount()).isEqualByComparingTo("75000");
    }

    @Test
    void updateWithdrawalStatus_WhenCompleted_ShouldSetCompletedAtAndLogActivity() {
        UUID withdrawalId = UUID.randomUUID();
        WithdrawalRequest withdrawal = WithdrawalRequest.builder()
                .id(withdrawalId)
                .sellerId(sellerId)
                .amount(new BigDecimal("80000"))
                .status("PENDING")
                .build();
        when(withdrawalRequestRepository.findById(withdrawalId)).thenReturn(Optional.of(withdrawal));

        sellerWithdrawalService.updateWithdrawalStatus(withdrawalId, "COMPLETED", "txn-123", null);

        assertThat(withdrawal.getStatus()).isEqualTo("COMPLETED");
        assertThat(withdrawal.getTransactionId()).isEqualTo("txn-123");
        assertThat(withdrawal.getCompletedAt()).isNotNull();
        verify(withdrawalRequestRepository).save(withdrawal);
        verify(sellerActivityService).logWithdrawal(sellerId, withdrawalId, new BigDecimal("80000"), "COMPLETED");
    }

    @Test
    void updateWithdrawalStatus_WhenNotFound_ShouldThrow() {
        UUID withdrawalId = UUID.randomUUID();
        when(withdrawalRequestRepository.findById(withdrawalId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> sellerWithdrawalService.updateWithdrawalStatus(withdrawalId, "FAILED", null, "Rejected"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Withdrawal not found");
    }
}
