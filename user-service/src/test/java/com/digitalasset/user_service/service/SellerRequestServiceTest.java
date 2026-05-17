package com.digitalasset.user_service.service;

import com.digitalasset.user_service.dto.request.BecomeSellerRequest;
import com.digitalasset.user_service.dto.response.BecomeSellerResponse;
import com.digitalasset.user_service.entity.SellerRequest;
import com.digitalasset.user_service.entity.SellerStatus;
import com.digitalasset.user_service.exception.AppException;
import com.digitalasset.user_service.exception.ErrorCode;
import com.digitalasset.user_service.repository.SellerRequestRepository;
import com.digitalasset.user_service.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerRequestServiceTest {

    @Mock
    private SellerRequestRepository sellerRequestRepository;

    @Mock
    private KeycloakAdminService keycloakAdminService;

    @Mock
    private UserRepository userRepository; // không dùng nhưng cần mock để inject

    @InjectMocks
    private SellerRequestService sellerRequestService;

    private final String userId = "user123";
    private final String username = "seller";
    private final String email = "seller@ex.com";
    private final UUID requestId = UUID.randomUUID();
    private final String adminId = "admin123";

    @Test
    void createRequest_ShouldSaveWhenNoPending() {
        BecomeSellerRequest request = new BecomeSellerRequest();
        request.setReason("Want to sell");
        request.setPhoneNumber("0123456789");
        request.setBusinessName("My Shop");
        request.setBankAccount(Map.of("bankName", "VCB"));
        request.setAcceptedTerms(true);

        when(sellerRequestRepository.existsByUserIdAndStatus(userId, SellerStatus.PENDING)).thenReturn(false);

        sellerRequestService.createRequest(userId, username, email, request);

        ArgumentCaptor<SellerRequest> captor = ArgumentCaptor.forClass(SellerRequest.class);
        verify(sellerRequestRepository).save(captor.capture());
        SellerRequest saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo(userId);
        assertThat(saved.getStatus()).isEqualTo(SellerStatus.PENDING);
        assertThat(saved.getBankAccount()).containsEntry("bankName", "VCB");
    }

    @Test
    void createRequest_WhenPendingExists_ShouldThrow() {
        when(sellerRequestRepository.existsByUserIdAndStatus(userId, SellerStatus.PENDING)).thenReturn(true);
        assertThatThrownBy(() -> sellerRequestService.createRequest(userId, username, email, new BecomeSellerRequest()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REQUEST_ALREADY_EXISTS);
    }

    @Test
    void approveRequest_ShouldUpdateStatusAndAddRole() {
        SellerRequest request = SellerRequest.builder()
                .id(requestId)
                .userId(userId)
                .status(SellerStatus.PENDING)
                .build();
        when(sellerRequestRepository.findById(requestId)).thenReturn(Optional.of(request));

        sellerRequestService.approveRequest(requestId, adminId);

        assertThat(request.getStatus()).isEqualTo(SellerStatus.APPROVED);
        assertThat(request.getReviewedBy()).isEqualTo(adminId);
        assertThat(request.getReviewedAt()).isNotNull();
        verify(keycloakAdminService).addRoleToUser(userId, "SELLER");
        verify(sellerRequestRepository).save(request);
    }

    @Test
    void approveRequest_WhenNotFound_ShouldThrow() {
        when(sellerRequestRepository.findById(requestId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> sellerRequestService.approveRequest(requestId, adminId))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.REQUEST_NOT_FOUND);
    }

    @Test
    void rejectRequest_ShouldUpdateStatusAndReason() {
        SellerRequest request = SellerRequest.builder()
                .id(requestId)
                .status(SellerStatus.PENDING)
                .build();
        when(sellerRequestRepository.findById(requestId)).thenReturn(Optional.of(request));
        String reason = "Not qualified";
        sellerRequestService.rejectRequest(requestId, adminId, reason);
        assertThat(request.getStatus()).isEqualTo(SellerStatus.REJECTED);
        assertThat(request.getReason()).isEqualTo(reason);
        assertThat(request.getReviewedBy()).isEqualTo(adminId);
        verify(sellerRequestRepository).save(request);
    }

    @Test
    void getPendingRequests_ShouldReturnList() {
        SellerRequest req = SellerRequest.builder()
                .id(requestId).userId(userId).username(username).email(email)
                .status(SellerStatus.PENDING).build();
        when(sellerRequestRepository.findByStatus(SellerStatus.PENDING)).thenReturn(List.of(req));
        List<BecomeSellerResponse> result = sellerRequestService.getPendingRequests();
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getUserId()).isEqualTo(userId);
    }

    @Test
    void hasPendingRequest_ShouldReturnTrue() {
        when(sellerRequestRepository.existsByUserIdAndStatus(userId, SellerStatus.PENDING)).thenReturn(true);
        boolean result = sellerRequestService.hasPendingRequest(userId);
        assertThat(result).isTrue();
    }
}