package com.digitalasset.cart_service.controller;

import com.digitalasset.cart_service.dto.request.*;
import com.digitalasset.cart_service.dto.response.*;
import com.digitalasset.cart_service.exception.AppException;
import com.digitalasset.cart_service.exception.ErrorCode;
import com.digitalasset.cart_service.usecase.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    @Value("${internal.api.key}")
    private String internalApiKey;

    private final GetCartUseCase getCartUseCase;
    private final AddToCartUseCase addToCartUseCase;
    private final RemoveItemUseCase removeItemUseCase;
    private final SyncCartUseCase syncCartUseCase;
    private final ValidateCartUseCase validateCartUseCase;
    private final CheckoutUseCase checkoutUseCase;
    private final ClearCartUseCase clearCartUseCase;
    private final ToggleSelectionUseCase toggleSelectionUseCase;
    private final RefreshCartUseCase refreshCartUseCase;
    private final ApplyCouponUseCase applyCouponUseCase;
    private final RemoveCouponUseCase removeCouponUseCase;
    private final EstimateCheckoutUseCase estimateCheckoutUseCase;

    // TODO: In real environment, extract userId from Jwt token
    // (@AuthenticationPrincipal Jwt principal).
    // Using @RequestHeader("X-User-Id") for simplicity in microservice context if
    // Gateway strips it, or we mock it.

    @GetMapping
    public ResponseEntity<ApiResponse<CartResponse>> getCart(@AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();
        return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                        .code(HttpStatus.OK.value())
                        .message("Success")
                        .result(getCartUseCase.getCart(userId))
                        .build());
    }

    @PostMapping("/items")
    public ResponseEntity<ApiResponse<CartResponse>> addItem(@AuthenticationPrincipal Jwt jwt,
                    @RequestBody AddItemRequest request) {
        String userId = jwt.getSubject();
        return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                        .code(HttpStatus.OK.value())
                        .message("Success")
                        .result(addToCartUseCase.addProduct(userId, request.getProductId()))
                        .build());
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<ApiResponse<CartResponse>> removeItem(@AuthenticationPrincipal Jwt jwt,
                    @RequestHeader(value = "X-User-Id", required = false) String xUserId,
                    @PathVariable UUID productId) {
        String userId = (xUserId != null && !xUserId.isBlank()) ? xUserId : jwt.getSubject();
        return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                        .code(HttpStatus.OK.value())
                        .message("Success")
                        .result(removeItemUseCase.removeItem(userId, productId))
                        .build());
    }

    @PutMapping("/sync")
    public ResponseEntity<ApiResponse<CartResponse>> syncCart(@AuthenticationPrincipal Jwt jwt,
                    @RequestBody SyncCartPayload payload) {
        String userId = jwt.getSubject();
        return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                        .code(HttpStatus.OK.value())
                        .message("Success")
                        .result(syncCartUseCase.syncGuestCart(userId, payload))
                        .build());
    }

    @PostMapping("/validate")
    public ResponseEntity<ApiResponse<ValidationReport>> validateCart(@AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();
        return ResponseEntity.ok(ApiResponse.<ValidationReport>builder()
                        .code(HttpStatus.OK.value())
                        .message("Success")
                        .result(validateCartUseCase.validateCart(userId))
                        .build());
    }

    @PostMapping("/checkout")
    public ResponseEntity<ApiResponse<CheckoutPayload>> proceedToCheckout(
                    @AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();
        return ResponseEntity.ok(ApiResponse.<CheckoutPayload>builder()
                        .code(HttpStatus.OK.value())
                        .message("Success")
                        .result(checkoutUseCase.proceedToCheckout(userId))
                        .build());
    }

    @DeleteMapping
    public ResponseEntity<ApiResponse<Void>> clearCart(
                    @AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();

        clearCartUseCase.clear(userId);
        return ResponseEntity.ok(ApiResponse.<Void>builder()
                        .code(HttpStatus.OK.value())
                        .message("Success")
                        .result(null)
                        .build());
    }

    @PatchMapping("/items/{productId}/selection")
    public ResponseEntity<ApiResponse<CartResponse>> toggleSelection(
                    @AuthenticationPrincipal Jwt jwt,
                    @PathVariable UUID productId,
                    @RequestBody ToggleSelectionRequest request) {
        String userId = jwt.getSubject();

        return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                        .code(HttpStatus.OK.value())
                        .message("Success")
                        .result(toggleSelectionUseCase.toggle(userId, productId, request.isSelected()))
                        .build());
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<CartResponse>> refreshCart(
                    @AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();

        return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                        .code(HttpStatus.OK.value())
                        .message("Success")
                        .result(refreshCartUseCase.refresh(userId))
                        .build());
    }

    @PostMapping("/coupon")
    public ResponseEntity<ApiResponse<CartResponse>> applyCoupon(
                    @AuthenticationPrincipal Jwt jwt,
                    @RequestBody ApplyCouponRequest request) {
        String userId = jwt.getSubject();

        return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                        .code(HttpStatus.OK.value())
                        .message("Success")
                        .result(applyCouponUseCase.apply(userId, request.getCouponCode()))
                        .build());
    }

    @DeleteMapping("/coupon")
    public ResponseEntity<ApiResponse<CartResponse>> removeCoupon(
                    @AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();

        return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                        .code(HttpStatus.OK.value())
                        .message("Success")
                        .result(removeCouponUseCase.remove(userId))
                        .build());
    }

    @GetMapping("/estimate")
    public ResponseEntity<ApiResponse<CartEstimateResponse>> estimateCheckout(
                    @AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();

        return ResponseEntity.ok(ApiResponse.<CartEstimateResponse>builder()
                        .code(HttpStatus.OK.value())
                        .message("Success")
                        .result(estimateCheckoutUseCase.estimate(userId))
                        .build());
    }

    @DeleteMapping("/internal/items/{productId}")
    public ResponseEntity<ApiResponse<Void>> internalRemoveItem(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-Internal-API-Key") String internalKey,
            @PathVariable UUID productId) {

        // Kiểm tra key
        if (!internalApiKey.equals(internalKey)) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        // Gọi use case xóa item
        removeItemUseCase.removeItem(userId, productId);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
