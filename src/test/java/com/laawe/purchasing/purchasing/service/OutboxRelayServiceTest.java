package com.laawe.purchasing.purchasing.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.laawe.purchasing.common.dto.NotificationRequest;
import com.laawe.purchasing.purchasing.entity.OutboxEvent;
import com.laawe.purchasing.purchasing.entity.OutboxEventType;
import com.laawe.purchasing.purchasing.entity.OutboxStatus;
import com.laawe.purchasing.purchasing.repository.OutboxRepository;
import com.laawe.purchasing.purchasing.service.kafka.producer.LoggerProducerService;
import com.laawe.purchasing.purchasing.service.kafka.producer.NotificationProducerService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.support.SendResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxRelayServiceTest {

    @Mock
    private OutboxRepository outboxRepository;

    @Mock
    private LoggerProducerService loggerProducerService;

    @Mock
    private NotificationProducerService notificationProducerService;

    @Mock
    private PlatformTransactionManager transactionManager;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    private SimpleMeterRegistry meterRegistry;

    private OutboxRelayService relayService;

    @BeforeEach
    void setUp() {
        when(transactionManager.getTransaction(any())).thenAnswer(invocation -> null);
        meterRegistry = new SimpleMeterRegistry();
        OutboxMetrics outboxMetrics = new OutboxMetrics(meterRegistry, outboxRepository);
        relayService = new OutboxRelayService(
                outboxRepository, loggerProducerService, notificationProducerService,
                new TransactionTemplate(transactionManager), objectMapper,
                outboxMetrics, 2, 2, 1000);
    }

    @Test
    void successfulSendMarksEventPublished() throws Exception {
        OutboxEvent event = notificationEvent(0);
        when(outboxRepository.findByStatusOrderByCreatedAtAsc(any(), any())).thenReturn(List.of(event));
        when(notificationProducerService.sendMessage(any()))
                .thenReturn(CompletableFuture.completedFuture(new SendResult<String, Object>(null, null)));

        relayService.relayPending();

        assertEquals(OutboxStatus.PUBLISHED, event.getStatus());
        assertNotNull(event.getPublishedAt());
        assertNull(event.getLastError());
        assertEquals(1.0, meterRegistry.get("purchasing.outbox.relay.published")
                .tag("type", "NOTIFICATION").counter().count());
    }

    @Test
    void failedSendIncrementsRetryAndKeepsPending() throws Exception {
        OutboxEvent event = notificationEvent(0);
        when(outboxRepository.findByStatusOrderByCreatedAtAsc(any(), any())).thenReturn(List.of(event));
        when(notificationProducerService.sendMessage(any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker down")));

        relayService.relayPending();

        assertEquals(OutboxStatus.PENDING, event.getStatus());
        assertEquals(1, event.getRetryCount());
        assertNotNull(event.getLastError());
        assertNull(event.getPublishedAt());
        assertEquals(1.0, meterRegistry.get("purchasing.outbox.relay.retried")
                .tag("type", "NOTIFICATION").counter().count());
    }

    @Test
    void failureAtMaxAttemptsMarksEventFailed() throws Exception {
        OutboxEvent event = notificationEvent(1);
        when(outboxRepository.findByStatusOrderByCreatedAtAsc(any(), any())).thenReturn(List.of(event));
        when(notificationProducerService.sendMessage(any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker down")));

        relayService.relayPending();

        assertEquals(OutboxStatus.FAILED, event.getStatus());
        assertEquals(2, event.getRetryCount());
        assertNotNull(event.getLastError());
        assertEquals(1.0, meterRegistry.get("purchasing.outbox.relay.failed")
                .tag("type", "NOTIFICATION").counter().count());
    }

    @Test
    void malformedPayloadIsTreatedAsFailure() {
        OutboxEvent event = OutboxEvent.builder()
                .idf(UUID.randomUUID())
                .eventType(OutboxEventType.NOTIFICATION)
                .topic("system-notifications")
                .payload("NOT-JSON{{{")
                .status(OutboxStatus.PENDING)
                .retryCount(0)
                .createdAt(LocalDateTime.now())
                .build();
        when(outboxRepository.findByStatusOrderByCreatedAtAsc(any(), any())).thenReturn(List.of(event));

        relayService.relayPending();

        assertEquals(OutboxStatus.PENDING, event.getStatus());
        assertEquals(1, event.getRetryCount());
        assertNotNull(event.getLastError());
    }

    @Test
    void auditEventTypeUsesLoggerProducer() throws Exception {
        OutboxEvent event = OutboxEvent.builder()
                .idf(UUID.randomUUID())
                .eventType(OutboxEventType.AUDIT_LOG)
                .topic("system-audit-logs")
                .payload("{\"auditLogIdf\":\"" + UUID.randomUUID() + "\"}")
                .status(OutboxStatus.PENDING)
                .retryCount(0)
                .createdAt(LocalDateTime.now())
                .build();
        when(outboxRepository.findByStatusOrderByCreatedAtAsc(any(), any())).thenReturn(List.of(event));
        when(loggerProducerService.sendMessage(any()))
                .thenReturn(CompletableFuture.completedFuture(new SendResult<String, Object>(null, null)));

        relayService.relayPending();

        assertEquals(OutboxStatus.PUBLISHED, event.getStatus());
    }

    private OutboxEvent notificationEvent(int retryCount) throws JsonProcessingException {
        NotificationRequest request = NotificationRequest.builder()
                .notificationIdf(UUID.randomUUID())
                .notificationType("PURCHASE_ORDER_APPROVED")
                .serviceName("PURCHASING-SERVICE")
                .recipientUsername("buyer")
                .subject("Purchase order approved")
                .message("Your purchase order was approved")
                .build();
        return OutboxEvent.builder()
                .idf(UUID.randomUUID())
                .eventType(OutboxEventType.NOTIFICATION)
                .topic("system-notifications")
                .messageKey(request.getNotificationIdf().toString())
                .payload(objectMapper.writeValueAsString(request))
                .status(OutboxStatus.PENDING)
                .retryCount(retryCount)
                .createdAt(LocalDateTime.now())
                .build();
    }
}
