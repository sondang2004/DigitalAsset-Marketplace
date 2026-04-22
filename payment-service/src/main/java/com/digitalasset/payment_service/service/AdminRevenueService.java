package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.dto.response.DailyRevenueResponse;
import com.digitalasset.payment_service.dto.response.RevenueStatsAdminResponse;
import com.digitalasset.payment_service.repository.OrderItemRepository;
import com.digitalasset.payment_service.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminRevenueService {
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    public RevenueStatsAdminResponse getRevenueStats() {
        BigDecimal totalRevenue = orderRepository.getTotalRevenueByStatus(OrderStatus.PAID);
        if (totalRevenue == null) totalRevenue = BigDecimal.ZERO;

        Long totalOrders = orderRepository.countByStatus(OrderStatus.PAID);
        if (totalOrders == null) totalOrders = 0L;

        Long totalItemsSold = orderItemRepository.countTotalItemsSoldByStatus(OrderStatus.PAID);
        if (totalItemsSold == null) totalItemsSold = 0L;

        return RevenueStatsAdminResponse.builder()
                .totalRevenue(totalRevenue)
                .totalOrders(totalOrders)
                .totalItemsSold(totalItemsSold)
                .build();
    }

    public List<DailyRevenueResponse> getDailyRevenue(LocalDate startDate, LocalDate endDate) {
        LocalDateTime start = startDate.atStartOfDay();
        LocalDateTime end = endDate.atTime(LocalTime.MAX);

        List<Object[]> results = orderRepository.getDailyRevenue(OrderStatus.PAID, start, end);

        // Tạo map để fill các ngày không có đơn hàng (revenue = 0)
        Map<LocalDate, DailyRevenueResponse> revenueMap = new HashMap<>();
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            revenueMap.put(date, DailyRevenueResponse.builder().date(date).revenue(BigDecimal.ZERO).orderCount(0L).build());
        }

        for (Object[] row : results) {
            LocalDate date = ((java.sql.Date) row[0]).toLocalDate();
            BigDecimal revenue = (BigDecimal) row[1];
            Long orderCount = (Long) row[2];
            revenueMap.put(date, DailyRevenueResponse.builder().date(date).revenue(revenue).orderCount(orderCount).build());
        }

        return new ArrayList<>(revenueMap.values());
    }
}
