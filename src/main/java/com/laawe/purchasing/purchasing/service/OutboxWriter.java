package com.laawe.purchasing.purchasing.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.laawe.purchasing.purchasing.entity.OutboxEvent;
import com.laawe.purchasing.purchasing.entity.OutboxEventType;
import com.laawe.purchasing.purchasing.entity.OutboxStatus;
import com.laawe.purchasing.purchasing.repository.OutboxRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OutboxWriter {

    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public OutboxEvent enqueue(OutboxEventType eventType, String topic, String messageKey, Object payload) {
        if (payload == null) {
            throw new IllegalArgumentException("payload must not be null");
        }
        String serialized;
        try {
            serialized = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize outbox payload for " + eventType, e);
        }
        OutboxEvent event = OutboxEvent.builder()
                .idf(UUID.randomUUID())
                .eventType(eventType)
                .topic(topic)
                .messageKey(messageKey)
                .payload(serialized)
                .status(OutboxStatus.PENDING)
                .retryCount(0)
                .createdAt(LocalDateTime.now())
                .build();
        return outboxRepository.save(event);
    }
}
