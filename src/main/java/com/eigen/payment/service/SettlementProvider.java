package com.eigen.payment.service;

import com.eigen.payment.event.SettlementEvent;

public interface SettlementProvider {
    void settle(SettlementEvent event) throws Exception;
}
