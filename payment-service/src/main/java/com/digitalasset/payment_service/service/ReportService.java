package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.client.ProductServiceClient;
import com.digitalasset.payment_service.client.UserServiceClient;
import com.digitalasset.payment_service.domain.entity.Report;
import com.digitalasset.payment_service.domain.enums.ReportStatus;
import com.digitalasset.payment_service.dto.request.CreateReportRequest;
import com.digitalasset.payment_service.dto.response.AdminReportResponse;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.UserInfoResponse;
import com.digitalasset.payment_service.repository.ReportRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {
    private final ReportRepository reportRepository;
    private final UserServiceClient userServiceClient;
    private final ProductServiceClient productServiceClient;

    @Transactional(readOnly = true)
    public Page<AdminReportResponse> getAllPendingReports(Pageable pageable) {
        Page<Report> reports = reportRepository.findByStatus(ReportStatus.PENDING, pageable);
        return reports.map(this::convertToAdminResponse);
    }

    @Transactional
    public void createReport(String reporterUserId, String reporterEmail, CreateReportRequest request) {
        String targetUserEmail = null;
        String productName = null;

        // Lấy thông tin target user nếu có
        if (request.getTargetUserId() != null) {
            try {
                ApiResponse<UserInfoResponse> resp = userServiceClient.getUserInfo(UUID.fromString(request.getTargetUserId()));
                if (resp.getCode() == 200 && resp.getResult() != null) {
                    targetUserEmail = resp.getResult().getEmail();
                }
            } catch (Exception e) {
                log.warn("Cannot fetch target user email: {}", e.getMessage());
            }
        }

        // Lấy tên sản phẩm nếu có
        if (request.getProductId() != null) {
            try {
                var productResp = productServiceClient.getProduct(request.getProductId());
                if (productResp.getCode() == 200 && productResp.getResult() != null) {
                    productName = productResp.getResult().getTitle();
                }
            } catch (Exception e) {
                log.warn("Cannot fetch product name: {}", e.getMessage());
            }
        }

        Report report = Report.builder()
                .type(request.getType())
                .targetUserId(request.getTargetUserId())
                .targetUserEmail(targetUserEmail)
                .productId(request.getProductId())
                .productName(productName)
                .reason(request.getReason())
                .reporterUserId(reporterUserId)
                .reporterEmail(reporterEmail)
                .status(ReportStatus.PENDING)
                .build();
        reportRepository.save(report);
    }

    @Transactional
    public void resolveReport(UUID reportId, String adminId, String resolutionNote) {
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new RuntimeException("Report not found"));
        if (report.getStatus() != ReportStatus.PENDING) {
            throw new RuntimeException("Report already resolved");
        }
        report.setStatus(ReportStatus.RESOLVED);
        report.setResolvedBy(adminId);
        report.setResolutionNote(resolutionNote);
        report.setResolvedAt(LocalDateTime.now());
        reportRepository.save(report);
    }

    private AdminReportResponse convertToAdminResponse(Report report) {
        return AdminReportResponse.builder()
                .id(report.getId())
                .type(report.getType())
                .targetUserId(report.getTargetUserId())
                .targetUser(report.getTargetUserEmail())
                .productId(report.getProductId())
                .product(report.getProductName())
                .evidenceFileUrl(report.getEvidenceFileUrl())
                .reason(report.getReason())
                .reporterInfo(report.getReporterEmail())
                .status(report.getStatus().name())
                .createdAt(report.getCreatedAt())
                .build();
    }
}
