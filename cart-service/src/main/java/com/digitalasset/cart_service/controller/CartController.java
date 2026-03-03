package com.digitalasset.cart_service.controller;

import com.digitalasset.cart_service.dto.request.*;
import com.digitalasset.cart_service.dto.response.*;
import com.digitalasset.cart_service.usecase.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

        private final GetCartUseCase getCartUseCase;
        private final AddToCartUseCase addToCartUseCase;
        private final RemoveItemUseCase removeItemUseCase;
        private final SyncCartUseCase syncCartUseCase;
        private final ValidateCartUseCase validateCartUseCase;
        private final CheckoutUseCase checkoutUseCase;
        private final UpdateQuantityUseCase updateQuantityUseCase;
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
        public ResponseEntity<ApiResponse<CartResponse>> getCart(@RequestHeader("X-User-Id") String userId) {
                return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(getCartUseCase.getCart(userId))
                                .build());
        }

        @PostMapping("/items")
        public ResponseEntity<ApiResponse<CartResponse>> addItem(@RequestHeader("X-User-Id") String userId,
                        @RequestBody AddItemRequest request) {
                return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(addToCartUseCase.addProduct(userId, request.getProductId()))
                                .build());
        }

        @DeleteMapping("/items/{productId}")
        public ResponseEntity<ApiResponse<CartResponse>> removeItem(@RequestHeader("X-User-Id") String userId,
                        @PathVariable UUID productId) {
                return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(removeItemUseCase.removeItem(userId, productId))
                                .build());
        }

        @PutMapping("/sync")
        public ResponseEntity<ApiResponse<CartResponse>> syncCart(@RequestHeader("X-User-Id") String userId,
                        @RequestBody SyncCartPayload payload) {
                return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(syncCartUseCase.syncGuestCart(userId, payload))
                                .build());
        }

        @PostMapping("/validate")
        public ResponseEntity<ApiResponse<ValidationReport>> validateCart(@RequestHeader("X-User-Id") String userId) {
                return ResponseEntity.ok(ApiResponse.<ValidationReport>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(validateCartUseCase.validateCart(userId))
                                .build());
        }

        @PostMapping("/checkout")
        public ResponseEntity<ApiResponse<CheckoutPayload>> proceedToCheckout(
                        @RequestHeader("X-User-Id") String userId) {
                return ResponseEntity.ok(ApiResponse.<CheckoutPayload>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(checkoutUseCase.proceedToCheckout(userId))
                                .build());
        }

        @PatchMapping("/items/{productId}")
        public ResponseEntity<ApiResponse<CartResponse>> updateQuantity(
                        @RequestHeader("X-User-Id") String userId,
                        @PathVariable UUID productId,
                        @RequestBody UpdateQuantityRequest request) {

                return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(updateQuantityUseCase.updateQuantity(userId, productId, request.getQuantity()))
                                .build());
        }

        @DeleteMapping
        public ResponseEntity<ApiResponse<Void>> clearCart(
                        @RequestHeader("X-User-Id") String userId) {

                clearCartUseCase.clear(userId);
                return ResponseEntity.ok(ApiResponse.<Void>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(null)
                                .build());
        }

        @PatchMapping("/items/{productId}/selection")
        public ResponseEntity<ApiResponse<CartResponse>> toggleSelection(
                        @RequestHeader("X-User-Id") String userId,
                        @PathVariable UUID productId,
                        @RequestBody ToggleSelectionRequest request) {

                return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(toggleSelectionUseCase.toggle(userId, productId, request.isSelected()))
                                .build());
        }

        @PostMapping("/refresh")
        public ResponseEntity<ApiResponse<CartResponse>> refreshCart(
                        @RequestHeader("X-User-Id") String userId) {

                return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(refreshCartUseCase.refresh(userId))
                                .build());
        }

        @PostMapping("/coupon")
        public ResponseEntity<ApiResponse<CartResponse>> applyCoupon(
                        @RequestHeader("X-User-Id") String userId,
                        @RequestBody ApplyCouponRequest request) {

                return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(applyCouponUseCase.apply(userId, request.getCouponCode()))
                                .build());
        }

        @DeleteMapping("/coupon")
        public ResponseEntity<ApiResponse<CartResponse>> removeCoupon(
                        @RequestHeader("X-User-Id") String userId) {

                return ResponseEntity.ok(ApiResponse.<CartResponse>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(removeCouponUseCase.remove(userId))
                                .build());
        }

        @GetMapping("/estimate")
        public ResponseEntity<ApiResponse<CartEstimateResponse>> estimateCheckout(
                        @RequestHeader("X-User-Id") String userId) {

                return ResponseEntity.ok(ApiResponse.<CartEstimateResponse>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(estimateCheckoutUseCase.estimate(userId))
                                .build());
        }
}
