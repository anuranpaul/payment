package com.eigen.payment.service;

import com.eigen.payment.entity.Payment;
import com.eigen.payment.event.PaymentEvent;
import com.eigen.payment.repository.PaymentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentEventConsumer {
    private final PaymentRepository paymentRepository;
    private final OutboxService outboxService;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = "payment-events", groupId = "${spring.kafka.consumer.group-id}")
    @Transactional
    public void handlePaymentEvent(String message) throws Exception {
        PaymentEvent event = objectMapper.readValue(message, PaymentEvent.class);
        if (!"PAYMENT_INITIATED".equals(event.getEventType())) return;
        Payment payment = paymentRepository.findById(event.getPaymentId()).orElse(null);
        if (payment == null || payment.getStatus() != Payment.PaymentStatus.INITIATED) return;

        // The provider boundary is asynchronous. This local implementation marks the
        // authorization complete; a real provider adapter can replace it.
        payment.transitionTo(Payment.PaymentStatus.PROCESSING);
        paymentRepository.saveAndFlush(payment);
        payment.transitionTo(Payment.PaymentStatus.COMPLETED);
        paymentRepository.saveAndFlush(payment);
        outboxService.enqueuePaymentEvent(payment, "PAYMENT_COMPLETED");
        outboxService.enqueueSettlement(payment);
        log.info("Payment authorized: {}", payment.getId());
    }
}
