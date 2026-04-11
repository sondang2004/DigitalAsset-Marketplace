package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.dto.response.SellerStatsResponse;
import com.digitalasset.payment_service.repository.OrderItemRepository;
import com.digitalasset.payment_service.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SellerStatsService {
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    @Transactional(readOnly = true)
    public SellerStatsResponse getSellerStats(UUID sellerId) {
        //Tính số sp đã bán
        Long totalItemSold = orderItemRepository.countTotalItemsSoldBySeller(sellerId);
        if (totalItemSold == null)  totalItemSold = 0L;

        //Tính tổng doanh thu
        BigDecimal totalEarnings = orderItemRepository.getTotalEarningsBySeller(sellerId);
        if (totalEarnings == null)  totalEarnings = BigDecimal.ZERO;

        //Tính số đơn hàng hoàn thành
        Long totalOrders = orderRepository.countOrdersBySeller(sellerId, OrderStatus.PAID);

        //Tính số khách hàng
        Long uniqueCustomers = orderRepository.countDistinctCustomersBySeller(sellerId, OrderStatus.PAID);

        //Tính giá trị trung bình mỗi đơn hàng
        BigDecimal averageOrderValue = totalOrders > 0
                ? totalEarnings.divide(BigDecimal.valueOf(totalOrders), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return SellerStatsResponse.builder()
                .totalItemSold(totalItemSold)
                .totalEarnings(totalEarnings)
                .totalOrders(totalOrders)
                .averageOrderValue(averageOrderValue)
                .uniqueCustomers(uniqueCustomers)
                .build();
    }
}
