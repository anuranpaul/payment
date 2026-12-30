
package com.eigen.payment.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "payments", uniqueConstraints = @UniqueConstraint(name = "uk_payments_transaction_reference", columnNames = "transaction_reference"), indexes = {
        @Index(name = "idx_payments_status_created_at", columnList = "status, created_at"),
        @Index(name = "idx_payments_merchant_created_at", columnList = "merchant_id, created_at")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "card_number_encrypted", nullable = false)
    private String cardNumberEncrypted;

    @Column(name = "card_holder_name", nullable = false)
    private String cardHolderName;

    @Column(name = "expiry_month", nullable = false)
    private String expiryMonth;

    @Column(name = "expiry_year", nullable = false)
    private String expiryYear;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false)
    private String currency;

    @Column(name = "description")
    private String description;

    @Column(name = "merchant_id", nullable = false)
    private String merchantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private PaymentStatus status;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "transaction_reference", unique = true, length = 128)
    private String transactionReference;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public enum PaymentStatus {
        INITIATED,
        PROCESSING,
        COMPLETED,
        FAILED,
        CANCELLED,
        SETTLEMENT_PENDING,
        SETTLED
    }

    public void transitionTo(PaymentStatus next) {
        boolean allowed = switch (status) {
            case INITIATED -> next == PaymentStatus.PROCESSING || next == PaymentStatus.FAILED || next == PaymentStatus.CANCELLED;
            case PROCESSING -> next == PaymentStatus.COMPLETED || next == PaymentStatus.FAILED;
            case COMPLETED -> next == PaymentStatus.SETTLEMENT_PENDING || next == PaymentStatus.FAILED;
            case SETTLEMENT_PENDING -> next == PaymentStatus.SETTLED || next == PaymentStatus.FAILED;
            case FAILED, CANCELLED, SETTLED -> false;
        };
        if (!allowed) throw new IllegalStateException("Invalid payment status transition");
        status = next;
    }

    public void setStatus(PaymentStatus next) {
        transitionTo(next);
    }
}
