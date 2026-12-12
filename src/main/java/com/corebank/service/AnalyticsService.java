package com.corebank.service;

import com.corebank.dao.AccountDAO;
import com.corebank.dao.TransactionDAO;
import com.corebank.exception.AccountNotFoundException;
import com.corebank.exception.BankingException;
import com.corebank.model.Account;
import com.corebank.model.Transaction;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

public class AnalyticsService {

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM");

    private final AccountDAO accountDAO;
    private final TransactionDAO transactionDAO;

    public AnalyticsService(AccountDAO accountDAO, TransactionDAO transactionDAO) {
        this.accountDAO = accountDAO;
        this.transactionDAO = transactionDAO;
    }

    public AccountAnalyticsReport generateAccountReport(String accountNumber) throws BankingException {
        Account account = accountDAO.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));
        List<Transaction> txs = transactionDAO.findByAccountNumber(accountNumber);

        BigDecimal totalCredits = txs.stream()
                .filter(Transaction::isCredit)
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalDebits = txs.stream()
                .filter(Transaction::isDebit)
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Optional<Transaction> largestTx = txs.stream()
                .max(Comparator.comparing(Transaction::getAmount));

        Map<String, BigDecimal> monthlySpend = txs.stream()
                .filter(Transaction::isDebit)
                .filter(tx -> tx.getCreatedAt() != null)
                .collect(Collectors.groupingBy(
                        tx -> tx.getCreatedAt().format(MONTH_FORMAT),
                        TreeMap::new,
                        Collectors.reducing(BigDecimal.ZERO, Transaction::getAmount, BigDecimal::add)
                ));

        return new AccountAnalyticsReport(account, txs.size(), totalCredits, totalDebits, largestTx, monthlySpend);
    }

    public List<Transaction> getTopNHighValueTransactions(int limit) throws BankingException {
        return transactionDAO.findAll().stream()
                .sorted(Comparator.comparing(Transaction::getAmount).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    public Map<Account.AccountType, BigDecimal> getTotalBalanceByAccountType() throws BankingException {
        return accountDAO.findAll().stream()
                .collect(Collectors.groupingBy(
                        Account::getAccountType,
                        LinkedHashMap::new,
                        Collectors.reducing(BigDecimal.ZERO, Account::getBalance, BigDecimal::add)
                ));
    }

    public static class AccountAnalyticsReport {
        private final Account account;
        private final int transactionCount;
        private final BigDecimal totalCredits;
        private final BigDecimal totalDebits;
        private final Optional<Transaction> largestTransaction;
        private final Map<String, BigDecimal> monthlyDebitBreakdown;

        public AccountAnalyticsReport(Account account, int transactionCount, BigDecimal totalCredits,
                                      BigDecimal totalDebits, Optional<Transaction> largestTransaction,
                                      Map<String, BigDecimal> monthlyDebitBreakdown) {
            this.account = account;
            this.transactionCount = transactionCount;
            this.totalCredits = totalCredits;
            this.totalDebits = totalDebits;
            this.largestTransaction = largestTransaction;
            this.monthlyDebitBreakdown = monthlyDebitBreakdown;
        }

        public Account getAccount() {
            return account;
        }

        public int getTransactionCount() {
            return transactionCount;
        }

        public BigDecimal getTotalCredits() {
            return totalCredits;
        }

        public BigDecimal getTotalDebits() {
            return totalDebits;
        }

        public Optional<Transaction> getLargestTransaction() {
            return largestTransaction;
        }

        public Map<String, BigDecimal> getMonthlyDebitBreakdown() {
            return monthlyDebitBreakdown;
        }
    }
}
