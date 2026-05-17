package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.client.ProductServiceClient;
import com.digitalasset.payment_service.client.UserServiceClient;
import com.digitalasset.payment_service.domain.entity.LicenseKey;
import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.entity.Report;
import com.digitalasset.payment_service.domain.enums.LicenseStatus;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.domain.enums.ReportStatus;
import com.digitalasset.payment_service.dto.external.ProductResponse;
import com.digitalasset.payment_service.dto.request.CreateReportRequest;
import com.digitalasset.payment_service.dto.response.AdminReportResponse;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.OrderHistory;
import com.digitalasset.payment_service.dto.response.UserInfoResponse;
import com.digitalasset.payment_service.repository.OrderRepository;
import com.digitalasset.payment_service.repository.ReportRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportAndHistoryServiceTest {

    @Mock
    private ReportRepository reportRepository;

    @Mock
    private UserServiceClient userServiceClient;

    @Mock
    private ProductServiceClient productServiceClient;

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private ReportService reportService;

    @InjectMocks
    private OrderHistoryService orderHistoryService;

    @Test
    void createReport_ShouldEnrichTargetUserAndProductWhenAvailable() {
        UUID targetUserId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        CreateReportRequest request = new CreateReportRequest();
        request.setType("COPYRIGHT");
        request.setTargetUserId(targetUserId.toString());
        request.setProductId(productId);
        request.setReason("Copied asset");
        when(userServiceClient.getUserInfo(targetUserId)).thenReturn(ApiResponse.success(UserInfoResponse.builder()
                .email("target@example.com")
                .build()));
        ProductResponse product = new ProductResponse();
        product.setTitle("Asset Pack");
        when(productServiceClient.getProduct(productId)).thenReturn(ApiResponse.success(product));

        reportService.createReport("reporter-123", "reporter@example.com", request);

        ArgumentCaptor<Report> captor = ArgumentCaptor.forClass(Report.class);
        verify(reportRepository).save(captor.capture());
        Report saved = captor.getValue();
        assertThat(saved.getStatus()).isEqualTo(ReportStatus.PENDING);
        assertThat(saved.getTargetUserEmail()).isEqualTo("target@example.com");
        assertThat(saved.getProductName()).isEqualTo("Asset Pack");
        assertThat(saved.getReporterEmail()).isEqualTo("reporter@example.com");
    }

    @Test
    void createReport_WhenExternalClientsFail_ShouldStillSaveReport() {
        UUID targetUserId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        CreateReportRequest request = new CreateReportRequest();
        request.setType("SPAM");
        request.setTargetUserId(targetUserId.toString());
        request.setProductId(productId);
        request.setReason("Spam content");
        when(userServiceClient.getUserInfo(targetUserId)).thenThrow(new RuntimeException("user down"));
        when(productServiceClient.getProduct(productId)).thenThrow(new RuntimeException("product down"));

        reportService.createReport("reporter-123", "reporter@example.com", request);

        ArgumentCaptor<Report> captor = ArgumentCaptor.forClass(Report.class);
        verify(reportRepository).save(captor.capture());
        assertThat(captor.getValue().getTargetUserEmail()).isNull();
        assertThat(captor.getValue().getProductName()).isNull();
    }

    @Test
    void getAllPendingReports_ShouldMapAdminResponses() {
        Report report = Report.builder()
                .id(UUID.randomUUID())
                .type("COPYRIGHT")
                .targetUserId("target-123")
                .targetUserEmail("target@example.com")
                .productId(UUID.randomUUID())
                .productName("Asset Pack")
                .evidenceFileUrl("evidence.png")
                .reason("Copied")
                .reporterEmail("reporter@example.com")
                .status(ReportStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .build();
        PageRequest pageable = PageRequest.of(0, 10);
        when(reportRepository.findByStatus(ReportStatus.PENDING, pageable)).thenReturn(new PageImpl<>(List.of(report)));

        Page<AdminReportResponse> result = reportService.getAllPendingReports(pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getTargetUser()).isEqualTo("target@example.com");
        assertThat(result.getContent().get(0).getProduct()).isEqualTo("Asset Pack");
    }

    @Test
    void resolveReport_ShouldMarkReportResolved() {
        UUID reportId = UUID.randomUUID();
        Report report = Report.builder().id(reportId).status(ReportStatus.PENDING).build();
        when(reportRepository.findById(reportId)).thenReturn(Optional.of(report));

        reportService.resolveReport(reportId, "admin-123", "Handled");

        assertThat(report.getStatus()).isEqualTo(ReportStatus.RESOLVED);
        assertThat(report.getResolvedBy()).isEqualTo("admin-123");
        assertThat(report.getResolutionNote()).isEqualTo("Handled");
        assertThat(report.getResolvedAt()).isNotNull();
        verify(reportRepository).save(report);
    }

    @Test
    void resolveReport_WhenNotFoundOrAlreadyResolved_ShouldThrow() {
        UUID missingId = UUID.randomUUID();
        UUID resolvedId = UUID.randomUUID();
        when(reportRepository.findById(missingId)).thenReturn(Optional.empty());
        when(reportRepository.findById(resolvedId)).thenReturn(Optional.of(Report.builder()
                .id(resolvedId)
                .status(ReportStatus.RESOLVED)
                .build()));

        assertThatThrownBy(() -> reportService.resolveReport(missingId, "admin", "note"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Report not found");
        assertThatThrownBy(() -> reportService.resolveReport(resolvedId, "admin", "note"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("already resolved");
    }

    @Test
    void getOrderHistory_WhenNoOrderIds_ShouldReturnEmptyPage() {
        PageRequest pageable = PageRequest.of(0, 10, org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt"));
        when(orderRepository.findOrderIdsByUserId("user-123", pageable)).thenReturn(Page.empty(pageable));

        Page<OrderHistory> result = orderHistoryService.getOrderHistory("user-123", 0, 10);

        assertThat(result).isEmpty();
        verify(orderRepository, never()).findAllWithItemsByIds(anyList());
    }

    @Test
    void getOrderHistory_ShouldPreserveOrderIdPageOrderAndMapItemsAndLicenses() {
        UUID firstOrderId = UUID.randomUUID();
        UUID missingOrderId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Order order = Order.builder()
                .id(firstOrderId)
                .userId("user-123")
                .status(OrderStatus.PAID)
                .totalAmount(new BigDecimal("110000"))
                .createdAt(LocalDateTime.now())
                .build();
        OrderItem item = OrderItem.builder()
                .order(order)
                .productId(productId)
                .sellerId(UUID.randomUUID())
                .productName("Asset Pack")
                .priceAtPurchase(new BigDecimal("100000"))
                .quantity(1)
                .build();
        item.setLicenseKey(LicenseKey.builder()
                .orderItem(item)
                .productId(productId)
                .userId("user-123")
                .keyString("AAAAA-BBBBB-CCCCC-DDDDD-EEEEE")
                .status(LicenseStatus.ACTIVE)
                .build());
        order.setItems(List.of(item));
        PageRequest pageable = PageRequest.of(0, 10, org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt"));
        when(orderRepository.findOrderIdsByUserId("user-123", pageable))
                .thenReturn(new PageImpl<>(List.of(firstOrderId, missingOrderId), pageable, 2));
        when(orderRepository.findAllWithItemsByIds(List.of(firstOrderId, missingOrderId))).thenReturn(List.of(order));

        Page<OrderHistory> result = orderHistoryService.getOrderHistory("user-123", 0, 10);

        assertThat(result.getContent()).hasSize(1);
        OrderHistory history = result.getContent().get(0);
        assertThat(history.getId()).isEqualTo(firstOrderId);
        assertThat(history.getItems()).hasSize(1);
        assertThat(history.getLicenses()).hasSize(1);
        assertThat(history.getTotalItems()).isEqualTo(1);
    }
}
