package com.corebank.service;

import com.corebank.model.FraudAlert;
import com.corebank.model.Transaction;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@FunctionalInterface
public interface FraudRule {

    Optional<FraudAlert> evaluate(Transaction currentTx, BigDecimal balanceBeforeTx, List<Transaction> recentOutgoing);
}
