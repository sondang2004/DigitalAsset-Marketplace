package com.digitalasset.product_service.service;

import com.digitalasset.product_service.client.PaymentServiceClient;
import com.digitalasset.product_service.client.UserServiceClient;
import com.digitalasset.product_service.dto.request.CreateProductRequest;
import com.digitalasset.product_service.dto.request.UpdateProductRequest;
import com.digitalasset.product_service.dto.response.AdminProductDetailResponse;
import com.digitalasset.product_service.dto.response.ApiResponse;
import com.digitalasset.product_service.dto.response.TopProductResponse;
import com.digitalasset.product_service.dto.response.UserInfoResponse;
import com.digitalasset.product_service.entity.*;
import com.digitalasset.product_service.exception.AppException;
import com.digitalasset.product_service.repository.CategoryRepository;
import com.digitalasset.product_service.repository.FileRepository;
import com.digitalasset.product_service.repository.ProductRepository;
import com.digitalasset.product_service.repository.ReviewLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock private ProductRepository productRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private ReviewLogRepository reviewLogRepository;
    @Mock private PaymentServiceClient paymentServiceClient;
    @Mock private MinioService minioService;
    @Mock private FileRepository fileRepository;
    @Mock private UserServiceClient userServiceClient;

    @InjectMocks
    private ProductServiceImpl productService;

    private UUID sellerId;
    private UUID productId;
    private Category category;
    private Product product;

    @BeforeEach
    void setUp() {
        sellerId = UUID.randomUUID();
        productId = UUID.randomUUID();
        category = Category.builder().id(UUID.randomUUID()).name("Electronics").build();
        product = Product.builder()
                .id(productId)
                .sellerId(sellerId)
                .title("Test Product")
                .description("Test Desc")
                .price(BigDecimal.valueOf(99.99))
                .category(category)
                .status(ProductStatus.PENDING)
                .tags(Set.of("tag1"))
                .build();
    }

    @Test
    void createProduct_Success() {
        CreateProductRequest request = CreateProductRequest.builder()
                .title("New Product")
                .description("New Desc")
                .price(BigDecimal.valueOf(49.99))
                .categoryId(category.getId())
                .tags(Set.of("new"))
                .build();

        when(categoryRepository.findById(category.getId())).thenReturn(Optional.of(category));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        Product created = productService.createProduct(request, sellerId);

        assertThat(created.getTitle()).isEqualTo("New Product");
        assertThat(created.getSellerId()).isEqualTo(sellerId);
        assertThat(created.getStatus()).isEqualTo(ProductStatus.PENDING);
        verify(productRepository).save(any(Product.class));
    }

    @Test
    void createProduct_CategoryNotFound_ThrowsException() {
        CreateProductRequest request = CreateProductRequest.builder()
                .categoryId(UUID.randomUUID())
                .build();
        when(categoryRepository.findById(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.createProduct(request, sellerId))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Category not found");
    }

    @Test
    void updateProduct_Success() {
        UpdateProductRequest request = UpdateProductRequest.builder()
                .title("Updated Title")
                .description("Updated Desc")
                .price(BigDecimal.valueOf(199.99))
                .categoryId(category.getId())
                .tags(Set.of("updated"))
                .build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(categoryRepository.findById(category.getId())).thenReturn(Optional.of(category));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        Product updated = productService.updateProduct(productId, sellerId, request);

        assertThat(updated.getTitle()).isEqualTo("Updated Title");
        assertThat(updated.getStatus()).isEqualTo(ProductStatus.PENDING);
        assertThat(updated.getApprovedAt()).isNull();
    }

    @Test
    void updateProduct_WrongSeller_ThrowsException() {
        UpdateProductRequest request = UpdateProductRequest.builder().build();
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> productService.updateProduct(productId, UUID.randomUUID(), request))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Access Denied");
    }

    @Test
    void getProductById_Found() {
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        Product found = productService.getProductById(productId);
        assertThat(found).isEqualTo(product);
    }

    @Test
    void getProductById_NotFound_Throws() {
        when(productRepository.findById(productId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> productService.getProductById(productId))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Product not found");
    }

    @Test
    void deleteProduct_BySeller_Success() {
        // Setup: product có một file để kiểm tra xóa MinIO
        FileEntity file = FileEntity.builder()
                .storageBucket("source")
                .objectKey("key")
                .build();
        product.setFiles(List.of(file));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        doNothing().when(minioService).deleteObjectFromBucket(anyString(), anyString());

        productService.deleteProduct(productId, sellerId);

        verify(minioService).deleteObjectFromBucket("source", "key");
        verify(productRepository).delete(product);
    }

    @Test
    void deleteProduct_WrongSeller_Throws() {
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        assertThatThrownBy(() -> productService.deleteProduct(productId, UUID.randomUUID()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Access Denied");
    }

    @Test
    void approveProduct_Success() {
        UUID adminId = UUID.randomUUID();
        product.setStatus(ProductStatus.PENDING);
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));
        when(reviewLogRepository.save(any())).thenReturn(null);

        Product approved = productService.approveProduct(productId, adminId);

        assertThat(approved.getStatus()).isEqualTo(ProductStatus.APPROVED);
        assertThat(approved.getApprovedBy()).isEqualTo(adminId);
        assertThat(approved.getApprovedAt()).isNotNull();
        verify(reviewLogRepository).save(any(ReviewLog.class));
    }

    @Test
    void approveProduct_NotPending_Throws() {
        product.setStatus(ProductStatus.REJECTED);
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        assertThatThrownBy(() -> productService.approveProduct(productId, UUID.randomUUID()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Invalid product state");
    }

    @Test
    void rejectProduct_Success() {
        UUID adminId = UUID.randomUUID();
        String reason = "Not good";
        product.setStatus(ProductStatus.PENDING);
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Product rejected = productService.rejectProduct(productId, adminId, reason);

        assertThat(rejected.getStatus()).isEqualTo(ProductStatus.REJECTED);
        assertThat(rejected.getRejectionReason()).isEqualTo(reason);
        verify(reviewLogRepository).save(any(ReviewLog.class));
    }

    @Test
    void getPopularProducts_WhenPaymentServiceReturnsData_ReturnsSortedProducts() {
        Pageable pageable = PageRequest.of(0, 3);
        UUID prod1 = UUID.randomUUID();
        UUID prod2 = UUID.randomUUID();
        TopProductResponse top1 = TopProductResponse.builder().productId(prod1).build();
        TopProductResponse top2 = TopProductResponse.builder().productId(prod2).build();
        ApiResponse<List<TopProductResponse>> paymentResponse = ApiResponse.success(List.of(top1, top2));
        when(paymentServiceClient.getTopSellingProducts(3)).thenReturn(paymentResponse);

        Product p1 = Product.builder().id(prod1).status(ProductStatus.APPROVED).build();
        Product p2 = Product.builder().id(prod2).status(ProductStatus.APPROVED).build();
        when(productRepository.findAllById(List.of(prod1, prod2))).thenReturn(List.of(p1, p2));

        Page<Product> result = productService.getPopularProducts(pageable);
        assertThat(result.getContent()).containsExactly(p1, p2);
    }

    @Test
    void getPopularProducts_WhenPaymentServiceFails_FallsBackToDefault() {
        Pageable pageable = PageRequest.of(0, 3);
        when(paymentServiceClient.getTopSellingProducts(3)).thenThrow(new RuntimeException("network error"));
        Page<Product> defaultPage = new PageImpl<>(List.of(product));
        when(productRepository.findByStatus(eq(ProductStatus.APPROVED), any(Pageable.class)))
                .thenReturn(defaultPage);

        Page<Product> result = productService.getPopularProducts(pageable);
        assertThat(result).isSameAs(defaultPage);
    }

    @Test
    void getAdminProductDetail_ReturnsCompleteDetail() {
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(fileRepository.findByProductIdAndFileTypeAndStatus(eq(productId), eq("PREVIEW"), eq(FileStatus.ACTIVE)))
                .thenReturn(List.of());
        when(fileRepository.findByProductIdAndFileTypeAndStatus(eq(productId), eq("SOURCE"), eq(FileStatus.ACTIVE)))
                .thenReturn(List.of());
        UserInfoResponse userInfo = UserInfoResponse.builder()
                .firstName("John").lastName("Doe").email("john@example.com").build();
        when(userServiceClient.getUserInfo(sellerId)).thenReturn(ApiResponse.success(userInfo));

        AdminProductDetailResponse detail = productService.getAdminProductDetail(productId);

        assertThat(detail.getId()).isEqualTo(productId);
        assertThat(detail.getSellerName()).isEqualTo("John Doe");
        assertThat(detail.getSellerEmail()).isEqualTo("john@example.com");
        assertThat(detail.getStatus()).isEqualTo(ProductStatus.PENDING.name());
    }

    @Test
    void hasUserPurchasedProduct_WhenOwned_ReturnsTrue() {
        when(paymentServiceClient.checkOwnership(productId, "user123")).thenReturn(true);
        boolean result = productService.hasUserPurchasedProduct(productId, "user123");
        assertThat(result).isTrue();
    }

    @Test
    void hasUserPurchasedProduct_WhenException_ReturnsFalse() {
        when(paymentServiceClient.checkOwnership(productId, "user123")).thenThrow(new RuntimeException("fail"));
        boolean result = productService.hasUserPurchasedProduct(productId, "user123");
        assertThat(result).isFalse();
    }

    @Test
    void getProductsByStatus_WithAllFilters_DelegatesToRepository() {
        Pageable pageable = PageRequest.of(0, 10);
        String search = "phone";
        UUID catId = UUID.randomUUID();
        ProductStatus status = ProductStatus.APPROVED;
        when(productRepository.findByStatusAndTitleContainingIgnoreCaseAndCategoryId(eq(status), eq(search), eq(catId), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of()));

        productService.getProductsByStatus(status, search, catId, pageable);
        verify(productRepository).findByStatusAndTitleContainingIgnoreCaseAndCategoryId(status, search, catId, pageable);
    }

    @Test
    void deleteProductByAdmin_SetsStatusDeleted() {
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        productService.deleteProductByAdmin(productId);
        assertThat(product.getStatus()).isEqualTo(ProductStatus.DELETED);
        verify(productRepository).save(product);
    }
}