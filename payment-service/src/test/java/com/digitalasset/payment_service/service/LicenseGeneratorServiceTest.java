package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.entity.LicenseKey;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.enums.LicenseStatus;
import com.digitalasset.payment_service.repository.LicenseKeyRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LicenseGeneratorServiceTest {

    @Mock
    private LicenseKeyRepository licenseKeyRepository;

    @InjectMocks
    private LicenseGeneratorService licenseGeneratorService;

    @Test
    void generateLicensesForOrder_ShouldCreateLicenseForEachQuantity() {
        String userId = "user-123";
        UUID productId = UUID.randomUUID();
        OrderItem item = OrderItem.builder()
                .productId(productId)
                .priceAtPurchase(new BigDecimal("100000"))
                .quantity(2)
                .build();

        when(licenseKeyRepository.existsByKeyString(anyString())).thenReturn(false);
        when(licenseKeyRepository.save(any(LicenseKey.class))).thenAnswer(invocation -> invocation.getArgument(0));

        List<LicenseKey> licenses = licenseGeneratorService.generateLicensesForOrder(List.of(item), userId);

        assertThat(licenses).hasSize(2);
        assertThat(licenses).allSatisfy(license -> {
            assertThat(license.getOrderItem()).isSameAs(item);
            assertThat(license.getProductId()).isEqualTo(productId);
            assertThat(license.getUserId()).isEqualTo(userId);
            assertThat(license.getStatus()).isEqualTo(LicenseStatus.ACTIVE);
            assertThat(license.getKeyString()).matches("[A-Z0-9]{5}(-[A-Z0-9]{5}){4}");
        });
        verify(licenseKeyRepository, times(2)).save(any(LicenseKey.class));
    }

    @Test
    void generateLicensesForOrder_ShouldCheckUniquenessBeforeSaving() {
        OrderItem item = OrderItem.builder()
                .productId(UUID.randomUUID())
                .quantity(1)
                .build();
        when(licenseKeyRepository.existsByKeyString(anyString())).thenReturn(false);
        when(licenseKeyRepository.save(any(LicenseKey.class))).thenAnswer(invocation -> invocation.getArgument(0));

        licenseGeneratorService.generateLicensesForOrder(List.of(item), "user-123");

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(licenseKeyRepository).existsByKeyString(keyCaptor.capture());
        assertThat(keyCaptor.getValue()).matches("[A-Z0-9]{5}(-[A-Z0-9]{5}){4}");
    }
}
