package com.eigen.payment.service;

import com.eigen.payment.entity.Payment;
import com.eigen.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class SettlementReconciliationJob {
    private final PaymentRepository payments;

    @Scheduled(fixedDelayString = "${payment.reconciliation.poll-ms:60000}")
    public void flagStaleSettlements() {
        payments.findByStatusAndUpdatedAtBefore(Payment.PaymentStatus.SETTLEMENT_PENDING,
                        LocalDateTime.now().minusMinutes(15))
                .forEach(payment -> log.error("Settlement reconciliation required for payment {} reference {}",
                        payment.getId(), payment.getTransactionReference()));
    }
}
