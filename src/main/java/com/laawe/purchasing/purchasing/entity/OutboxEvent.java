package com.laawe.purchasing.purchasing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

import static com.laawe.purchasing.purchasing.constant.AppConstant.*;

@Entity
@Table(name = TABLE_OUTBOX_EVENT, schema = PUBLIC)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = OUTBOX_EVENT_ID)
    private Long id;

    @Column(name = OUTBOX_EVENT_IDF, nullable = false, unique = true)
    private UUID idf;

    @Enumerated(EnumType.STRING)
    @Column(name = OUTBOX_EVENT_TYPE, nullable = false, length = 50)
    private OutboxEventType eventType;

    @Column(name = OUTBOX_EVENT_TOPIC, nullable = false, length = 255)
    private String topic;

    @Column(name = OUTBOX_EVENT_KEY, length = 255)
    private String messageKey;

    @Column(name = OUTBOX_EVENT_PAYLOAD, nullable = false, columnDefinition = TEXT)
    private String payload;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = OUTBOX_EVENT_STATUS, nullable = false, length = 20)
    private OutboxStatus status = OutboxStatus.PENDING;

    @Builder.Default
    @Column(name = OUTBOX_EVENT_RETRY_COUNT, nullable = false)
    private Integer retryCount = 0;

    @Column(name = OUTBOX_EVENT_LAST_ERROR, columnDefinition = TEXT)
    private String lastError;

    @Column(name = OUTBOX_EVENT_CREATED_AT, nullable = false)
    private LocalDateTime createdAt;

    @Column(name = OUTBOX_EVENT_PUBLISHED_AT)
    private LocalDateTime publishedAt;
}
