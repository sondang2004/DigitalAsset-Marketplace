package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.dto.response.TopProductResponse;
import com.digitalasset.payment_service.repository.OrderItemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class TopProductsService {
    private final OrderItemRepository orderItemRepository;

    @Transactional(readOnly = true)
    public List<TopProductResponse> getTopSellingProducts(int limit) {
        log.info("Getting top {} selling products", limit);

        Pageable pageable = PageRequest.of(0, limit);
        List<Object[]> results = orderItemRepository.findTopSellingProducts(pageable);

        List<TopProductResponse> topProducts = new ArrayList<>();
        int rank = 1;

        for (Object[] row : results) {
            UUID productId = (UUID) row[0];
            Long totalQuantity = (Long) row[1];
            BigDecimal totalRevenue = (BigDecimal) row[2];

            TopProductResponse response = TopProductResponse.builder()
                    .productId(productId)
                    .totalQuantitySold(totalQuantity != null ? totalQuantity : 0L)
                    .totalRevenue(totalRevenue != null ? totalRevenue : BigDecimal.ZERO)
                    .rank(rank++)
                    .build();

            topProducts.add(response);
        }

        return topProducts;
    }
}
