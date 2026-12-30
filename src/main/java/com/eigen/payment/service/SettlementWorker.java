package com.eigen.payment.service;

import com.eigen.payment.event.SettlementEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

import static com.eigen.payment.config.RabbitConfig.SETTLEMENT_QUEUE;

@Service
@RequiredArgsConstructor
@Slf4j
public class SettlementWorker {
    private final SettlementStateService settlementState;
    private final SettlementProvider settlementProvider;

    @RabbitListener(queues = SETTLEMENT_QUEUE)
    public void processSettlement(SettlementEvent event) throws Exception {
        if (!settlementState.claim(event.getPaymentId())) return;

        settlementProvider.settle(event);
        settlementState.complete(event.getPaymentId());
        log.info("Settlement completed for payment {}", event.getPaymentId());
    }
}
