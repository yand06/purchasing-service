package com.laawe.purchasing.purchasing.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.laawe.purchasing.common.dto.LogRequest;
import com.laawe.purchasing.common.dto.NotificationRequest;
import com.laawe.purchasing.purchasing.entity.OutboxEvent;
import com.laawe.purchasing.purchasing.entity.OutboxEventType;
import com.laawe.purchasing.purchasing.entity.OutboxStatus;
import com.laawe.purchasing.purchasing.repository.OutboxRepository;
import com.laawe.purchasing.purchasing.service.kafka.producer.LoggerProducerService;
import com.laawe.purchasing.purchasing.service.kafka.producer.NotificationProducerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
@Slf4j
public class OutboxRelayService {

    private static final String PUBLISHED_METRIC = "purchasing.outbox.relay.published";
    private static final String RETRIED_METRIC = "purchasing.outbox.relay.retried";
    private static final String FAILED_METRIC = "purchasing.outbox.relay.failed";

    private final OutboxRepository outboxRepository;
    private final LoggerProducerService loggerProducerService;
    private final NotificationProducerService notificationProducerService;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;
    private final OutboxMetrics outboxMetrics;
    private final int batchSize;
    private final int maxAttempts;
    private final long sendTimeoutMs;

    public OutboxRelayService(
            OutboxRepository outboxRepository,
            LoggerProducerService loggerProducerService,
            NotificationProducerService notificationProducerService,
            TransactionTemplate transactionTemplate,
            ObjectMapper objectMapper,
            OutboxMetrics outboxMetrics,
            @Value("${outbox.relay.batch-size:50}") int batchSize,
            @Value("${outbox.relay.max-attempts:5}") int maxAttempts,
            @Value("${outbox.relay.send-timeout-ms:10000}") long sendTimeoutMs) {
        this.outboxRepository = outboxRepository;
        this.loggerProducerService = loggerProducerService;
        this.notificationProducerService = notificationProducerService;
        this.transactionTemplate = transactionTemplate;
        this.objectMapper = objectMapper;
        this.outboxMetrics = outboxMetrics;
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
        this.sendTimeoutMs = sendTimeoutMs;
    }

    public void relayPending() {
        List<OutboxEvent> events = outboxRepository.findByStatusOrderByCreatedAtAsc(
                OutboxStatus.PENDING, PageRequest.of(0, batchSize));
        for (OutboxEvent event : events) {
            relayOne(event);
        }
    }

    private void relayOne(OutboxEvent event) {
        try {
            send(event);
            markPublished(event);
            log.info("OUTBOX EVENT PUBLISHED --- {} TYPE --- {} TOPIC --- {}",
                    event.getIdf(), event.getEventType(), event.getTopic());
            outboxMetrics.increment(event.getEventType(), PUBLISHED_METRIC);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            markFailure(event, e);
        } catch (Exception e) {
            markFailure(event, e);
        }
    }

    private void send(OutboxEvent event) throws JsonProcessingException, ExecutionException,
            InterruptedException, TimeoutException {
        if (event.getEventType() == OutboxEventType.AUDIT_LOG) {
            LogRequest logRequest = objectMapper.readValue(event.getPayload(), LogRequest.class);
            loggerProducerService.sendMessage(logRequest).get(sendTimeoutMs, TimeUnit.MILLISECONDS);
        } else if (event.getEventType() == OutboxEventType.NOTIFICATION) {
            NotificationRequest request = objectMapper.readValue(event.getPayload(), NotificationRequest.class);
            notificationProducerService.sendMessage(request).get(sendTimeoutMs, TimeUnit.MILLISECONDS);
        } else {
            throw new IllegalStateException("Unknown outbox event type " + event.getEventType());
        }
    }

    private void markPublished(OutboxEvent event) {
        transactionTemplate.executeWithoutResult(status -> {
            event.setStatus(OutboxStatus.PUBLISHED);
            event.setPublishedAt(LocalDateTime.now());
            event.setLastError(null);
            outboxRepository.save(event);
        });
    }

    private void markFailure(OutboxEvent event, Exception failure) {
        int nextAttempt = event.getRetryCount() + 1;
        String message = failure.getMessage() != null ? failure.getMessage() : failure.getClass().getSimpleName();
        log.warn("OUTBOX EVENT FAILED --- {} TYPE --- {} ATTEMPT --- {}/{} ERROR --- {}",
                event.getIdf(), event.getEventType(), nextAttempt, maxAttempts, failure);
        transactionTemplate.executeWithoutResult(status -> {
            event.setRetryCount(nextAttempt);
            event.setLastError(message);
            event.setStatus(nextAttempt >= maxAttempts ? OutboxStatus.FAILED : OutboxStatus.PENDING);
            outboxRepository.save(event);
        });
        if (event.getStatus() == OutboxStatus.FAILED) {
            outboxMetrics.increment(event.getEventType(), FAILED_METRIC);
        } else {
            outboxMetrics.increment(event.getEventType(), RETRIED_METRIC);
        }
    }
}
