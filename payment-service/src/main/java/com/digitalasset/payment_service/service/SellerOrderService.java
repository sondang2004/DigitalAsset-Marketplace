package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.client.UserServiceClient;
import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.SellerOrderResponse;
import com.digitalasset.payment_service.dto.response.UserInfoResponse;
import com.digitalasset.payment_service.repository.OrderItemRepository;
import com.digitalasset.payment_service.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SellerOrderService {

    private final OrderItemRepository orderItemRepository;
    private final OrderRepository orderRepository;
    private final PlatformFeeService platformFeeService;  // ⭐ Inject service mới
    private final UserServiceClient userServiceClient;

    @Transactional(readOnly = true)
    public Page<SellerOrderResponse> getSellerOrders(UUID sellerId, String status, Pageable pageable) {
        Page<OrderItem> orderItems = status != null && !status.isEmpty()
                ? orderItemRepository.findBySellerIdAndOrderStatus(sellerId, status, pageable)
                : orderItemRepository.findBySellerId(sellerId, pageable);

        // Lấy tỷ lệ phí động một lần cho toàn bộ trang
        BigDecimal platformFeeRate = platformFeeService.getCurrentCommissionRate();
        log.debug("Using platform fee rate: {} for seller: {}", platformFeeRate, sellerId);

        // Cache buyer info để tránh gọi user-service nhiều lần
        Map<String, UserInfoResponse> buyerCache = new HashMap<>();

        List<SellerOrderResponse> responses = orderItems.getContent().stream()
                .map(item -> toSellerOrderResponse(item, buyerCache, platformFeeRate))
                .collect(Collectors.toList());

        return new PageImpl<>(responses, pageable, orderItems.getTotalElements());
    }

    private SellerOrderResponse toSellerOrderResponse(OrderItem orderItem,
                                                      Map<String, UserInfoResponse> buyerCache,
                                                      BigDecimal platformFeeRate) {
        Order order = orderItem.getOrder();
        BigDecimal platformFee = orderItem.getPriceAtPurchase().multiply(platformFeeRate);
        BigDecimal netAmount = orderItem.getPriceAtPurchase().subtract(platformFee);

        // Lấy thông tin người mua (có cache)
        UserInfoResponse buyer = buyerCache.computeIfAbsent(order.getUserId(), userId -> {
            try {
                ApiResponse<UserInfoResponse> resp =
                        userServiceClient.getUserInfo(UUID.fromString(userId));
                return (resp != null && resp.getCode() == 200) ? resp.getResult() : null;
            } catch (Exception e) {
                log.warn("Cannot fetch buyer info for userId: {}", userId);
                return null;
            }
        });

        String buyerName = (buyer != null) ? buyer.getFirstName() + " " + buyer.getLastName() : "Khách hàng";
        String buyerEmail = (buyer != null) ? buyer.getEmail() : "";

        return SellerOrderResponse.builder()
                .orderId(order.getId())
                .productId(orderItem.getProductId())
                .productTitle(orderItem.getProductName()) // Sử dụng tên thật từ orderItem
                .buyerName(buyerName)
                .buyerEmail(buyerEmail)
                .priceAtPurchase(orderItem.getPriceAtPurchase())
                .platformFee(platformFee)
                .netAmount(netAmount)
                .status(order.getStatus().name())
                .createdAt(order.getCreatedAt())
                .paymentMethod("STRIPE")
                .build();
    }
}