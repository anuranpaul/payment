package com.eigen.payment;

import com.eigen.payment.repository.OutboxRepository;
import com.eigen.payment.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
        "spring.kafka.listener.auto-startup=false",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "payment.outbox.poll-ms=3600000",
        "payment.security.username=test-admin",
        "payment.security.password=test-password",
        "payment.encryption.key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@AutoConfigureMockMvc
@Execution(ExecutionMode.SAME_THREAD)
class PaymentIdempotencyIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired MockMvc mvc;
    @Autowired PaymentRepository payments;
    @Autowired OutboxRepository outbox;

    @Test
    void parallelDuplicateRequestsCreateOnePaymentAndOneOutboxEvent() throws Exception {
        payments.deleteAll();
        outbox.deleteAll();
        String body = """
                {"transactionId":"parallel-duplicate-001","cardNumber":"4111111111111111",
                 "cardHolderName":"Test User","expiryMonth":12,"expiryYear":2030,"cvv":"123",
                 "amount":12.50,"currency":"USD","merchantId":"merchant-1"}
                """;
        var pool = Executors.newFixedThreadPool(12);
        try {
            var results = java.util.stream.IntStream.range(0, 24).mapToObj(i -> pool.submit(() ->
                    mvc.perform(post("/api/payments/process").with(httpBasic("test-admin", "test-password"))
                                    .contentType(MediaType.APPLICATION_JSON).content(body))
                            .andExpect(status().isAccepted()).andReturn())).toList();
            for (var result : results) result.get(30, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, payments.count());
        assertEquals(1, outbox.count());
    }
}
