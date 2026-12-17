package com.laawe.purchasing.purchasing.service;

import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.laawe.purchasing.purchasing.entity.OutboxEvent;
import com.laawe.purchasing.purchasing.entity.OutboxEventType;
import com.laawe.purchasing.purchasing.entity.OutboxStatus;
import com.laawe.purchasing.purchasing.repository.OutboxRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxWriterTest {

    @Mock
    private OutboxRepository outboxRepository;

    private OutboxWriter outboxWriter;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        outboxWriter = new OutboxWriter(outboxRepository, objectMapper);
    }

    @Test
    void enqueueSerializesPayloadAndBuildsPendingEvent() throws Exception {
        when(outboxRepository.save(any(OutboxEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("poNumber", "PO-1");
        payload.put("status", "DRAFT");
        LocalDateTime before = LocalDateTime.now().minusSeconds(1);

        OutboxEvent returned = outboxWriter.enqueue(OutboxEventType.NOTIFICATION, "system-notifications", "key-1", payload);
        LocalDateTime after = LocalDateTime.now();

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(captor.capture());
        OutboxEvent event = captor.getValue();
        assertSame(event, returned);
        assertNotNull(event.getIdf());
        assertEquals(OutboxEventType.NOTIFICATION, event.getEventType());
        assertEquals("system-notifications", event.getTopic());
        assertEquals("key-1", event.getMessageKey());
        assertEquals(OutboxStatus.PENDING, event.getStatus());
        assertEquals(0, event.getRetryCount());
        assertNull(event.getLastError());
        assertNull(event.getPublishedAt());
        assertNotNull(event.getCreatedAt());
        assertFalse(event.getCreatedAt().isBefore(before));
        assertFalse(event.getCreatedAt().isAfter(after));
        JsonNode json = objectMapper.readTree(event.getPayload());
        assertEquals("PO-1", json.get("poNumber").asText());
        assertEquals("DRAFT", json.get("status").asText());
    }

    @Test
    void enqueueAllowsNullMessageKey() {
        when(outboxRepository.save(any(OutboxEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));

        outboxWriter.enqueue(OutboxEventType.AUDIT_LOG, "system-audit-logs", null, Map.of("action", "PO_UPDATED"));

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(captor.capture());
        assertNull(captor.getValue().getMessageKey());
    }

    @Test
    void serializationFailureThrowsIllegalStateAndDoesNotSave() throws Exception {
        ObjectMapper failingMapper = mock(ObjectMapper.class);
        when(failingMapper.writeValueAsString(any()))
                .thenThrow(new JsonMappingException(null, "boom"));
        OutboxWriter writer = new OutboxWriter(outboxRepository, failingMapper);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> writer.enqueue(
                OutboxEventType.NOTIFICATION, "system-notifications", "key-1", new Object()));

        assertTrue(ex.getMessage().contains(OutboxEventType.NOTIFICATION.name()));
        assertInstanceOf(JsonMappingException.class, ex.getCause());
        verifyNoInteractions(outboxRepository);
    }

    @Test
    void nullPayloadIsRejectedBeforeSave() {
        assertThrows(IllegalArgumentException.class, () -> outboxWriter.enqueue(
                OutboxEventType.NOTIFICATION, "system-notifications", "key-1", null));

        verifyNoInteractions(outboxRepository);
    }
}
