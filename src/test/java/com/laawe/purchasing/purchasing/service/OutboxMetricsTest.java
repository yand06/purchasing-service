package com.laawe.purchasing.purchasing.service;

import com.laawe.purchasing.purchasing.entity.OutboxEvent;
import com.laawe.purchasing.purchasing.entity.OutboxEventType;
import com.laawe.purchasing.purchasing.entity.OutboxStatus;
import com.laawe.purchasing.purchasing.repository.OutboxRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
class OutboxMetricsTest {

    @Autowired
    private OutboxRepository outboxRepository;

    @Autowired
    private MeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        outboxRepository.deleteAll();
    }

    @Test
    void countersIncrementWithTaggedType() {
        meterRegistry.counter("purchasing.outbox.relay.published", "type", "AUDIT_LOG").increment();
        meterRegistry.counter("purchasing.outbox.relay.published", "type", "AUDIT_LOG").increment();
        meterRegistry.counter("purchasing.outbox.relay.retried", "type", "NOTIFICATION").increment();

        assertEquals(2.0, meterRegistry.counter("purchasing.outbox.relay.published",
                "type", "AUDIT_LOG").count());
        assertEquals(1.0, meterRegistry.counter("purchasing.outbox.relay.retried",
                "type", "NOTIFICATION").count());
    }

    @Test
    void gaugesReflectRepositoryCounts() {
        outboxRepository.save(OutboxEvent.builder()
                .idf(UUID.randomUUID())
                .eventType(OutboxEventType.AUDIT_LOG)
                .topic("system-audit-logs")
                .payload("{}")
                .status(OutboxStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .build());
        OutboxEvent failed = OutboxEvent.builder()
                .idf(UUID.randomUUID())
                .eventType(OutboxEventType.NOTIFICATION)
                .topic("system-notifications")
                .payload("{}")
                .status(OutboxStatus.FAILED)
                .createdAt(LocalDateTime.now())
                .build();
        outboxRepository.save(failed);

        assertEquals(1.0, meterRegistry.get("purchasing.outbox.pending").gauge().value());
        assertEquals(1.0, meterRegistry.get("purchasing.outbox.failed").gauge().value());

        outboxRepository.delete(failed);
        assertEquals(0.0, meterRegistry.get("purchasing.outbox.failed").gauge().value());
    }
}
