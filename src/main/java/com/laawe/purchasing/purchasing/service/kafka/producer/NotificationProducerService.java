package com.laawe.purchasing.purchasing.service.kafka.producer;

import com.laawe.purchasing.common.dto.NotificationRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationProducerService {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${request-topic.create-notification-topic}")
    private String createNotificationTopic;

    public CompletableFuture<SendResult<String, Object>> sendMessage(NotificationRequest notificationRequest) {
        String topicName = createNotificationTopic;
        log.info("SENDING NOTIFICATION TO TOPIC --- {}", topicName);

        CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(topicName, notificationRequest);

        future.whenComplete((result, exception) -> {
            if (exception == null) {
                log.info("SUCCESSFULLY SENT NOTIFICATION EVENT [TOPIC: {}, PARTITION: {}, OFFSET: {}]",
                        topicName,
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset()
                );
            } else {
                log.error("FAILED TO SEND NOTIFICATION EVENT TO TOPIC [{}]. ERROR MESSAGE: {}",
                        topicName, exception.getMessage()
                );
            }
        });

        return future;
    }
}
