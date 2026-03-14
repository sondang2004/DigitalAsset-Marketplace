package com.digitalasset.product_service.service;

import com.digitalasset.product_service.dto.FileScanJobMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ScanMessagePublisher {

    private final RabbitTemplate rabbitTemplate;

    @Value("${app.rabbitmq.exchange}")
    private String exchange;

    @Value("${app.rabbitmq.scan-routing-key}")
    private String routingKey;

    public void publishScanJob(UUID fileUuid) {
        log.info("Publishing scan job for file UUID: {}", fileUuid);
        FileScanJobMessage message = FileScanJobMessage.builder().fileUuid(fileUuid).build();
        rabbitTemplate.convertAndSend(exchange, routingKey, message);
    }
}
