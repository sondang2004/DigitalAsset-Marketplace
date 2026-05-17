package com.digitalasset.product_service.service;

import com.digitalasset.product_service.dto.FileScanJobMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ScanMessagePublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private ScanMessagePublisher scanMessagePublisher;

    @Test
    void publishScanJob_SendsCorrectMessage() {
        // Given
        UUID fileUuid = UUID.randomUUID();
        String exchange = "test-exchange";
        String routingKey = "test-routing-key";
        ReflectionTestUtils.setField(scanMessagePublisher, "exchange", exchange);
        ReflectionTestUtils.setField(scanMessagePublisher, "routingKey", routingKey);

        // When
        scanMessagePublisher.publishScanJob(fileUuid);

        // Then
        ArgumentCaptor<FileScanJobMessage> messageCaptor = ArgumentCaptor.forClass(FileScanJobMessage.class);
        verify(rabbitTemplate).convertAndSend(eq(exchange), eq(routingKey), messageCaptor.capture());

        FileScanJobMessage sentMessage = messageCaptor.getValue();
        assertThat(sentMessage.getFileUuid()).isEqualTo(fileUuid);
    }

    @Test
    void publishScanJob_HandlesMultipleCalls() {
        // Given
        String exchange = "exchange";
        String routingKey = "key";
        ReflectionTestUtils.setField(scanMessagePublisher, "exchange", exchange);
        ReflectionTestUtils.setField(scanMessagePublisher, "routingKey", routingKey);
        UUID uuid1 = UUID.randomUUID();
        UUID uuid2 = UUID.randomUUID();

        // When
        scanMessagePublisher.publishScanJob(uuid1);
        scanMessagePublisher.publishScanJob(uuid2);

        // Then
        verify(rabbitTemplate, times(2)).convertAndSend(eq(exchange), eq(routingKey), any(FileScanJobMessage.class));
        // Optionally capture all messages
        ArgumentCaptor<FileScanJobMessage> captor = ArgumentCaptor.forClass(FileScanJobMessage.class);
        verify(rabbitTemplate, times(2)).convertAndSend(eq(exchange), eq(routingKey), captor.capture());
        assertThat(captor.getAllValues()).extracting(FileScanJobMessage::getFileUuid)
                .containsExactly(uuid1, uuid2);
    }
}