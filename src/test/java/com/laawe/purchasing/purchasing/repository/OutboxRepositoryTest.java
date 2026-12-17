package com.laawe.purchasing.purchasing.repository;

import com.laawe.purchasing.purchasing.entity.OutboxEvent;
import com.laawe.purchasing.purchasing.entity.OutboxEventType;
import com.laawe.purchasing.purchasing.entity.OutboxStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@DataJpaTest
@ActiveProfiles("test")
class OutboxRepositoryTest {

    @Autowired
    private OutboxRepository outboxRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void savesAndReadsOutboxEventWithAllFields() {
        UUID idf = UUID.randomUUID();
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 17, 10, 15);
        LocalDateTime publishedAt = LocalDateTime.of(2026, 12, 17, 11, 30);
        OutboxEvent event = OutboxEvent.builder()
                .idf(idf)
                .eventType(OutboxEventType.AUDIT_LOG)
                .topic("system-audit-logs")
                .messageKey("key-1")
                .payload("{\"action\":\"PO_CREATED\"}")
                .status(OutboxStatus.FAILED)
                .retryCount(3)
                .lastError("broker unavailable")
                .createdAt(createdAt)
                .publishedAt(publishedAt)
                .build();

        outboxRepository.saveAndFlush(event);
        entityManager.clear();

        OutboxEvent loaded = outboxRepository.findById(event.getId()).orElseThrow();
        assertEquals(idf, loaded.getIdf());
        assertEquals(OutboxEventType.AUDIT_LOG, loaded.getEventType());
        assertEquals("system-audit-logs", loaded.getTopic());
        assertEquals("key-1", loaded.getMessageKey());
        assertEquals("{\"action\":\"PO_CREATED\"}", loaded.getPayload());
        assertEquals(OutboxStatus.FAILED, loaded.getStatus());
        assertEquals(3, loaded.getRetryCount());
        assertEquals("broker unavailable", loaded.getLastError());
        assertEquals(createdAt, loaded.getCreatedAt());
        assertEquals(publishedAt, loaded.getPublishedAt());
        assertNotNull(loaded.getId());
    }

    @Test
    void defaultsStatusAndRetryCountWhenNotSpecified() {
        UUID idf = UUID.randomUUID();
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 17, 12, 0);
        OutboxEvent event = OutboxEvent.builder()
                .idf(idf)
                .eventType(OutboxEventType.NOTIFICATION)
                .topic("system-notifications")
                .payload("{\"event\":\"test\"}")
                .createdAt(createdAt)
                .build();

        outboxRepository.saveAndFlush(event);
        entityManager.clear();

        OutboxEvent loaded = outboxRepository.findById(event.getId()).orElseThrow();
        assertEquals(OutboxStatus.PENDING, loaded.getStatus());
        assertEquals(0, loaded.getRetryCount());
        assertNull(loaded.getLastError());
        assertNull(loaded.getPublishedAt());
    }
}
