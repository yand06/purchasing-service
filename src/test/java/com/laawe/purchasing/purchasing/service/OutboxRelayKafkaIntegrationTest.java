package com.laawe.purchasing.purchasing.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.laawe.purchasing.common.dto.LogRequest;
import com.laawe.purchasing.common.dto.NotificationRequest;
import com.laawe.purchasing.purchasing.entity.OutboxEvent;
import com.laawe.purchasing.purchasing.entity.OutboxEventType;
import com.laawe.purchasing.purchasing.entity.OutboxStatus;
import com.laawe.purchasing.purchasing.repository.OutboxRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@ActiveProfiles("test")
@EmbeddedKafka(
        partitions = 1,
        topics = {"system-audit-logs", "system-notifications"},
        brokerProperties = {"auto.create.topics.enable=false"}
)
@TestPropertySource(properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "outbox.relay.enabled=true",
        "outbox.relay.fixed-delay-ms=3600000"
})
class OutboxRelayKafkaIntegrationTest {

    @Autowired
    private OutboxRelayService outboxRelayService;

    @Autowired
    private OutboxRepository outboxRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        outboxRepository.deleteAll();
    }

    @Test
    void relayPublishesPendingEventsAndMarksThemPublished() throws Exception {
        UUID logIdf = UUID.randomUUID();
        UUID notificationIdf = UUID.randomUUID();
        OutboxEvent audit = OutboxEvent.builder()
                .idf(UUID.randomUUID())
                .eventType(OutboxEventType.AUDIT_LOG)
                .topic("system-audit-logs")
                .messageKey(logIdf.toString())
                .payload(objectMapper.writeValueAsString(LogRequest.builder()
                        .auditLogIdf(logIdf)
                        .auditLogServiceName("PURCHASING-SERVICE")
                        .auditLogAction("PO_CREATED")
                        .auditLogChangedAt(LocalDateTime.of(2026, 12, 17, 10, 0))
                        .build()))
                .createdAt(LocalDateTime.now())
                .build();
        OutboxEvent notification = OutboxEvent.builder()
                .idf(UUID.randomUUID())
                .eventType(OutboxEventType.NOTIFICATION)
                .topic("system-notifications")
                .messageKey(notificationIdf.toString())
                .payload(objectMapper.writeValueAsString(NotificationRequest.builder()
                        .notificationIdf(notificationIdf)
                        .notificationType("PURCHASE_ORDER_APPROVED")
                        .serviceName("PURCHASING-SERVICE")
                        .recipientUsername("buyer")
                        .subject("Purchase order approved")
                        .message("Your purchase order was approved")
                        .build()))
                .createdAt(LocalDateTime.now())
                .build();
        outboxRepository.saveAll(List.of(audit, notification));

        outboxRelayService.relayPending();

        OutboxEvent reloadedAudit = outboxRepository.findById(audit.getId()).orElseThrow();
        OutboxEvent reloadedNotification = outboxRepository.findById(notification.getId()).orElseThrow();
        assertEquals(OutboxStatus.PUBLISHED, reloadedAudit.getStatus());
        assertEquals(OutboxStatus.PUBLISHED, reloadedNotification.getStatus());
        assertNotNull(reloadedAudit.getPublishedAt());
        assertNotNull(reloadedNotification.getPublishedAt());
    }
}
