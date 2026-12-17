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
        OutboxEvent event = OutboxEvent.builder()
                .idf(idf)
                .eventType(OutboxEventType.AUDIT_LOG)
                .topic("system-audit-logs")
                .messageKey("key-1")
                .payload("{\"action\":\"PO_CREATED\"}")
                .status(OutboxStatus.PENDING)
                .retryCount(0)
                .createdAt(createdAt)
                .build();

        outboxRepository.saveAndFlush(event);
        entityManager.clear();

        OutboxEvent loaded = outboxRepository.findById(event.getId()).orElseThrow();
        assertEquals(idf, loaded.getIdf());
        assertEquals(OutboxEventType.AUDIT_LOG, loaded.getEventType());
        assertEquals("system-audit-logs", loaded.getTopic());
        assertEquals("key-1", loaded.getMessageKey());
        assertEquals("{\"action\":\"PO_CREATED\"}", loaded.getPayload());
        assertEquals(OutboxStatus.PENDING, loaded.getStatus());
        assertEquals(0, loaded.getRetryCount());
        assertEquals(createdAt, loaded.getCreatedAt());
        assertNotNull(loaded.getId());
        assertNull(loaded.getPublishedAt());
        assertNull(loaded.getLastError());
    }
}
