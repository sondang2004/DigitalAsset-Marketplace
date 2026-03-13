package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OwnershipController {
    private final OrderRepository orderRepository;

    @GetMapping("/ownership")
    public boolean checkOwnership(
            @RequestParam String userId,
            @RequestParam UUID productId
    ) {
        return orderRepository.existsByUserIdAndStatusAndItemsProductId(userId, OrderStatus.PAID, productId);
    }
}
