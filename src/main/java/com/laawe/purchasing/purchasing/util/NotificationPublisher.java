package com.laawe.purchasing.purchasing.util;

import com.laawe.purchasing.common.dto.NotificationRequest;
import com.laawe.purchasing.purchasing.service.kafka.producer.NotificationProducerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
@RequiredArgsConstructor
public class NotificationPublisher {

    private final NotificationProducerService notificationProducerService;

    public void publish(NotificationRequest notificationRequest) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    notificationProducerService.sendMessage(notificationRequest);
                }
            });
        } else {
            notificationProducerService.sendMessage(notificationRequest);
        }
    }
}
