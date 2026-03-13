package com.digitalasset.payment_service.repository;

import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OrderItemRepository extends JpaRepository<OrderItem, UUID> {
    List<OrderItem> findByOrderId(UUID orderId);
    @Query("SELECT COUNT(DISTINCT oi.productId) FROM OrderItem oi WHERE oi.order.userId = :userId AND oi.order.status = 'PAID'")
    long countDistinctProductsByUserId(@Param("userId") String userId);

    @Query("SELECT oi FROM OrderItem oi WHERE oi.order.userId = :userId AND oi.order.status = :status")
    Page<OrderItem> findByUserIdAndOrderStatus(@Param("userId") String userId,
                                               @Param("status") OrderStatus status,
                                               Pageable pageable);
}
