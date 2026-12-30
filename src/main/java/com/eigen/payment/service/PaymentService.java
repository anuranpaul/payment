package com.eigen.payment.service;

import com.eigen.payment.dto.PaymentRequest;
import com.eigen.payment.dto.PaymentResponse;
import com.eigen.payment.entity.Payment;
import com.eigen.payment.exception.ResourceNotFoundException;
import com.eigen.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {
    private final PaymentRepository paymentRepository;
    private final PaymentCreationService paymentCreationService;

    public PaymentResponse processPayment(PaymentRequest request) {
        String reference = request.getTransactionId();
        if (reference != null && !reference.isBlank()) {
            Payment existing = paymentRepository.findByTransactionReference(reference).orElse(null);
            if (existing != null) return buildPaymentResponse(existing);
        } else {
            request.setTransactionId(UUID.randomUUID().toString());
        }

        try {
            return buildPaymentResponse(paymentCreationService.create(request));
        } catch (DataIntegrityViolationException duplicateRace) {
            return paymentRepository.findByTransactionReference(request.getTransactionId())
                    .map(this::buildPaymentResponse)
                    .orElseThrow(() -> duplicateRace);
        }
    }

    public PaymentResponse getPayment(String paymentId) {
        return paymentRepository.findById(paymentId).map(this::buildPaymentResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
    }

    public List<PaymentResponse> getPaymentHistory() {
        return paymentRepository.findAllByOrderByCreatedAtDesc().stream().map(this::buildPaymentResponse).toList();
    }

    private PaymentResponse buildPaymentResponse(Payment payment) {
        return PaymentResponse.builder().paymentId(payment.getId()).status(payment.getStatus().name())
                .amount(payment.getAmount()).currency(payment.getCurrency()).description(payment.getDescription())
                .merchantId(payment.getMerchantId()).processedAt(payment.getCreatedAt())
                .transactionReference(payment.getTransactionReference()).build();
    }
}
