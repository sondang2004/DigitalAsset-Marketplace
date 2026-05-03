package com.digitalasset.user_service.service;

import com.digitalasset.user_service.dto.request.BecomeSellerRequest;
import com.digitalasset.user_service.dto.response.BecomeSellerResponse;
import com.digitalasset.user_service.entity.SellerRequest;
import com.digitalasset.user_service.entity.SellerStatus;
import com.digitalasset.user_service.exception.AppException;
import com.digitalasset.user_service.exception.ErrorCode;
import com.digitalasset.user_service.repository.SellerRequestRepository;
import com.digitalasset.user_service.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SellerRequestService {
    private final SellerRequestRepository sellerRequestRepository;
    private final UserRepository userRepository;
    private final KeycloakAdminService keycloakAdminService;

    @Transactional
    public void createRequest(String userId, String username, String email, BecomeSellerRequest request){
        boolean exists = sellerRequestRepository.existsByUserIdAndStatus(userId, SellerStatus.PENDING);
        if(exists){
            throw new AppException(ErrorCode.REQUEST_ALREADY_EXISTS);
        }
        SellerRequest sellerRequest = SellerRequest.builder()
                .userId(userId)
                .username(username)
                .email(email)
                .reason(request.getReason())
                .phoneNumber(request.getPhoneNumber())
                .businessName(request.getBusinessName())
                .bankAccount(request.getBankAccount())
                .acceptedTerms(request.getAcceptedTerms())
                .status(SellerStatus.PENDING)
                .build();
        sellerRequestRepository.save(sellerRequest);
        log.info("Seller request created for user: {}", userId);
    }

    @Transactional
    public void approveRequest(UUID requestId, String adminId){
        SellerRequest sellerRequest = sellerRequestRepository.findById(requestId)
                .orElseThrow(() -> new AppException(ErrorCode.REQUEST_NOT_FOUND));
        if(sellerRequest.getStatus() != SellerStatus.PENDING){
            throw new AppException(ErrorCode.REQUEST_ALREADY_PROCESSED);
        }
        //Gán role
        keycloakAdminService.addRoleToUser(sellerRequest.getUserId(), "SELLER");
        sellerRequest.setStatus(SellerStatus.APPROVED);
        sellerRequest.setReviewedBy(adminId);
        sellerRequest.setReviewedAt(LocalDateTime.now());
        sellerRequestRepository.save(sellerRequest);
    }

    @Transactional
    public void rejectRequest(UUID requestId, String adminId, String rejectionReason){
        SellerRequest sellerRequest = sellerRequestRepository.findById(requestId)
                .orElseThrow(() -> new AppException(ErrorCode.REQUEST_NOT_FOUND));
        if(sellerRequest.getStatus() != SellerStatus.PENDING){
            throw new AppException(ErrorCode.REQUEST_ALREADY_PROCESSED);
        }
        sellerRequest.setStatus(SellerStatus.REJECTED);
        sellerRequest.setReviewedBy(adminId);
        sellerRequest.setReviewedAt(LocalDateTime.now());
        sellerRequest.setReason(rejectionReason);
        sellerRequestRepository.save(sellerRequest);
    }

    public List<BecomeSellerResponse> getPendingRequests(){
        return sellerRequestRepository.findByStatus(SellerStatus.PENDING)
                .stream()
                .map(BecomeSellerResponse::fromEntity)
                .collect(Collectors.toList());
    }
    public SellerRequest getRequestByUser(String userId){
        return sellerRequestRepository.findByUserIdAndStatus(userId, SellerStatus.PENDING)
                .orElse(null);
    }

    public boolean hasPendingRequest(String userId){
        return sellerRequestRepository.existsByUserIdAndStatus(userId, SellerStatus.PENDING);
    }
}
