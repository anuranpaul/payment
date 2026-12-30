package com.eigen.payment.service;

import com.eigen.payment.event.SettlementEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class MockSettlementProvider implements SettlementProvider {
    @Value("${payment.settlement.mock-failure-rate:0.0}")
    private double failureRate;
    @Value("${payment.settlement.mock-timeout-ms:0}")
    private long timeoutMs;

    @Override
    @CircuitBreaker(name = "settlementProvider", fallbackMethod = "settlementFallback")
    public void settle(SettlementEvent event) throws Exception {
        if (timeoutMs > 0) Thread.sleep(timeoutMs);
        if (ThreadLocalRandom.current().nextDouble() < failureRate) {
            throw new IllegalStateException("Mock settlement provider failure");
        }
    }

    private void settlementFallback(SettlementEvent event, Throwable failure) {
        throw new IllegalStateException("Settlement provider is unavailable", failure);
    }
}
