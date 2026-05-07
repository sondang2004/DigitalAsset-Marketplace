package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.dto.response.TopProductResponse;
import com.digitalasset.payment_service.repository.OrderItemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SellerTopProductsService {
    private final OrderItemRepository orderItemRepository;

    @Transactional(readOnly = true)
    public List<TopProductResponse> getTopProducts(UUID sellerId, int limit, String period) {
        log.info("Getting top {} products for seller: {}, period: {}", limit, sellerId, period);

        LocalDateTime startDate = null;
        LocalDateTime endDate = LocalDateTime.now();

        if ("THIS_MONTH".equals(period)) {
            YearMonth thisMonth = YearMonth.now();
            startDate = thisMonth.atDay(1).atStartOfDay();
        } else if ("THIS_WEEK".equals(period)) {
            startDate = LocalDateTime.now().minusDays(7);
        }
        
        Pageable pageable = PageRequest.of(0, limit);
        List<Object[]> results;
        if (startDate != null) {
            results = orderItemRepository.findTopSellingProductsBySellerAndDateRange(
                    sellerId, startDate, endDate, limit);
        } else {
            results = orderItemRepository.findTopSellingProductsBySeller(sellerId, pageable);
        }

        AtomicInteger rank = new AtomicInteger(1);
        return results.stream()
                .map(row -> TopProductResponse.builder()
                        .productId((UUID) row[0])
                        .productTitle((String) row[1])
                        .totalQuantitySold((Long) row[2])
                        .totalRevenue((java.math.BigDecimal) row[3])
                        .averagePrice(row[3] != null && row[2] != null && (Long) row[2] > 0
                                ? ((java.math.BigDecimal) row[3]).divide(java.math.BigDecimal.valueOf((Long) row[2]), 2, java.math.RoundingMode.HALF_UP)
                                : java.math.BigDecimal.ZERO)
                        .rank(rank.getAndIncrement())
                        .build())
                .collect(Collectors.toList());
    }
}
