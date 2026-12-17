package com.laawe.purchasing.purchasing.util;

import com.laawe.purchasing.common.dto.NotificationRequest;
import com.laawe.purchasing.purchasing.entity.OutboxEventType;
import com.laawe.purchasing.purchasing.service.OutboxWriter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NotificationPublisher {

    private final OutboxWriter outboxWriter;

    @Value("${request-topic.create-notification-topic}")
    private String createNotificationTopic;

    public void publish(NotificationRequest notificationRequest) {
        String key = notificationRequest.getNotificationIdf() != null
                ? notificationRequest.getNotificationIdf().toString()
                : null;
        outboxWriter.enqueue(
                OutboxEventType.NOTIFICATION,
                createNotificationTopic,
                key,
                notificationRequest);
    }
}
