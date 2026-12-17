CREATE TABLE IF NOT EXISTS public.t_outbox_event (
    outbox_event_id           BIGSERIAL PRIMARY KEY,
    outbox_event_idf          UUID         NOT NULL UNIQUE,
    outbox_event_type         VARCHAR(50)  NOT NULL,
    outbox_event_topic        VARCHAR(255) NOT NULL,
    outbox_event_key          VARCHAR(255),
    outbox_event_payload      TEXT         NOT NULL,
    outbox_event_status       VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    outbox_event_retry_count  INTEGER      NOT NULL DEFAULT 0,
    outbox_event_last_error   TEXT,
    outbox_event_created_at   TIMESTAMP    NOT NULL,
    outbox_event_published_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_t_outbox_event_status_created_at
    ON public.t_outbox_event (outbox_event_status, outbox_event_created_at);
