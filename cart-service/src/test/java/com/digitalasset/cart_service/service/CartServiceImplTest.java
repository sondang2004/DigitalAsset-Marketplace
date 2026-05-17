package com.digitalasset.cart_service.service;

import com.digitalasset.cart_service.client.ProductServiceClient;
import com.digitalasset.cart_service.dto.request.SyncCartPayload;
import com.digitalasset.cart_service.dto.response.ApiResponse;
import com.digitalasset.cart_service.dto.response.CartEstimateResponse;
import com.digitalasset.cart_service.dto.response.CartResponse;
import com.digitalasset.cart_service.dto.response.CheckoutPayload;
import com.digitalasset.cart_service.dto.response.OwnershipResponse;
import com.digitalasset.cart_service.dto.response.ProductResponse;
import com.digitalasset.cart_service.dto.response.ValidationReport;
import com.digitalasset.cart_service.entity.Cart;
import com.digitalasset.cart_service.entity.CartItem;
import com.digitalasset.cart_service.exception.AlreadyOwnedException;
import com.digitalasset.cart_service.exception.ProductUnavailableException;
import com.digitalasset.cart_service.repository.CartItemRepository;
import com.digitalasset.cart_service.repository.CartRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceImplTest {

    private static final String USER_ID = "user-1";
    private static final UUID SELLER_ID = UUID.fromString("00000000-0000-0000-0000-000000000011");
    private static final UUID OTHER_SELLER_ID = UUID.fromString("00000000-0000-0000-0000-000000000022");
    private static final UUID PRODUCT_ID = UUID.fromString("00000000-0000-0000-0000-000000000101");

    @Mock
    private CartRepository cartRepository;
    @Mock
    private CartItemRepository cartItemRepository;
    @Mock
    private ProductServiceClient productServiceClient;

    private CartServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CartServiceImpl(cartRepository, cartItemRepository, productServiceClient);
        lenient().when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void getCartCreatesCartWhenMissing() {
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

        CartResponse response = service.getCart(USER_ID);

        assertThat(response.getItems()).isEmpty();
        assertThat(response.getSubtotal()).isEqualByComparingTo("0");
        assertThat(response.getPlatformFee()).isEqualByComparingTo("0.00");
        assertThat(response.getTotal()).isEqualByComparingTo("0.00");
        verify(cartRepository).save(any(Cart.class));
    }

    @Test
    void addProductAddsApprovedProductAndCalculatesTotals() {
        Cart cart = cart();
        ProductResponse product = product(PRODUCT_ID, "APPROVED", new BigDecimal("100.00"), OTHER_SELLER_ID);
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
        when(productServiceClient.getProduct(PRODUCT_ID)).thenReturn(ApiResponse.success(product));
        when(productServiceClient.checkOwnership(PRODUCT_ID)).thenReturn(OwnershipResponse.builder().isOwned(false).build());

        CartResponse response = service.addProduct(USER_ID, PRODUCT_ID);

        assertThat(response.getItems()).hasSize(1);
        assertThat(response.getItems().getFirst().getProductName()).isEqualTo("Product " + PRODUCT_ID);
        assertThat(response.getSubtotal()).isEqualByComparingTo("100.00");
        assertThat(response.getPlatformFee()).isEqualByComparingTo("10.00");
        assertThat(response.getTotal()).isEqualByComparingTo("110.00");
        assertThat(cart.getItems().getFirst().getCart()).isSameAs(cart);
    }

    @Test
    void addProductRejectsDuplicateBeforeCallingProductService() {
        Cart cart = cart(item(PRODUCT_ID, "100.00", true));
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> service.addProduct(USER_ID, PRODUCT_ID))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already in cart");

        verify(productServiceClient, never()).getProduct(any());
    }

    @Test
    void addProductRejectsUnavailableProduct() {
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart()));
        when(productServiceClient.getProduct(PRODUCT_ID))
                .thenReturn(ApiResponse.success(product(PRODUCT_ID, "DRAFT", new BigDecimal("20.00"), OTHER_SELLER_ID)));

        assertThatThrownBy(() -> service.addProduct(USER_ID, PRODUCT_ID))
                .isInstanceOf(ProductUnavailableException.class)
                .hasMessageContaining("not available");
    }

    @Test
    void addProductRejectsOwnProduct() {
        UUID userUuid = UUID.randomUUID();
        when(cartRepository.findByUserId(userUuid.toString())).thenReturn(Optional.of(cart()));
        when(productServiceClient.getProduct(PRODUCT_ID))
                .thenReturn(ApiResponse.success(product(PRODUCT_ID, "APPROVED", new BigDecimal("20.00"), userUuid)));

        assertThatThrownBy(() -> service.addProduct(userUuid.toString(), PRODUCT_ID))
                .isInstanceOf(AlreadyOwnedException.class)
                .hasMessageContaining("own product");
    }

    @Test
    void addProductRejectsAlreadyOwnedProduct() {
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart()));
        when(productServiceClient.getProduct(PRODUCT_ID))
                .thenReturn(ApiResponse.success(product(PRODUCT_ID, "APPROVED", new BigDecimal("20.00"), OTHER_SELLER_ID)));
        when(productServiceClient.checkOwnership(PRODUCT_ID)).thenReturn(OwnershipResponse.builder().isOwned(true).build());

        assertThatThrownBy(() -> service.addProduct(USER_ID, PRODUCT_ID))
                .isInstanceOf(AlreadyOwnedException.class)
                .hasMessageContaining("already own");
    }

    @Test
    void removeItemRemovesMatchingProductOnly() {
        UUID otherProductId = UUID.randomUUID();
        Cart cart = cart(item(PRODUCT_ID, "100.00", true), item(otherProductId, "50.00", true));
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));

        CartResponse response = service.removeItem(USER_ID, PRODUCT_ID);

        assertThat(response.getItems()).extracting("productId").containsExactly(otherProductId);
        assertThat(response.getSubtotal()).isEqualByComparingTo("50.00");
    }

    @Test
    void syncGuestCartAddsOnlyEligibleProductsAndContinuesAfterFailures() {
        String syncUserId = "00000000-0000-0000-0000-000000000001";
        UUID existing = PRODUCT_ID;
        UUID valid = UUID.randomUUID();
        UUID unavailable = UUID.randomUUID();
        UUID owned = UUID.randomUUID();
        UUID ownProduct = UUID.randomUUID();
        UUID failing = UUID.randomUUID();
        Cart cart = Cart.builder().userId(syncUserId).build();
        cart.addItem(item(existing, "1.00", true));
        when(cartRepository.findByUserId(syncUserId)).thenReturn(Optional.of(cart));
        when(productServiceClient.getProduct(valid))
                .thenReturn(ApiResponse.success(product(valid, "APPROVED", new BigDecimal("30.00"), OTHER_SELLER_ID)));
        when(productServiceClient.checkOwnership(valid)).thenReturn(OwnershipResponse.builder().isOwned(false).build());
        when(productServiceClient.getProduct(unavailable))
                .thenReturn(ApiResponse.success(product(unavailable, "REJECTED", new BigDecimal("30.00"), OTHER_SELLER_ID)));
        when(productServiceClient.getProduct(owned))
                .thenReturn(ApiResponse.success(product(owned, "APPROVED", new BigDecimal("30.00"), OTHER_SELLER_ID)));
        when(productServiceClient.checkOwnership(owned)).thenReturn(OwnershipResponse.builder().isOwned(true).build());
        when(productServiceClient.getProduct(ownProduct))
                .thenReturn(ApiResponse.success(product(ownProduct, "APPROVED", new BigDecimal("30.00"), UUID.fromString(syncUserId))));
        when(productServiceClient.getProduct(failing)).thenThrow(new RuntimeException("downstream"));

        CartResponse response = service.syncGuestCart(syncUserId, SyncCartPayload.builder()
                .productIds(List.of(existing, valid, unavailable, owned, ownProduct, failing))
                .build());

        assertThat(response.getItems()).extracting("productId").contains(existing, valid);
        assertThat(response.getItems()).extracting("productId").doesNotContain(unavailable, owned, ownProduct, failing);
    }

    @Test
    void syncGuestCartStopsAtCapacityLimit() {
        Cart cart = cart();
        for (int i = 0; i < 50; i++) {
            cart.addItem(item(UUID.randomUUID(), "1.00", true));
        }
        UUID extra = UUID.randomUUID();
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));

        CartResponse response = service.syncGuestCart(USER_ID, SyncCartPayload.builder().productIds(List.of(extra)).build());

        assertThat(response.getItems()).hasSize(50);
        verify(productServiceClient, never()).getProduct(extra);
    }

    @Test
    void validateCartReturnsValidWhenSelectedItemsAreApprovedAndNotOwned() {
        Cart cart = cart(item(PRODUCT_ID, "100.00", true), item(UUID.randomUUID(), "5.00", false));
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
        when(productServiceClient.getProduct(PRODUCT_ID))
                .thenReturn(ApiResponse.success(product(PRODUCT_ID, "APPROVED", new BigDecimal("104.00"), OTHER_SELLER_ID)));
        when(productServiceClient.checkOwnership(PRODUCT_ID)).thenReturn(OwnershipResponse.builder().isOwned(false).build());

        ValidationReport report = service.validateCart(USER_ID);

        assertThat(report.isValid()).isTrue();
        assertThat(report.getValidationErrors()).isEmpty();
    }

    @Test
    void validateCartCollectsAvailabilityOwnershipPriceAndClientErrors() {
        UUID unavailable = UUID.randomUUID();
        UUID owned = UUID.randomUUID();
        UUID priceChanged = UUID.randomUUID();
        UUID warningOnlyPrice = UUID.randomUUID();
        UUID failed = UUID.randomUUID();
        Cart cart = cart(
                item(unavailable, "100.00", true),
                item(owned, "100.00", true),
                item(priceChanged, "100.00", true),
                item(warningOnlyPrice, "100.00", true),
                item(failed, "100.00", true)
        );
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
        when(productServiceClient.getProduct(unavailable)).thenReturn(ApiResponse.success(null));
        when(productServiceClient.getProduct(owned))
                .thenReturn(ApiResponse.success(product(owned, "APPROVED", new BigDecimal("100.00"), OTHER_SELLER_ID)));
        when(productServiceClient.checkOwnership(owned)).thenReturn(OwnershipResponse.builder().isOwned(true).build());
        when(productServiceClient.getProduct(priceChanged))
                .thenReturn(ApiResponse.success(product(priceChanged, "APPROVED", new BigDecimal("112.00"), OTHER_SELLER_ID)));
        when(productServiceClient.checkOwnership(priceChanged)).thenReturn(OwnershipResponse.builder().isOwned(false).build());
        when(productServiceClient.getProduct(warningOnlyPrice))
                .thenReturn(ApiResponse.success(product(warningOnlyPrice, "APPROVED", new BigDecimal("106.00"), OTHER_SELLER_ID)));
        when(productServiceClient.checkOwnership(warningOnlyPrice)).thenReturn(OwnershipResponse.builder().isOwned(false).build());
        when(productServiceClient.getProduct(failed)).thenThrow(new RuntimeException("product unavailable"));

        ValidationReport report = service.validateCart(USER_ID);

        assertThat(report.isValid()).isFalse();
        assertThat(report.getValidationErrors()).containsKeys(unavailable, owned, priceChanged, warningOnlyPrice, failed);
        assertThat(report.getValidationErrors().get(priceChanged)).contains("Price changed by more than 10%. Item is invalid.");
        assertThat(report.getValidationErrors().get(warningOnlyPrice)).contains("Price changed by more than 5%.");
    }

    @Test
    void proceedToCheckoutThrowsWhenValidationFails() {
        Cart cart = cart(item(PRODUCT_ID, "100.00", true));
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
        when(productServiceClient.getProduct(PRODUCT_ID)).thenReturn(ApiResponse.success(null));

        assertThatThrownBy(() -> service.proceedToCheckout(USER_ID))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("invalid items");
    }

    @Test
    void proceedToCheckoutBuildsPayloadForSelectedItemsOnly() {
        Cart cart = cart(item(PRODUCT_ID, "100.00", true), item(UUID.randomUUID(), "50.00", false));
        cart.setCouponCode("SAVE10");
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
        when(productServiceClient.getProduct(PRODUCT_ID))
                .thenReturn(ApiResponse.success(product(PRODUCT_ID, "APPROVED", new BigDecimal("100.00"), OTHER_SELLER_ID)));
        when(productServiceClient.checkOwnership(PRODUCT_ID)).thenReturn(OwnershipResponse.builder().isOwned(false).build());

        CheckoutPayload payload = service.proceedToCheckout(USER_ID);

        assertThat(payload.getUserId()).isEqualTo(USER_ID);
        assertThat(payload.getItems()).hasSize(1);
        assertThat(payload.getSubtotal()).isEqualByComparingTo("100.00");
        assertThat(payload.getPlatformFee()).isEqualByComparingTo("9.00");
        assertThat(payload.getTotal()).isEqualByComparingTo("99.00");
    }

    @Test
    void clearRemovesItemsAndCoupon() {
        Cart cart = cart(item(PRODUCT_ID, "100.00", true));
        cart.setCouponCode("SAVE10");
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));

        service.clear(USER_ID);

        assertThat(cart.getItems()).isEmpty();
        assertThat(cart.getCouponCode()).isNull();
        verify(cartRepository).save(cart);
    }

    @Test
    void toggleSelectionUpdatesSubtotal() {
        Cart cart = cart(item(PRODUCT_ID, "100.00", true));
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));

        CartResponse response = service.toggle(USER_ID, PRODUCT_ID, false);

        assertThat(response.getItems().getFirst().isSelected()).isFalse();
        assertThat(response.getSubtotal()).isEqualByComparingTo("0");
    }

    @Test
    void refreshUpdatesPricesAndIgnoresProductFailures() {
        UUID failingProductId = UUID.randomUUID();
        Cart cart = cart(item(PRODUCT_ID, "100.00", true), item(failingProductId, "40.00", true));
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
        when(productServiceClient.getProduct(PRODUCT_ID))
                .thenReturn(ApiResponse.success(product(PRODUCT_ID, "APPROVED", new BigDecimal("75.00"), OTHER_SELLER_ID)));
        when(productServiceClient.getProduct(failingProductId)).thenThrow(new RuntimeException("timeout"));

        CartResponse response = service.refresh(USER_ID);

        assertThat(response.getItems()).extracting("addedPrice")
                .contains(new BigDecimal("75.00"), new BigDecimal("40.00"));
        assertThat(response.getSubtotal()).isEqualByComparingTo("115.00");
    }

    @Test
    void applyRemoveCouponEstimateAndRemoveItemsUseCartTotals() {
        UUID otherProductId = UUID.randomUUID();
        Cart cart = cart(item(PRODUCT_ID, "100.00", true), item(otherProductId, "50.00", true));
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));

        CartResponse withCoupon = service.apply(USER_ID, "SAVE10");
        CartEstimateResponse estimate = service.estimate(USER_ID);
        CartResponse afterRemovingCoupon = service.remove(USER_ID);
        CartResponse afterRemovingItems = service.removeItems(USER_ID, List.of(otherProductId));

        assertThat(withCoupon.getDiscount()).isEqualByComparingTo("15.00");
        assertThat(withCoupon.getTotal()).isEqualByComparingTo("148.50");
        assertThat(estimate.getShipping()).isEqualByComparingTo("0");
        assertThat(estimate.getTax()).isEqualByComparingTo("0");
        assertThat(afterRemovingCoupon.getCouponCode()).isNull();
        assertThat(afterRemovingItems.getItems()).extracting("productId").containsExactly(PRODUCT_ID);
    }

    private static Cart cart(CartItem... items) {
        Cart cart = Cart.builder().userId(USER_ID).build();
        for (CartItem item : items) {
            cart.addItem(item);
        }
        return cart;
    }

    private static CartItem item(UUID productId, String price, boolean selected) {
        return CartItem.builder()
                .productId(productId)
                .productName("Product " + productId)
                .productImageUrl("https://cdn.example.com/" + productId + ".png")
                .sellerId(SELLER_ID)
                .addedPrice(new BigDecimal(price))
                .quantity(1)
                .isSelected(selected)
                .build();
    }

    private static ProductResponse product(UUID productId, String status, BigDecimal price, UUID sellerId) {
        return ProductResponse.builder()
                .id(productId)
                .title("Product " + productId)
                .description("Description")
                .price(price)
                .status(status)
                .sellerId(sellerId)
                .productImageUrl("https://cdn.example.com/" + productId + ".png")
                .build();
    }
}
