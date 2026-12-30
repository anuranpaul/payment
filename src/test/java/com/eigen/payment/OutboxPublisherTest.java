package com.eigen.payment;

import com.eigen.payment.entity.OutboxEvent;
import com.eigen.payment.repository.OutboxRepository;
import com.eigen.payment.service.OutboxPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {
    @Mock OutboxRepository repository;
    @Mock KafkaTemplate<String, String> kafka;
    @Mock RabbitTemplate rabbit;

    @Test
    void brokerFailureLeavesEventPendingAndSchedulesRetry() {
        OutboxEvent event = new OutboxEvent();
        event.setId("outbox-1");
        event.setDestination("KAFKA");
        event.setMessageKey("tx-1");
        event.setPayload("{}");
        event.setAttempts(0);
        when(repository.findPending(any(), any())).thenReturn(List.of(event));
        when(kafka.send(eq("payment-events"), eq("tx-1"), eq("{}")))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker unavailable")));

        new OutboxPublisher(repository, kafka, rabbit).publishPending();

        ArgumentCaptor<OutboxEvent> saved = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(repository).save(saved.capture());
        assertNull(saved.getValue().getPublishedAt());
        assertEquals(1, saved.getValue().getAttempts());
        assertTrue(saved.getValue().getNextAttemptAt().isAfter(java.time.LocalDateTime.now()));
    }
}
