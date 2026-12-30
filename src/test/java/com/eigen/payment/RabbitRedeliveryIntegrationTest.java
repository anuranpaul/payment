package com.eigen.payment;

import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import static org.junit.jupiter.api.Assertions.*;

@Testcontainers(disabledWithoutDocker = true)
class RabbitRedeliveryIntegrationTest {
    @Container
    static final RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:3.13-management");

    @Test
    void unacknowledgedSettlementIsDeliveredAgain() throws Exception {
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost(rabbit.getHost());
        factory.setPort(rabbit.getAmqpPort());
        factory.setUsername(rabbit.getAdminUsername());
        factory.setPassword(rabbit.getAdminPassword());
        try (Connection connection = factory.newConnection(); var channel = connection.createChannel()) {
            String queue = "redelivery-test";
            channel.queueDeclare(queue, false, false, true, null);
            channel.basicPublish("", queue, null, "settle-1".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            var first = channel.basicGet(queue, false);
            assertNotNull(first);
            channel.basicNack(first.getEnvelope().getDeliveryTag(), false, true);
            var redelivered = channel.basicGet(queue, true);
            assertNotNull(redelivered);
            assertTrue(redelivered.getEnvelope().isRedeliver());
            assertEquals("settle-1", new String(redelivered.getBody(), java.nio.charset.StandardCharsets.UTF_8));
        }
    }
}
