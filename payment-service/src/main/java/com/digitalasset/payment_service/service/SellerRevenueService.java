package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.dto.response.DailyRevenueResponse;
import com.digitalasset.payment_service.dto.response.RevenueStatsResponse;
import com.digitalasset.payment_service.repository.OrderItemRepository;
import com.digitalasset.payment_service.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SellerRevenueService {
    private final OrderItemRepository orderItemRepository;
    private final OrderRepository orderRepository;

    @Transactional(readOnly = true)
    public RevenueStatsResponse getRevenueStats(UUID sellerId, String period, LocalDate startDate, LocalDate endDate) {
        log.info("Getting revenue stats for seller: {}, period: {}, from {} to {}",
                sellerId, period, startDate, endDate);

        LocalDateTime startDateTime = startDate.atStartOfDay();
        LocalDateTime endDateTime = endDate.atTime(LocalTime.MAX);

        // Tính doanh thu trong kỳ
        BigDecimal currentRevenue = calculateRevenue(sellerId, startDateTime, endDateTime);

        // Tính doanh thu kỳ trước
        long daysDiff = java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate) + 1;
        LocalDate previousStartDate = startDate.minusDays(daysDiff);
        LocalDate previousEndDate = startDate.minusDays(1);
        LocalDateTime previousStartDateTime = previousStartDate.atStartOfDay();
        LocalDateTime previousEndDateTime = previousEndDate.atTime(LocalTime.MAX);
        BigDecimal previousRevenue = calculateRevenue(sellerId, previousStartDateTime, previousEndDateTime);

        // Tính tăng trưởng
        BigDecimal growthPercentage = BigDecimal.ZERO;
        if (previousRevenue.compareTo(BigDecimal.ZERO) > 0) {
            growthPercentage = currentRevenue.subtract(previousRevenue)
                    .divide(previousRevenue, 4, RoundingMode.HALF_UP)
                    .multiply(new BigDecimal("100"));
        }

        // Tính các chỉ số khác
        Long totalOrders = countOrders(sellerId, startDateTime, endDateTime);
        Long totalItemsSold = countItemsSold(sellerId, startDateTime, endDateTime);
        Long uniqueCustomers = countUniqueCustomers(sellerId, startDateTime, endDateTime);

        BigDecimal averageOrderValue = totalOrders > 0
                ? currentRevenue.divide(BigDecimal.valueOf(totalOrders), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return RevenueStatsResponse.builder()
                .totalRevenue(currentRevenue)
                .previousPeriodRevenue(previousRevenue)
                .growthPercentage(growthPercentage)
                .averageOrderValue(averageOrderValue)
                .totalOrders(totalOrders)
                .totalItemsSold(totalItemsSold)
                .uniqueCustomers(uniqueCustomers)
                .build();
    }

    @Transactional(readOnly = true)
    public List<DailyRevenueResponse> getDailyRevenue(UUID sellerId, int year, int month) {
        log.info("Getting daily revenue for seller: {}, {}-{}", sellerId, year, month);

        YearMonth yearMonth = YearMonth.of(year, month);
        int daysInMonth = yearMonth.lengthOfMonth();
        List<DailyRevenueResponse> result = new ArrayList<>();

        for (int day = 1; day <= daysInMonth; day++) {
            LocalDate date = LocalDate.of(year, month, day);
            LocalDateTime startOfDay = date.atStartOfDay();
            LocalDateTime endOfDay = date.atTime(LocalTime.MAX);

            BigDecimal revenue = calculateRevenue(sellerId, startOfDay, endOfDay);
            Long orderCount = countOrders(sellerId, startOfDay, endOfDay);

            result.add(DailyRevenueResponse.builder()
                    .date(date)
                    .revenue(revenue)
                    .orderCount(orderCount)
                    .build());
        }

        return result;
    }

    private BigDecimal calculateRevenue(UUID sellerId, LocalDateTime startDate, LocalDateTime endDate) {
        return orderItemRepository.getTotalEarningsBySellerAndDateRange(sellerId, startDate, endDate);
    }

    private Long countOrders(UUID sellerId, LocalDateTime startDate, LocalDateTime endDate) {
        return orderItemRepository.countDistinctOrdersBySellerAndDateRange(sellerId, startDate, endDate);
    }

    private Long countItemsSold(UUID sellerId, LocalDateTime startDate, LocalDateTime endDate) {
        return orderItemRepository.countTotalItemsSoldBySellerAndDateRange(sellerId, startDate, endDate);
    }

    private Long countUniqueCustomers(UUID sellerId, LocalDateTime startDate, LocalDateTime endDate) {
        return orderItemRepository.countDistinctCustomersBySellerAndDateRange(sellerId, startDate, endDate);
    }
}
