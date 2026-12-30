package com.eigen.payment.service;

import com.eigen.payment.entity.OutboxEvent;
import com.eigen.payment.entity.Payment;
import com.eigen.payment.event.PaymentEvent;
import com.eigen.payment.event.SettlementEvent;
import com.eigen.payment.repository.OutboxRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class OutboxService {
    private final OutboxRepository repository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void enqueuePaymentEvent(Payment payment, String eventType) {
        PaymentEvent event = PaymentEvent.builder()
                .paymentId(payment.getId()).eventType(eventType).status(payment.getStatus().name())
                .amount(payment.getAmount()).currency(payment.getCurrency()).merchantId(payment.getMerchantId())
                .transactionReference(payment.getTransactionReference()).timestamp(LocalDateTime.now()).build();
        enqueue("KAFKA", payment.getTransactionReference(), event);
    }

    @Transactional
    public void enqueueSettlement(Payment payment) {
        SettlementEvent event = SettlementEvent.builder().paymentId(payment.getId()).merchantId(payment.getMerchantId())
                .amount(payment.getAmount()).currency(payment.getCurrency())
                .transactionReference(payment.getTransactionReference()).status("PENDING")
                .timestamp(LocalDateTime.now()).build();
        enqueue("RABBIT", payment.getId(), event);
    }

    private void enqueue(String destination, String key, Object value) {
        try {
            OutboxEvent event = new OutboxEvent();
            event.setDestination(destination);
            event.setMessageKey(key);
            event.setPayload(objectMapper.writeValueAsString(value));
            event.setNextAttemptAt(LocalDateTime.now());
            repository.save(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Unable to serialize outbox event", e);
        }
    }
}
