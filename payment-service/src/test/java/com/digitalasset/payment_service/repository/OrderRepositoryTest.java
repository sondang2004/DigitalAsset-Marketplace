package com.digitalasset.payment_service.repository;

import com.digitalasset.payment_service.domain.entity.LicenseKey;
import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.enums.LicenseStatus;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:payment_repository_test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class OrderRepositoryTest {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private LicenseKeyRepository licenseKeyRepository;

    private final String userId = "user-123";
    private final UUID sellerId = UUID.randomUUID();
    private final UUID productId = UUID.randomUUID();

    @Test
    void shouldSaveAndFindOrderWithItems() {
        Order savedOrder = orderRepository.save(buildPaidOrder(productId));

        Page<Order> result = orderRepository.findByUserIdWithItems(userId, PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(savedOrder.getId());
        assertThat(result.getContent().get(0).getItems()).hasSize(1);
        assertThat(result.getContent().get(0).getItems().get(0).getProductId()).isEqualTo(productId);
    }

    @Test
    void shouldCheckPaidOwnershipByProduct() {
        orderRepository.save(buildPaidOrder(productId));

        boolean exists = orderRepository.existsByUserIdAndStatusAndItemsProductId(userId, OrderStatus.PAID, productId);
        boolean missing = orderRepository.existsByUserIdAndStatusAndItemsProductId(userId, OrderStatus.PAID, UUID.randomUUID());

        assertThat(exists).isTrue();
        assertThat(missing).isFalse();
    }

    @Test
    void shouldAggregatePlatformFeeByStatus() {
        orderRepository.save(buildPaidOrder(productId));
        orderRepository.save(buildOrder(UUID.randomUUID(), OrderStatus.PENDING, new BigDecimal("5000")));

        BigDecimal paidPlatformFee = orderRepository.getTotalPlatformFeeByStatus(OrderStatus.PAID);
        BigDecimal pendingPlatformFee = orderRepository.getTotalPlatformFeeByStatus(OrderStatus.PENDING);

        assertThat(paidPlatformFee).isEqualByComparingTo("10000");
        assertThat(pendingPlatformFee).isEqualByComparingTo("5000");
    }

    @Test
    void shouldFindOrderItemsAndCountDistinctProducts() {
        Order savedOrder = orderRepository.save(buildPaidOrder(productId));

        List<OrderItem> items = orderItemRepository.findByOrderId(savedOrder.getId());
        long distinctProducts = orderItemRepository.countDistinctProductsByUserId(userId);

        assertThat(items).hasSize(1);
        assertThat(items.get(0).getProductId()).isEqualTo(productId);
        assertThat(distinctProducts).isEqualTo(1);
    }

    @Test
    void shouldPersistAndFindLicenseByOrderIdWithoutRecursiveHashCode() {
        Order order = buildPaidOrder(productId);
        OrderItem item = order.getItems().get(0);
        LicenseKey license = LicenseKey.builder()
                .orderItem(item)
                .productId(productId)
                .userId(userId)
                .keyString("AAAAA-BBBBB-CCCCC-DDDDD-EEEEE")
                .status(LicenseStatus.ACTIVE)
                .build();
        item.setLicenseKey(license);
        Order savedOrder = orderRepository.save(order);

        List<LicenseKey> licenses = licenseKeyRepository.findByOrderItemOrderId(savedOrder.getId());

        assertThat(licenses).hasSize(1);
        assertThat(licenses.get(0).getKeyString()).isEqualTo("AAAAA-BBBBB-CCCCC-DDDDD-EEEEE");
    }

    private Order buildPaidOrder(UUID productId) {
        return buildOrder(productId, OrderStatus.PAID, new BigDecimal("10000"));
    }

    private Order buildOrder(UUID productId, OrderStatus status, BigDecimal platformFee) {
        Order order = Order.builder()
                .userId(userId)
                .status(status)
                .subtotal(new BigDecimal("100000"))
                .platformFee(platformFee)
                .discount(BigDecimal.ZERO)
                .totalAmount(new BigDecimal("110000"))
                .build();
        OrderItem item = OrderItem.builder()
                .order(order)
                .productId(productId)
                .sellerId(sellerId)
                .priceAtPurchase(new BigDecimal("100000"))
                .quantity(1)
                .productName("Asset Pack")
                .build();
        order.setItems(List.of(item));
        return order;
    }
}
