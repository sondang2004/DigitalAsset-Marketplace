package com.digitalasset.cart_service.service;

import com.digitalasset.cart_service.client.ProductServiceClient;
import com.digitalasset.cart_service.dto.request.*;
import com.digitalasset.cart_service.dto.response.*;
import com.digitalasset.cart_service.usecase.*;
import com.digitalasset.cart_service.entity.Cart;
import com.digitalasset.cart_service.entity.CartItem;
import com.digitalasset.cart_service.exception.AlreadyOwnedException;
import com.digitalasset.cart_service.exception.ProductUnavailableException;
import com.digitalasset.cart_service.repository.CartItemRepository;
import com.digitalasset.cart_service.repository.CartRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CartServiceImpl implements
        GetCartUseCase,
        AddToCartUseCase,
        RemoveItemUseCase,
        SyncCartUseCase,
        ValidateCartUseCase,
        CheckoutUseCase,
        ClearCartUseCase,
        ToggleSelectionUseCase,
        RefreshCartUseCase,
        ApplyCouponUseCase,
        RemoveCouponUseCase,
        EstimateCheckoutUseCase {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductServiceClient productServiceClient;

    private static final BigDecimal PLATFORM_FEE_RATE = new BigDecimal("0.10");
    
    public BigDecimal getCurrentCommissionRate() {
        try {
            PlatformSettingsResponse settings = productServiceClient.getPlatformSettings();
            if (settings != null && settings.getCommission() != null) {
                Integer percent = settings.getCommission();
                return BigDecimal.valueOf(percent)
                        .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
            }
        } catch (Exception e) {
            log.error("Failed to fetch platform settings, using default rate", e);
        }
        return PLATFORM_FEE_RATE;
    }

    @Override
    @Transactional(readOnly = true)
    public CartResponse getCart(String userId) {
        Cart cart = getOrCreateCart(userId);
        return mapToCartResponse(cart);
    }

    @Override
    @Transactional
    public CartResponse addProduct(String userId, UUID productId) {
        Cart cart = getOrCreateCart(userId);

        boolean exists = cart.getItems().stream()
                .anyMatch(item -> item.getProductId().equals(productId));
        if (exists) {
            throw new IllegalStateException("Product already in cart.");
        }
        // Validate Product Availability and Price
        ApiResponse<ProductResponse> response =
                productServiceClient.getProduct(productId);
        ProductResponse product =
                response != null ? response.getResult() : null;
        if (product == null || !"APPROVED".equals(product.getStatus())) {
            throw new ProductUnavailableException("Product is not available or not approved.");
        }

        // Prevent adding own product
        if (userId.equals(product.getSellerId().toString())) {
            throw new AlreadyOwnedException("Cannot buy your own product.");
        }

        // Prevent adding already owned product
        OwnershipResponse ownershipResponse = null;
        try {
            ownershipResponse = productServiceClient.checkOwnership(productId);
        } catch (Exception e) {
            // Ignore failure because Feign might throw 401 if token is missing
            System.err.println("Could not verify ownership: " + e.getMessage());
        }
        if (ownershipResponse != null && ownershipResponse.isOwned()) {
            throw new AlreadyOwnedException("You already own this product.");
        }

        // Create CartItem
        CartItem item = CartItem.builder()
                .productId(product.getId())
                .productName(product.getTitle())
                .productImageUrl(product.getProductImageUrl())
                .sellerId(product.getSellerId())
                .addedPrice(product.getPrice())
                .quantity(1)
                .isSelected(true)
                .build();

        // Cart Entity handles Capacity and Duplicate logic
        cart.addItem(item);
        cartRepository.save(cart);

        return mapToCartResponse(cart);
    }

    @Override
    @Transactional
    public CartResponse removeItem(String userId, UUID productId) {
        Cart cart = getOrCreateCart(userId);
        cart.removeItem(productId);
        cartRepository.save(cart);
        return mapToCartResponse(cart);
    }

    @Override
    @Transactional
    public CartResponse syncGuestCart(String userId, SyncCartPayload payload) {
        Cart cart = getOrCreateCart(userId);

        for (UUID productId : payload.getProductIds()) {
            try {
                // Ignore if already in cart
                boolean alreadyInCart = cart.getItems().stream()
                        .anyMatch(item -> item.getProductId().equals(productId));
                if (alreadyInCart)
                    continue;

                // Capacity check
                if (cart.getItems().size() >= 50)
                    break;

                ApiResponse<ProductResponse> response =
                        productServiceClient.getProduct(productId);

                ProductResponse product =
                        response != null ? response.getResult() : null;

                if (product != null && "APPROVED".equals(product.getStatus())) {
                    OwnershipResponse ownership = null;
                    try {
                        ownership = productServiceClient.checkOwnership(productId);
                    } catch (Exception e) {
                        System.err.println("Could not verify ownership during sync: " + e.getMessage());
                    }
                    if ((ownership == null || !ownership.isOwned()) && !userId.equals(product.getSellerId().toString())) {

                        CartItem item = CartItem.builder()
                                .productId(product.getId())
                                .productName(product.getTitle())
                                .productImageUrl(product.getProductImageUrl())
                                .sellerId(product.getSellerId())
                                .addedPrice(product.getPrice())
                                .build();
                        cart.addItem(item);
                    }
                }
            } catch (Exception e) {
                // Log and continue to merge remaining items
                System.err.println("Failed to sync item " + productId + ": " + e.getMessage());
            }
        }

        cartRepository.save(cart);
        return mapToCartResponse(cart);
    }

    @Override
    @Transactional
    public ValidationReport validateCart(String userId) {
        Cart cart = getOrCreateCart(userId);
        boolean isValid = true;
        Map<UUID, List<String>> errors = new HashMap<>();

        for (CartItem item : cart.getItems()) {
            if (!Boolean.TRUE.equals(item.getIsSelected())) continue;
            List<String> itemWarnings = new ArrayList<>();
            try {
                ApiResponse<ProductResponse> response =
                        productServiceClient.getProduct(item.getProductId());

                ProductResponse product =
                        response != null ? response.getResult() : null;
                if (product == null || !"APPROVED".equals(product.getStatus())) {
                    itemWarnings.add("Product is no longer available.");
                    isValid = false;
                } else {
                    // Check ownership
                    try {
                        OwnershipResponse ownership = productServiceClient.checkOwnership(item.getProductId());
                        if (ownership != null && ownership.isOwned()) {
                            itemWarnings.add("You already own this product.");
                            isValid = false;
                        }
                    } catch (Exception e) {
                        System.err.println("Could not verify ownership during validation: " + e.getMessage());
                    }

                    // Check prices
                    BigDecimal addedPrice = item.getAddedPrice();
                    BigDecimal currentPrice = product.getPrice();

                    if (addedPrice.compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal diff = currentPrice.subtract(addedPrice).abs();
                        BigDecimal changePercentage = diff.divide(addedPrice, 4, RoundingMode.HALF_UP)
                                .multiply(new BigDecimal("100"));

                        if (changePercentage.compareTo(new BigDecimal("10")) > 0) {
                            itemWarnings.add("Price changed by more than 10%. Item is invalid.");
                            isValid = false;
                        } else if (changePercentage.compareTo(new BigDecimal("5")) > 0) {
                            itemWarnings.add("Price changed by more than 5%.");
                        }
                    }
                }
            } catch (Exception e) {
                itemWarnings.add("Failed to validate product.");
                isValid = false;
            }

            if (!itemWarnings.isEmpty()) {
                errors.put(item.getProductId(), itemWarnings);
                isValid = false;
            }
        }

        return new ValidationReport(isValid, errors);
    }

    @Override
    @Transactional(readOnly = true)
    public CheckoutPayload proceedToCheckout(String userId) {
        ValidationReport report = validateCart(userId);
        if (!report.isValid()) {
            throw new RuntimeException("Cart contains invalid items. Please review warnings.");
        }
        Cart cart = getOrCreateCart(userId);
        List<CartItem> selectedItems = cart.getItems().stream()
                .filter(item -> Boolean.TRUE.equals(item.getIsSelected()))
                .toList();

        BigDecimal subtotal = BigDecimal.ZERO;
        List<CartItemDto> selectedItemDtos = new ArrayList<>();
        for (CartItem item : selectedItems) {
            subtotal = subtotal.add(item.getAddedPrice());
            selectedItemDtos.add(CartItemDto.builder()
                    .productId(item.getProductId())
                    .productName(item.getProductName())
                    .productImageUrl(item.getProductImageUrl())
                    .sellerId(item.getSellerId())
                    .addedPrice(item.getAddedPrice())
                    .currentPrice(item.getAddedPrice())
                    .isSelected(true)
                    .warnings(new ArrayList<>())
                    .build());
        }

        BigDecimal discount = BigDecimal.ZERO;
        if (cart.getCouponCode() != null && !cart.getCouponCode().isBlank()) {
            discount = subtotal.multiply(new BigDecimal("0.10")).setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal afterDiscount = subtotal.subtract(discount);
        BigDecimal platformFeeRate = getCurrentCommissionRate();
        BigDecimal platformFee = afterDiscount.multiply(platformFeeRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = afterDiscount.add(platformFee).setScale(2, RoundingMode.HALF_UP);

        return CheckoutPayload.builder()
                .userId(userId)
                .items(selectedItemDtos)
                .subtotal(subtotal)
                .platformFee(platformFee)
                .total(total)
                .build();
    }

    @Override
    @Transactional
    public void clear(String userId) {
        Cart cart = getOrCreateCart(userId);
        cart.getItems().clear();
        cart.setCouponCode(null);
        cartRepository.save(cart);
    }

    @Override
    @Transactional
    public CartResponse toggle(String userId, UUID productId, boolean isSelected) {
        Cart cart = getOrCreateCart(userId);
        cart.getItems().stream()
                .filter(item -> item.getProductId().equals(productId))
                .findFirst()
                .ifPresent(item -> item.setIsSelected(isSelected));
        cartRepository.save(cart);
        return mapToCartResponse(cart);
    }

    @Override
    @Transactional
    public CartResponse refresh(String userId) {
        Cart cart = getOrCreateCart(userId);
        for (CartItem item : cart.getItems()) {
            try {
                ApiResponse<ProductResponse> response =
                        productServiceClient.getProduct(item.getProductId());

                ProductResponse product =
                        response != null ? response.getResult() : null;
                if (product != null) {
                    item.setAddedPrice(product.getPrice());
                }
            } catch (Exception e) {
                // Ignore individual failures to allow cart updates
            }
        }
        cartRepository.save(cart);
        return mapToCartResponse(cart);
    }

    @Override
    @Transactional
    public CartResponse apply(String userId, String couponCode) {
        Cart cart = getOrCreateCart(userId);
        cart.setCouponCode(couponCode);
        cartRepository.save(cart);
        return mapToCartResponse(cart);
    }

    @Override
    @Transactional
    public CartResponse remove(String userId) {
        Cart cart = getOrCreateCart(userId);
        cart.setCouponCode(null);
        cartRepository.save(cart);
        return mapToCartResponse(cart);
    }

    @Override
    @Transactional(readOnly = true)
    public CartEstimateResponse estimate(String userId) {
        Cart cart = getOrCreateCart(userId);
        CartResponse response = mapToCartResponse(cart);

        return CartEstimateResponse.builder()
                .subtotal(response.getSubtotal())
                .shipping(BigDecimal.ZERO) // Digital goods
                .tax(BigDecimal.ZERO) // Implement tax logic if needed
                .platformFee(response.getPlatformFee())
                .discount(response.getDiscount())
                .total(response.getTotal())
                .build();
    }

    @Override
    @Transactional
    public CartResponse removeItems(String userId, List<UUID> productIds) {
        Cart cart = getOrCreateCart(userId);
        for (UUID productId : productIds) {
            cart.removeItem(productId);
        }
        cartRepository.save(cart);
        return mapToCartResponse(cart);
    }

    // --- Helper Methods ---

    private Cart getOrCreateCart(String userId) {
        return cartRepository.findByUserId(userId)
                .orElseGet(() -> {
                    Cart newCart = Cart.builder().userId(userId).build();
                    return cartRepository.save(newCart);
                });
    }

    private CartResponse mapToCartResponse(Cart cart) {
        List<CartItemDto> itemDtos = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;

        for (CartItem item : cart.getItems()) {
            CartItemDto dto = CartItemDto.builder()
                    .productId(item.getProductId())
                    .productName(item.getProductName())
                    .productImageUrl(item.getProductImageUrl())
                    .sellerId(item.getSellerId())
                    .addedPrice(item.getAddedPrice())
                    .currentPrice(item.getAddedPrice())
                    .isSelected(item.getIsSelected() != null && item.getIsSelected())
                    .warnings(new ArrayList<>())
                    .build();
            itemDtos.add(dto);

            if (Boolean.TRUE.equals(item.getIsSelected())) {
                BigDecimal itemTotal = item.getAddedPrice();
                subtotal = subtotal.add(itemTotal);
            }
        }

        BigDecimal discount = BigDecimal.ZERO;
        if (cart.getCouponCode() != null && !cart.getCouponCode().isBlank()) {
            // Mock fixed 10% discount for valid coupons
            discount = subtotal.multiply(new BigDecimal("0.10")).setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal afterDiscount = subtotal.subtract(discount);
        BigDecimal platformFeeRate = getCurrentCommissionRate();
        BigDecimal platformFee = afterDiscount.multiply(platformFeeRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = afterDiscount.add(platformFee).setScale(2, RoundingMode.HALF_UP);

        return CartResponse.builder()
                .items(itemDtos)
                .subtotal(subtotal)
                .platformFee(platformFee)
                .discount(discount)
                .couponCode(cart.getCouponCode())
                .total(total)
                .build();
    }
}
