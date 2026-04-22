package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.dto.response.AdminOrderListResponse;
import com.digitalasset.payment_service.dto.response.AdminOrderResponse;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.service.AdminOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/orders")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminOrderController {
    private final AdminOrderService adminOrderService;

    @GetMapping
    public ApiResponse<Page<AdminOrderListResponse>> getAllOrders(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {

        Sort sort = Sort.by(Sort.Direction.fromString(sortDir), sortBy);
        Pageable pageable = PageRequest.of(page, size, sort);
        Page<AdminOrderListResponse> orders = adminOrderService.getAllOrders(status, pageable);
        return ApiResponse.success(orders);
    }

    @GetMapping("/{id}")
    public ApiResponse<AdminOrderResponse> getOrderById(@PathVariable UUID id) {
        AdminOrderResponse order = adminOrderService.getOrderById(id);
        return ApiResponse.success(order);
    }
}
