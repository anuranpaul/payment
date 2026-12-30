package com.eigen.payment.service;

import com.eigen.payment.entity.Payment;
import com.eigen.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SettlementStateService {
    private final PaymentRepository payments;

    @Transactional
    public boolean claim(String paymentId) {
        Payment payment = payments.findById(paymentId).orElse(null);
        if (payment == null || payment.getStatus() == Payment.PaymentStatus.SETTLED) return false;
        if (payment.getStatus() != Payment.PaymentStatus.COMPLETED
                && payment.getStatus() != Payment.PaymentStatus.SETTLEMENT_PENDING) {
            throw new IllegalStateException("Payment is not ready for settlement");
        }
        if (payment.getStatus() == Payment.PaymentStatus.COMPLETED) {
            payment.transitionTo(Payment.PaymentStatus.SETTLEMENT_PENDING);
        }
        payments.saveAndFlush(payment);
        return true;
    }

    @Transactional
    public void complete(String paymentId) {
        Payment payment = payments.findById(paymentId).orElseThrow();
        if (payment.getStatus() == Payment.PaymentStatus.SETTLEMENT_PENDING) {
            payment.transitionTo(Payment.PaymentStatus.SETTLED);
            payments.save(payment);
        }
    }
}
