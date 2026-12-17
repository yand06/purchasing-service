package com.laawe.purchasing.purchasing.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.laawe.purchasing.common.dto.LogRequest;
import com.laawe.purchasing.common.dto.NotificationRequest;
import com.laawe.purchasing.purchasing.entity.OutboxEvent;
import com.laawe.purchasing.purchasing.entity.OutboxEventType;
import com.laawe.purchasing.purchasing.entity.OutboxStatus;
import com.laawe.purchasing.purchasing.repository.OutboxRepository;
import com.laawe.purchasing.purchasing.util.AuditLogPublisher;
import com.laawe.purchasing.purchasing.util.NotificationPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
class OutboxPublisherIntegrationTest {

    @Autowired
    private AuditLogPublisher auditLogPublisher;

    @Autowired
    private NotificationPublisher notificationPublisher;

    @Autowired
    private OutboxWriter outboxWriter;

    @Autowired
    private OutboxRepository outboxRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private ObjectMapper objectMapper;

    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {
        transactionTemplate = new TransactionTemplate(transactionManager);
        outboxRepository.deleteAll();
    }

    @Test
    void publishersWriteOutboxRowsInCommittedTransaction() throws Exception {
        UUID auditIdf = UUID.randomUUID();
        UUID notificationIdf = UUID.randomUUID();
        LogRequest logRequest = LogRequest.builder()
                .auditLogIdf(auditIdf)
                .auditLogServiceName("PURCHASING-SERVICE")
                .auditLogAction("PO_CREATED")
                .auditLogChangedAt(LocalDateTime.of(2026, 12, 17, 10, 0))
                .build();
        NotificationRequest notificationRequest = NotificationRequest.builder()
                .notificationIdf(notificationIdf)
                .notificationType("PURCHASE_ORDER_APPROVED")
                .serviceName("PURCHASING-SERVICE")
                .recipientUsername("buyer")
                .subject("Purchase order approved")
                .message("Your purchase order was approved")
                .createdAt(LocalDateTime.of(2026, 12, 17, 10, 0))
                .build();

        transactionTemplate.executeWithoutResult(status -> {
            auditLogPublisher.publish(logRequest);
            notificationPublisher.publish(notificationRequest);
        });

        List<OutboxEvent> events = outboxRepository.findAll();
        assertEquals(2, events.size());

        OutboxEvent audit = find(events, OutboxEventType.AUDIT_LOG);
        assertEquals("system-audit-logs", audit.getTopic());
        assertEquals(auditIdf.toString(), audit.getMessageKey());
        assertEquals(OutboxStatus.PENDING, audit.getStatus());
        assertEquals(0, audit.getRetryCount());
        assertNull(audit.getPublishedAt());
        JsonNode auditJson = objectMapper.readTree(audit.getPayload());
        assertEquals("PO_CREATED", auditJson.get("auditLogAction").asText());
        assertEquals(auditIdf.toString(), auditJson.get("auditLogIdf").asText());

        OutboxEvent notification = find(events, OutboxEventType.NOTIFICATION);
        assertEquals("system-notifications", notification.getTopic());
        assertEquals(notificationIdf.toString(), notification.getMessageKey());
        assertEquals(OutboxStatus.PENDING, notification.getStatus());
        JsonNode notificationJson = objectMapper.readTree(notification.getPayload());
        assertEquals("PURCHASE_ORDER_APPROVED", notificationJson.get("notificationType").asText());
        assertEquals(notificationIdf.toString(), notificationJson.get("notificationIdf").asText());
    }

    @Test
    void rollbackRemovesOutboxRows() {
        NotificationRequest request = NotificationRequest.builder()
                .notificationIdf(UUID.randomUUID())
                .notificationType("PURCHASE_ORDER_APPROVED")
                .serviceName("PURCHASING-SERVICE")
                .recipientUsername("buyer")
                .subject("Purchase order approved")
                .message("Your purchase order was approved")
                .build();

        transactionTemplate.executeWithoutResult(status -> {
            notificationPublisher.publish(request);
            status.setRollbackOnly();
        });

        assertEquals(0, outboxRepository.count());
    }

    @Test
    void serializationFailureThrowsAndLeavesNoRow() {
        assertThrows(IllegalStateException.class, () -> transactionTemplate.executeWithoutResult(status ->
                outboxWriter.enqueue(
                        OutboxEventType.NOTIFICATION,
                        "system-notifications",
                        "key-1",
                        new UnserializablePayload())));

        assertEquals(0, outboxRepository.count());
    }

    private OutboxEvent find(List<OutboxEvent> events, OutboxEventType type) {
        return events.stream()
                .filter(event -> event.getEventType() == type)
                .findFirst()
                .orElseThrow();
    }

    private static class UnserializablePayload {
        public String getValue() {
            throw new IllegalStateException("not serializable");
        }
    }
}
