package com.digitalasset.cart_service.repository;

import com.digitalasset.cart_service.entity.Cart;
import com.digitalasset.cart_service.entity.CartItem;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:cart_repository_test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class CartRepositoryTest {

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Test
    void findByUserIdReturnsCartWithItems() {
        UUID productId = UUID.randomUUID();
        Cart cart = Cart.builder().userId("user-1").couponCode("SAVE10").build();
        cart.addItem(CartItem.builder()
                .productId(productId)
                .productName("Asset")
                .productImageUrl("https://cdn.example.com/asset.png")
                .sellerId(UUID.randomUUID())
                .addedPrice(new BigDecimal("25.00"))
                .quantity(1)
                .isSelected(true)
                .build());
        cartRepository.saveAndFlush(cart);

        Cart found = cartRepository.findByUserId("user-1").orElseThrow();

        assertThat(found.getCouponCode()).isEqualTo("SAVE10");
        assertThat(found.getItems()).hasSize(1);
        assertThat(found.getItems().getFirst().getProductId()).isEqualTo(productId);
        assertThat(found.getItems().getFirst().getCart()).isSameAs(found);
    }

    @Test
    void orphanRemovalDeletesCartItemsWhenRemovedFromCart() {
        UUID productId = UUID.randomUUID();
        Cart cart = Cart.builder().userId("user-2").build();
        cart.addItem(CartItem.builder()
                .productId(productId)
                .productName("Asset")
                .sellerId(UUID.randomUUID())
                .addedPrice(new BigDecimal("10.00"))
                .build());
        Cart saved = cartRepository.saveAndFlush(cart);

        saved.removeItem(productId);
        cartRepository.flush();

        assertThat(cartItemRepository.count()).isZero();
        assertThat(cartRepository.findByUserId("user-2")).isPresent();
    }
}
