package com.digitalasset.cart_service.controller;

import com.digitalasset.cart_service.dto.request.AddItemRequest;
import com.digitalasset.cart_service.dto.request.ApplyCouponRequest;
import com.digitalasset.cart_service.dto.request.SyncCartPayload;
import com.digitalasset.cart_service.dto.request.ToggleSelectionRequest;
import com.digitalasset.cart_service.dto.response.ApiResponse;
import com.digitalasset.cart_service.dto.response.CartEstimateResponse;
import com.digitalasset.cart_service.dto.response.CartResponse;
import com.digitalasset.cart_service.dto.response.CheckoutPayload;
import com.digitalasset.cart_service.dto.response.ValidationReport;
import com.digitalasset.cart_service.exception.AppException;
import com.digitalasset.cart_service.usecase.AddToCartUseCase;
import com.digitalasset.cart_service.usecase.ApplyCouponUseCase;
import com.digitalasset.cart_service.usecase.CheckoutUseCase;
import com.digitalasset.cart_service.usecase.ClearCartUseCase;
import com.digitalasset.cart_service.usecase.EstimateCheckoutUseCase;
import com.digitalasset.cart_service.usecase.GetCartUseCase;
import com.digitalasset.cart_service.usecase.RefreshCartUseCase;
import com.digitalasset.cart_service.usecase.RemoveCouponUseCase;
import com.digitalasset.cart_service.usecase.RemoveItemUseCase;
import com.digitalasset.cart_service.usecase.SyncCartUseCase;
import com.digitalasset.cart_service.usecase.ToggleSelectionUseCase;
import com.digitalasset.cart_service.usecase.ValidateCartUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartControllerTest {

    private static final String USER_ID = "user-1";
    private static final UUID PRODUCT_ID = UUID.fromString("00000000-0000-0000-0000-000000000101");

    @Mock
    private GetCartUseCase getCartUseCase;
    @Mock
    private AddToCartUseCase addToCartUseCase;
    @Mock
    private RemoveItemUseCase removeItemUseCase;
    @Mock
    private SyncCartUseCase syncCartUseCase;
    @Mock
    private ValidateCartUseCase validateCartUseCase;
    @Mock
    private CheckoutUseCase checkoutUseCase;
    @Mock
    private ClearCartUseCase clearCartUseCase;
    @Mock
    private ToggleSelectionUseCase toggleSelectionUseCase;
    @Mock
    private RefreshCartUseCase refreshCartUseCase;
    @Mock
    private ApplyCouponUseCase applyCouponUseCase;
    @Mock
    private RemoveCouponUseCase removeCouponUseCase;
    @Mock
    private EstimateCheckoutUseCase estimateCheckoutUseCase;

    private CartController controller;
    private Jwt jwt;

    @BeforeEach
    void setUp() {
        controller = new CartController(
                getCartUseCase,
                addToCartUseCase,
                removeItemUseCase,
                syncCartUseCase,
                validateCartUseCase,
                checkoutUseCase,
                clearCartUseCase,
                toggleSelectionUseCase,
                refreshCartUseCase,
                applyCouponUseCase,
                removeCouponUseCase,
                estimateCheckoutUseCase
        );
        ReflectionTestUtils.setField(controller, "internalApiKey", "secret");
        jwt = Jwt.withTokenValue("token").header("alg", "none").subject(USER_ID).build();
    }

    @Test
    void getCartWrapsUseCaseResult() {
        CartResponse cart = cartResponse();
        when(getCartUseCase.getCart(USER_ID)).thenReturn(cart);

        ResponseEntity<ApiResponse<CartResponse>> response = controller.getCart(jwt);

        assertSuccess(response, cart);
        verify(getCartUseCase).getCart(USER_ID);
    }

    @Test
    void addItemUsesJwtSubjectAndRequestProductId() {
        CartResponse cart = cartResponse();
        when(addToCartUseCase.addProduct(USER_ID, PRODUCT_ID)).thenReturn(cart);

        ResponseEntity<ApiResponse<CartResponse>> response = controller.addItem(
                jwt,
                AddItemRequest.builder().productId(PRODUCT_ID).build()
        );

        assertSuccess(response, cart);
        verify(addToCartUseCase).addProduct(USER_ID, PRODUCT_ID);
    }

    @Test
    void removeItemPrefersInternalUserHeaderWhenProvided() {
        CartResponse cart = cartResponse();
        when(removeItemUseCase.removeItem("header-user", PRODUCT_ID)).thenReturn(cart);

        ResponseEntity<ApiResponse<CartResponse>> response = controller.removeItem(jwt, "header-user", PRODUCT_ID);

        assertSuccess(response, cart);
        verify(removeItemUseCase).removeItem("header-user", PRODUCT_ID);
    }

    @Test
    void removeItemFallsBackToJwtSubject() {
        CartResponse cart = cartResponse();
        when(removeItemUseCase.removeItem(USER_ID, PRODUCT_ID)).thenReturn(cart);

        ResponseEntity<ApiResponse<CartResponse>> response = controller.removeItem(jwt, " ", PRODUCT_ID);

        assertSuccess(response, cart);
        verify(removeItemUseCase).removeItem(USER_ID, PRODUCT_ID);
    }

    @Test
    void syncValidateCheckoutClearToggleRefreshCouponAndEstimateDelegateToUseCases() {
        SyncCartPayload syncPayload = SyncCartPayload.builder().productIds(List.of(PRODUCT_ID)).build();
        ToggleSelectionRequest toggleRequest = ToggleSelectionRequest.builder().isSelected(false).build();
        ApplyCouponRequest couponRequest = ApplyCouponRequest.builder().couponCode("SAVE10").build();
        CartResponse cart = cartResponse();
        ValidationReport report = ValidationReport.builder().isValid(true).validationErrors(Map.of()).build();
        CheckoutPayload checkout = CheckoutPayload.builder().userId(USER_ID).items(List.of()).total(BigDecimal.TEN).build();
        CartEstimateResponse estimate = CartEstimateResponse.builder().total(BigDecimal.TEN).build();
        when(syncCartUseCase.syncGuestCart(USER_ID, syncPayload)).thenReturn(cart);
        when(validateCartUseCase.validateCart(USER_ID)).thenReturn(report);
        when(checkoutUseCase.proceedToCheckout(USER_ID)).thenReturn(checkout);
        when(toggleSelectionUseCase.toggle(USER_ID, PRODUCT_ID, false)).thenReturn(cart);
        when(refreshCartUseCase.refresh(USER_ID)).thenReturn(cart);
        when(applyCouponUseCase.apply(USER_ID, "SAVE10")).thenReturn(cart);
        when(removeCouponUseCase.remove(USER_ID)).thenReturn(cart);
        when(estimateCheckoutUseCase.estimate(USER_ID)).thenReturn(estimate);

        assertSuccess(controller.syncCart(jwt, syncPayload), cart);
        assertSuccess(controller.validateCart(jwt), report);
        assertSuccess(controller.proceedToCheckout(jwt), checkout);
        assertSuccess(controller.clearCart(jwt), null);
        assertSuccess(controller.toggleSelection(jwt, PRODUCT_ID, toggleRequest), cart);
        assertSuccess(controller.refreshCart(jwt), cart);
        assertSuccess(controller.applyCoupon(jwt, couponRequest), cart);
        assertSuccess(controller.removeCoupon(jwt), cart);
        assertSuccess(controller.estimateCheckout(jwt), estimate);
        verify(clearCartUseCase).clear(USER_ID);
    }

    @Test
    void internalRemoveItemAcceptsValidInternalApiKey() {
        ResponseEntity<ApiResponse<Void>> response = controller.internalRemoveItem(USER_ID, "secret", PRODUCT_ID);

        assertSuccess(response, null);
        verify(removeItemUseCase).removeItem(USER_ID, PRODUCT_ID);
    }

    @Test
    void internalRemoveItemRejectsInvalidInternalApiKey() {
        assertThatThrownBy(() -> controller.internalRemoveItem(USER_ID, "wrong", PRODUCT_ID))
                .isInstanceOf(AppException.class);
    }

    private static CartResponse cartResponse() {
        return CartResponse.builder()
                .items(List.of())
                .subtotal(BigDecimal.ZERO)
                .platformFee(BigDecimal.ZERO)
                .discount(BigDecimal.ZERO)
                .total(BigDecimal.ZERO)
                .build();
    }

    private static <T> void assertSuccess(ResponseEntity<ApiResponse<T>> response, T expectedResult) {
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(200);
        assertThat(response.getBody().getMessage()).isEqualTo("Success");
        assertThat(response.getBody().getResult()).isEqualTo(expectedResult);
    }
}
