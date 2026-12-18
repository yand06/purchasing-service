package com.laawe.purchasing.purchasing.service;

import com.laawe.purchasing.purchasing.entity.OutboxEventType;
import com.laawe.purchasing.purchasing.entity.OutboxStatus;
import com.laawe.purchasing.purchasing.repository.OutboxRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class OutboxMetrics {

    private final MeterRegistry meterRegistry;
    private final OutboxRepository outboxRepository;

    public OutboxMetrics(MeterRegistry meterRegistry, OutboxRepository outboxRepository) {
        this.meterRegistry = meterRegistry;
        this.outboxRepository = outboxRepository;
        meterRegistry.gauge("purchasing.outbox.pending",
                outboxRepository, repo -> repo.countByStatus(OutboxStatus.PENDING));
        meterRegistry.gauge("purchasing.outbox.failed",
                outboxRepository, repo -> repo.countByStatus(OutboxStatus.FAILED));
    }

    public void increment(OutboxEventType eventType, String counterName) {
        meterRegistry.counter(counterName, "type", eventType.name()).increment();
    }
}
