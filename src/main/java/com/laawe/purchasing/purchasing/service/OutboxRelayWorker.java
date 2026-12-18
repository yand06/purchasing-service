package com.laawe.purchasing.purchasing.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(prefix = "outbox.relay", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelayWorker {

    private final OutboxRelayService outboxRelayService;

    @Scheduled(fixedDelayString = "${outbox.relay.fixed-delay-ms:2000}")
    public void relayPending() {
        try {
            outboxRelayService.relayPending();
        } catch (Exception e) {
            log.error("OUTBOX RELAY CYCLE FAILED. ERROR --- {}", e.getMessage());
        }
    }
}
