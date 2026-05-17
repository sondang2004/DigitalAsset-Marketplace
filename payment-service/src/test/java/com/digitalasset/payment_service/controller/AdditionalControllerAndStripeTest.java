package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.client.CartServiceClient;
import com.digitalasset.payment_service.client.ProductServiceClient;
import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.entity.Payment;
import com.digitalasset.payment_service.domain.entity.Report;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.domain.enums.PaymentStatus;
import com.digitalasset.payment_service.domain.enums.ReportStatus;
import com.digitalasset.payment_service.dto.external.ProductResponse;
import com.digitalasset.payment_service.dto.request.CreatePaymentRequest;
import com.digitalasset.payment_service.dto.request.CreateReportRequest;
import com.digitalasset.payment_service.dto.request.SecurityLogRequest;
import com.digitalasset.payment_service.dto.response.AdminLogsSummary;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.PaymentIntentResponse;
import com.digitalasset.payment_service.dto.response.TopProductResponse;
import com.digitalasset.payment_service.exception.AppException;
import com.digitalasset.payment_service.exception.ErrorCode;
import com.digitalasset.payment_service.repository.OrderRepository;
import com.digitalasset.payment_service.repository.PaymentRepository;
import com.digitalasset.payment_service.repository.ReportRepository;
import com.digitalasset.payment_service.service.AdminRevenueService;
import com.digitalasset.payment_service.service.FileStorageService;
import com.digitalasset.payment_service.service.IdempotencyService;
import com.digitalasset.payment_service.service.LicenseGeneratorService;
import com.digitalasset.payment_service.service.OrderHistoryService;
import com.digitalasset.payment_service.service.ReportService;
import com.digitalasset.payment_service.service.RevenueDistributionService;
import com.digitalasset.payment_service.service.SecurityLogService;
import com.digitalasset.payment_service.service.SellerActivityService;
import com.digitalasset.payment_service.service.SellerOrderService;
import com.digitalasset.payment_service.service.SellerStatsUpdateService;
import com.digitalasset.payment_service.service.SellerTopProductsService;
import com.digitalasset.payment_service.service.StripeIntegrationService;
import com.digitalasset.payment_service.service.TopProductsService;
import com.stripe.Stripe;
import com.stripe.model.PaymentIntent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdditionalControllerAndStripeTest {

    @Mock private ReportService reportService;
    @Mock private ReportRepository reportRepository;
    @Mock private FileStorageService fileStorageService;
    @Mock private ProductServiceClient productServiceClient;
    @Mock private OrderHistoryService orderHistoryService;
    @Mock private SellerOrderService sellerOrderService;
    @Mock private SellerActivityService sellerActivityService;
    @Mock private SellerTopProductsService sellerTopProductsService;
    @Mock private TopProductsService topProductsService;
    @Mock private StripeIntegrationService stripeIntegrationService;
    @Mock private OrderRepository orderRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private SecurityLogService securityLogService;
    @Mock private AdminRevenueService adminRevenueService;
    @Mock private LicenseGeneratorService licenseGeneratorService;
    @Mock private RevenueDistributionService revenueDistributionService;
    @Mock private SellerStatsUpdateService sellerStatsUpdateService;
    @Mock private IdempotencyService idempotencyService;
    @Mock private CartServiceClient cartServiceClient;
    @Mock private Jwt jwt;

    @Test
    void reportController_ShouldCreateReportAndLeakReportAndReturnEvidence() throws Exception {
        ReportController controller = new ReportController(reportService, reportRepository, fileStorageService, productServiceClient);
        UUID productId = UUID.randomUUID();
        CreateReportRequest createRequest = new CreateReportRequest();
        createRequest.setType("COPYRIGHT");
        createRequest.setProductId(productId);
        createRequest.setReason("stolen");
        when(jwt.getSubject()).thenReturn("user-123");
        when(jwt.getClaim("email")).thenReturn("user@example.com");

        ApiResponse<Void> created = controller.createReport(jwt, createRequest);

        assertThat(created.getCode()).isEqualTo(200);
        verify(reportService).createReport("user-123", "user@example.com", createRequest);

        ProductResponse product = new ProductResponse();
        product.setTitle("Asset Pack");
        when(productServiceClient.getProduct(productId)).thenReturn(ApiResponse.<ProductResponse>builder()
                .code(200)
                .result(product)
                .build());
        when(fileStorageService.storeEvidenceFile(any(), any())).thenReturn("C:/tmp/evidence.png");
        MockMultipartFile file = new MockMultipartFile("file", "proof.png", "image/png", "proof".getBytes());

        ApiResponse<Void> leak = controller.reportLeak(jwt, productId, file, "leaked");

        assertThat(leak.getCode()).isEqualTo(200);
        ArgumentCaptor<Report> reportCaptor = ArgumentCaptor.forClass(Report.class);
        verify(reportRepository).save(reportCaptor.capture());
        assertThat(reportCaptor.getValue().getProductName()).isEqualTo("Asset Pack");
        assertThat(reportCaptor.getValue().getStatus()).isEqualTo(ReportStatus.PENDING);

        Path evidence = Files.createTempFile("evidence-", ".txt");
        UUID reportId = UUID.randomUUID();
        when(reportRepository.findById(reportId)).thenReturn(Optional.of(Report.builder().evidenceFileUrl(evidence.toString()).build()));

        ResponseEntity<?> evidenceResponse = controller.getEvidence(reportId);

        assertThat(evidenceResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(evidenceResponse.getHeaders().getFirst("Content-Disposition")).contains(evidence.getFileName().toString());
    }

    @Test
    void reportController_ShouldHandleMissingProductNameAndMissingEvidence() throws Exception {
        ReportController controller = new ReportController(reportService, reportRepository, fileStorageService, productServiceClient);
        UUID productId = UUID.randomUUID();
        when(jwt.getSubject()).thenReturn("seller-123");
        when(jwt.getClaim("email")).thenReturn("seller@example.com");
        when(productServiceClient.getProduct(productId)).thenThrow(new RuntimeException("product down"));
        when(fileStorageService.storeEvidenceFile(any(), any())).thenReturn("C:/tmp/evidence.png");

        controller.reportLeak(jwt, productId, new MockMultipartFile("file", "proof.png", "image/png", "proof".getBytes()), "leaked");

        ArgumentCaptor<Report> captor = ArgumentCaptor.forClass(Report.class);
        verify(reportRepository).save(captor.capture());
        assertThat(captor.getValue().getProductName()).isEqualTo("Unknown Product");

        UUID reportId = UUID.randomUUID();
        when(reportRepository.findById(reportId)).thenReturn(Optional.of(Report.builder().evidenceFileUrl(null).build()));
        assertThat(controller.getEvidence(reportId).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void remainingThinControllers_ShouldDelegateAndHandleFailures() {
        UUID sellerId = UUID.randomUUID();
        when(jwt.getSubject()).thenReturn(sellerId.toString());

        OrderHistoryController historyController = new OrderHistoryController(orderHistoryService);
        when(orderHistoryService.getOrderHistory("user-123", 0, 20)).thenReturn(Page.empty());
        assertThat(historyController.getUserOrderHistory("user-123", 0, 20).getStatusCode()).isEqualTo(HttpStatus.OK);
        when(orderHistoryService.getOrderHistory("user-err", 0, 20)).thenThrow(new RuntimeException("history down"));
        assertThat(historyController.getUserOrderHistory("user-err", 0, 20).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        SellerOrderController sellerOrderController = new SellerOrderController(sellerOrderService);
        when(sellerOrderService.getSellerOrders(eq(sellerId), eq("PAID"), any())).thenReturn(Page.empty());
        assertThat(sellerOrderController.getSellerOrders(sellerId, "PAID", PageRequest.of(0, 5), jwt).getStatusCode()).isEqualTo(HttpStatus.OK);
        when(jwt.getSubject()).thenReturn(UUID.randomUUID().toString());
        assertThat(sellerOrderController.getSellerOrders(sellerId, null, PageRequest.of(0, 5), jwt).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        when(jwt.getSubject()).thenReturn(sellerId.toString());
        SellerActivityController activityController = new SellerActivityController(sellerActivityService);
        when(sellerActivityService.getSellerActivities(eq(sellerId), eq("ORDER"), any())).thenReturn(Page.empty());
        assertThat(activityController.getSellerActivities(sellerId, "ORDER", PageRequest.of(0, 5), jwt).getStatusCode()).isEqualTo(HttpStatus.OK);
        when(sellerActivityService.getSellerActivities(eq(sellerId), eq("BAD"), any())).thenThrow(new RuntimeException("activity down"));
        assertThat(activityController.getSellerActivities(sellerId, "BAD", PageRequest.of(0, 5), jwt).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        SellerTopProductsController sellerTopProductsController = new SellerTopProductsController(sellerTopProductsService);
        when(sellerTopProductsService.getTopProducts(sellerId, 3, null)).thenReturn(List.of(TopProductResponse.builder().productId(UUID.randomUUID()).build()));
        assertThat(sellerTopProductsController.getTopProducts(sellerId, 3, jwt).getBody().getResult()).hasSize(1);

        TopProductsController topProductsController = new TopProductsController(topProductsService);
        when(topProductsService.getTopSellingProducts(5)).thenReturn(List.of(TopProductResponse.builder().productId(UUID.randomUUID()).build()));
        assertThat(topProductsController.getTopSellingProducts(5).getStatusCode()).isEqualTo(HttpStatus.OK);
        when(topProductsService.getTopSellingProducts(99)).thenThrow(new RuntimeException("top down"));
        assertThat(topProductsController.getTopSellingProducts(99).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void adminPaymentOwnershipAndInternalControllers_ShouldDelegate() {
        UUID orderId = UUID.randomUUID();
        PaymentController paymentController = new PaymentController(stripeIntegrationService);
        when(stripeIntegrationService.createPaymentIntent(orderId)).thenReturn(PaymentIntentResponse.builder()
                .clientSecret("secret")
                .publicKey("pk")
                .build());
        ApiResponse<PaymentIntentResponse> paymentResponse = paymentController.createPaymentIntent(new CreatePaymentRequest(orderId));
        assertThat(paymentResponse.getMessage()).contains("Payment intent created");

        OwnershipController ownershipController = new OwnershipController(orderRepository);
        UUID productId = UUID.randomUUID();
        when(jwt.getSubject()).thenReturn("user-123");
        when(orderRepository.existsByUserIdAndStatusAndItemsProductId("user-123", OrderStatus.PAID, productId)).thenReturn(true);
        assertThat(ownershipController.checkOwnership(jwt, productId)).isTrue();

        InternalLogController internalLogController = new InternalLogController(securityLogService);
        assertThat(internalLogController.createLog(new SecurityLogRequest()).getCode()).isEqualTo(200);
        verify(securityLogService).saveLog(any());

        AdminLogController adminLogController = new AdminLogController(securityLogService);
        when(securityLogService.getLogs(any(), any(), any(), any(), any(), any())).thenReturn(Page.empty());
        when(securityLogService.getSummary()).thenReturn(new AdminLogsSummary(1, 2, 3, 4));
        assertThat(adminLogController.getLogs(null, null, null, null, null, PageRequest.of(0, 10)).getResult()).isEmpty();
        assertThat(adminLogController.getSummary().getResult()).isNotNull();

        AdminReportController adminReportController = new AdminReportController(reportService);
        UUID reportId = UUID.randomUUID();
        when(reportService.getAllPendingReports(any())).thenReturn(Page.empty());
        when(jwt.getSubject()).thenReturn("admin-123");
        assertThat(adminReportController.getReports(PageRequest.of(0, 10)).getResult()).isEmpty();
        assertThat(adminReportController.resolveReport(reportId, jwt, "done").getCode()).isEqualTo(200);
        verify(reportService).resolveReport(reportId, "admin-123", "done");

        AdminRevenueController revenueController = new AdminRevenueController(adminRevenueService);
        assertThat(revenueController.getRevenueStats().getCode()).isEqualTo(200);
        assertThat(revenueController.getDailyRevenue(LocalDate.now().minusDays(1), LocalDate.now()).getCode()).isEqualTo(200);
    }

    @Test
    void stripeWebhookPrivateHandlers_ShouldMarkSuccessFailureAndIgnoreDuplicates() {
        StripeWebhookController controller = new StripeWebhookController(
                paymentRepository,
                orderRepository,
                licenseGeneratorService,
                revenueDistributionService,
                sellerStatsUpdateService,
                idempotencyService,
                cartServiceClient);
        ReflectionTestUtils.setField(controller, "internalApiKey", "internal-key");

        UUID productId = UUID.randomUUID();
        OrderItem item = OrderItem.builder().productId(productId).build();
        Order order = Order.builder()
                .id(UUID.randomUUID())
                .userId("user-123")
                .status(OrderStatus.PENDING)
                .items(List.of(item))
                .build();
        Payment payment = Payment.builder().order(order).status(PaymentStatus.PENDING).providerTransactionId("pi_ok").build();
        PaymentIntent succeededIntent = new PaymentIntent();
        succeededIntent.setId("pi_ok");
        when(paymentRepository.findByProviderTransactionId("pi_ok")).thenReturn(Optional.of(payment));
        doThrow(new RuntimeException("cart down")).when(cartServiceClient).internalRemoveItem("user-123", "internal-key", productId);

        ReflectionTestUtils.invokeMethod(controller, "handlePaymentIntentSucceeded", succeededIntent);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        verify(licenseGeneratorService).generateLicensesForOrder(order.getItems(), "user-123");
        verify(revenueDistributionService).distributeRevenue(order.getItems());
        verify(sellerStatsUpdateService).updateSellerStatsForOrder(order);

        Payment failedPayment = Payment.builder()
                .order(Order.builder().status(OrderStatus.PENDING).build())
                .status(PaymentStatus.PENDING)
                .providerTransactionId("pi_bad")
                .build();
        PaymentIntent failedIntent = new PaymentIntent();
        failedIntent.setId("pi_bad");
        when(paymentRepository.findByProviderTransactionId("pi_bad")).thenReturn(Optional.of(failedPayment));

        ReflectionTestUtils.invokeMethod(controller, "handlePaymentIntentFailed", failedIntent);

        assertThat(failedPayment.getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(failedPayment.getOrder().getStatus()).isEqualTo(OrderStatus.FAILED);

        Payment alreadySuccess = Payment.builder().status(PaymentStatus.SUCCESS).providerTransactionId("pi_done").build();
        PaymentIntent duplicateIntent = new PaymentIntent();
        duplicateIntent.setId("pi_done");
        when(paymentRepository.findByProviderTransactionId("pi_done")).thenReturn(Optional.of(alreadySuccess));
        ReflectionTestUtils.invokeMethod(controller, "handlePaymentIntentSucceeded", duplicateIntent);
        verify(paymentRepository, never()).save(alreadySuccess);
    }

    @Test
    void stripeWebhook_ShouldRejectInvalidSignature() {
        StripeWebhookController controller = new StripeWebhookController(
                paymentRepository,
                orderRepository,
                licenseGeneratorService,
                revenueDistributionService,
                sellerStatsUpdateService,
                idempotencyService,
                cartServiceClient);
        ReflectionTestUtils.setField(controller, "endpointSecret", "whsec_test");

        ResponseEntity<String> response = controller.handleStripeEvent("{}", "bad-signature");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo("Invalid signature");
    }

    @Test
    void stripeIntegrationService_ShouldGuardInvalidOrderStatesAndInitApiKey() {
        StripeIntegrationService service = new StripeIntegrationService(orderRepository, paymentRepository);
        ReflectionTestUtils.setField(service, "secretKey", "sk_test_123");
        service.init();
        assertThat(Stripe.apiKey).isEqualTo("sk_test_123");

        UUID orderId = UUID.randomUUID();
        when(orderRepository.findById(orderId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.createPaymentIntent(orderId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Order not found");

        Order paidOrder = Order.builder().id(orderId).status(OrderStatus.PAID).build();
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(paidOrder));
        assertThatThrownBy(() -> service.createPaymentIntent(orderId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PENDING");

        Order pendingOrder = Order.builder().id(orderId).status(OrderStatus.PENDING).totalAmount(new BigDecimal("1000")).build();
        Payment failedPayment = Payment.builder().status(PaymentStatus.FAILED).build();
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(pendingOrder));
        when(paymentRepository.findByOrderId(orderId)).thenReturn(Optional.of(failedPayment));
        assertThatThrownBy(() -> service.createPaymentIntent(orderId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("failed payment");
    }

    @Test
    void fileStorageService_ShouldPersistEvidenceFile(@TempDir Path tempDir) throws Exception {
        FileStorageService service = new FileStorageService();
        ReflectionTestUtils.setField(service, "storagePath", tempDir.resolve("reports").toString());
        MockMultipartFile file = new MockMultipartFile("file", "proof.txt", "text/plain", "hello".getBytes());

        String storedPath = service.storeEvidenceFile(file, UUID.randomUUID());

        assertThat(Files.exists(Path.of(storedPath))).isTrue();
        assertThat(Files.readString(Path.of(storedPath))).isEqualTo("hello");
    }

    @Test
    void appException_ShouldExposeErrorCodeMessage() {
        AppException exception = new AppException(ErrorCode.UNAUTHORIZED);

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThat(exception.getMessage()).isEqualTo(ErrorCode.UNAUTHORIZED.getMessage());
    }
}
