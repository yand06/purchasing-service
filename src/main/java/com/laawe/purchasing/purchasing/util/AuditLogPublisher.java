package com.laawe.purchasing.purchasing.util;

import com.laawe.purchasing.common.dto.LogRequest;
import com.laawe.purchasing.common.kafka.properties.RequestTopicProperties;
import com.laawe.purchasing.purchasing.entity.OutboxEventType;
import com.laawe.purchasing.purchasing.service.OutboxWriter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AuditLogPublisher {

    private final OutboxWriter outboxWriter;
    private final RequestTopicProperties requestTopicProperties;

    public void publish(LogRequest logRequest) {
        String key = logRequest.getAuditLogIdf() != null ? logRequest.getAuditLogIdf().toString() : null;
        outboxWriter.enqueue(
                OutboxEventType.AUDIT_LOG,
                requestTopicProperties.getCreateLogTopic(),
                key,
                logRequest);
    }
}
