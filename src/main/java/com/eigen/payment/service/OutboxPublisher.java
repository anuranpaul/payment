package com.eigen.payment.service;

import com.eigen.payment.config.RabbitConfig;
import com.eigen.payment.entity.OutboxEvent;
import com.eigen.payment.repository.OutboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisher {
    private final OutboxRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final RabbitTemplate rabbitTemplate;

    @Scheduled(fixedDelayString = "${payment.outbox.poll-ms:500}")
    public void publishPending() {
        repository.findPending(LocalDateTime.now(), PageRequest.of(0, 100)).forEach(this::publishOne);
    }

    @Transactional
    public void publishOne(OutboxEvent event) {
        try {
            if ("KAFKA".equals(event.getDestination())) {
                kafkaTemplate.send("payment-events", event.getMessageKey(), event.getPayload()).get(10, TimeUnit.SECONDS);
            } else if ("RABBIT".equals(event.getDestination())) {
                MessageProperties properties = new MessageProperties();
                properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
                properties.setType("com.eigen.payment.event.SettlementEvent");
                Message message = new Message(event.getPayload().getBytes(java.nio.charset.StandardCharsets.UTF_8), properties);
                CorrelationData confirmation = new CorrelationData(event.getId());
                rabbitTemplate.send(RabbitConfig.SETTLEMENT_EXCHANGE, RabbitConfig.SETTLEMENT_ROUTING_KEY,
                        message, confirmation);
                if (!confirmation.getFuture().get(10, TimeUnit.SECONDS).isAck()) {
                    throw new IllegalStateException("RabbitMQ did not confirm settlement message");
                }
            } else {
                throw new IllegalArgumentException("Unknown outbox destination");
            }
            event.setPublishedAt(LocalDateTime.now());
            repository.save(event);
        } catch (Exception e) {
            int attempts = event.getAttempts() + 1;
            event.setAttempts(attempts);
            event.setNextAttemptAt(LocalDateTime.now().plusSeconds(Math.min(300, 1L << Math.min(attempts, 8))));
            repository.save(event);
            log.warn("Outbox delivery failed, attempt {}", attempts, e);
        }
    }
}
