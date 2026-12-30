package com.eigen.payment;

import com.eigen.payment.entity.Payment;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PaymentTransitionTest {
    @Test
    void permitsOnlyDefinedLifecycleTransitions() {
        Payment payment = Payment.builder().status(Payment.PaymentStatus.INITIATED).build();
        payment.transitionTo(Payment.PaymentStatus.PROCESSING);
        payment.transitionTo(Payment.PaymentStatus.COMPLETED);
        payment.transitionTo(Payment.PaymentStatus.SETTLEMENT_PENDING);
        payment.transitionTo(Payment.PaymentStatus.SETTLED);
        assertThrows(IllegalStateException.class, () -> payment.transitionTo(Payment.PaymentStatus.FAILED));
    }

    @Test
    void rejectsSkippingLifecycleStates() {
        Payment payment = Payment.builder().status(Payment.PaymentStatus.INITIATED).build();
        assertThrows(IllegalStateException.class, () -> payment.transitionTo(Payment.PaymentStatus.SETTLED));
    }
}
