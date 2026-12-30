package com.eigen.payment.service;

import com.eigen.payment.dto.PaymentRequest;
import com.eigen.payment.entity.Payment;
import com.eigen.payment.repository.PaymentRepository;
import com.eigen.payment.security.EncryptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentCreationService {
    private final PaymentRepository payments;
    private final EncryptionService encryptionService;
    private final OutboxService outboxService;

    @Transactional
    public Payment create(PaymentRequest request) {
        String reference = request.getTransactionId() == null || request.getTransactionId().isBlank()
                ? UUID.randomUUID().toString() : request.getTransactionId();
        Payment payment = Payment.builder()
                .cardNumberEncrypted(encryptionService.encrypt(request.getCardNumber()))
                .cardHolderName(request.getCardHolderName())
                .expiryMonth(String.valueOf(request.getExpiryMonth()))
                .expiryYear(String.valueOf(request.getExpiryYear()))
                .amount(request.getAmount()).currency(request.getCurrency().toUpperCase())
                .description(request.getDescription()).merchantId(request.getMerchantId())
                .status(Payment.PaymentStatus.INITIATED).transactionReference(reference).build();
        payment = payments.saveAndFlush(payment);
        outboxService.enqueuePaymentEvent(payment, "PAYMENT_INITIATED");
        return payment;
    }
}
