package com.laawe.purchasing.purchasing.service.kafka.producer;

import com.laawe.purchasing.common.dto.LogRequest;
import com.laawe.purchasing.common.kafka.properties.RequestTopicProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoggerProducerService {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final RequestTopicProperties requestTopicProperties;

    public CompletableFuture<SendResult<String, Object>> sendMessage(LogRequest logRequest) {
        String topicName = requestTopicProperties.getCreateLogTopic();
        log.info("SENDING LOG TO TOPIC --- {}", topicName);

        CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(topicName, logRequest);

        future.whenComplete((result, exception) -> {
            if (exception == null) {
                log.info("SUCCESSFULLY SENT EVENT LOG [TOPIC: {}, PARTITION: {}, OFFSET: {}]",
                        topicName,
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset()
                );
            } else {
                log.error("FAILED TO SEND EVENT LOG TO TOPIC [{}]. ERROR MESSAGE: {}",
                        topicName, exception.getMessage()
                );
            }
        });

        return future;
    }
}
