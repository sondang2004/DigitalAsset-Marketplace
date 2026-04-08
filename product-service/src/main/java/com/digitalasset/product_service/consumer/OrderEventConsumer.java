package com.digitalasset.product_service.consumer;

import com.digitalasset.product_service.dto.OrderCompletedEvent;
import com.digitalasset.product_service.entity.License;
import com.digitalasset.product_service.entity.LicenseStatus;
import com.digitalasset.product_service.entity.LicenseType;
import com.digitalasset.product_service.repository.LicenseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class OrderEventConsumer {

    private final LicenseRepository licenseRepository;

    @RabbitListener(queues = "${app.rabbitmq.order-completed-queue:order.completed.queue}")
    public void handleOrderCompletedEvent(OrderCompletedEvent event) {
        log.info("Received OrderCompletedEvent for Order ID: {} and Product ID: {}", event.getOrderId(), event.getProductId());

        Optional<License> existingLicense = licenseRepository.findByOrderId(event.getOrderId());
        if (existingLicense.isPresent()) {
            log.warn("License already exists for Order ID: {}. Skipping.", event.getOrderId());
            return;
        }

        License newLicense = License.builder()
                .buyerId(event.getBuyerId())
                .productId(event.getProductId())
                .orderId(event.getOrderId())
                .type(LicenseType.PERSONAL) // Assuming default or deriving from event
                .maxDownloads(10) // Example hardcoded limit, would come from Product metadata ideally
                .downloadCount(0)
                .status(LicenseStatus.ACTIVE)
                .build();

        licenseRepository.save(newLicense);
        log.info("Successfully generated License for Buyer ID: {} and Product ID: {}", event.getBuyerId(), event.getProductId());
    }
}
