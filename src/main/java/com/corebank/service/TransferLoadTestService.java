package com.corebank.service;

import com.corebank.exception.BankingException;
import com.corebank.model.Account;

import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class TransferLoadTestService {

    private final BankService bankService;

    public TransferLoadTestService(BankService bankService) {
        this.bankService = bankService;
    }

    public LoadTestReport runBidirectionalTransferTest(String accountA, String accountB,
                                                       int transfersPerDirection, BigDecimal amountPerTransfer)
            throws BankingException {
        Account beforeA = bankService.getAccountDetails(accountA);
        Account beforeB = bankService.getAccountDetails(accountB);
        BigDecimal combinedBefore = beforeA.getBalance().add(beforeB.getBalance());

        int totalTasks = transfersPerDirection * 2;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneGate = new CountDownLatch(totalTasks);
        AtomicInteger succeeded = new AtomicInteger(0);
        AtomicInteger failed = new AtomicInteger(0);

        for (int i = 0; i < transfersPerDirection; i++) {
            final int idx = i + 1;
            pool.submit(() -> {
                try {
                    startGate.await();
                    bankService.transferFunds(accountA, accountB, amountPerTransfer, "LoadTest A->B #" + idx);
                    succeeded.incrementAndGet();
                } catch (Exception e) {
                    failed.incrementAndGet();
                } finally {
                    doneGate.countDown();
                }
            });

            pool.submit(() -> {
                try {
                    startGate.await();
                    bankService.transferFunds(accountB, accountA, amountPerTransfer, "LoadTest B->A #" + idx);
                    succeeded.incrementAndGet();
                } catch (Exception e) {
                    failed.incrementAndGet();
                } finally {
                    doneGate.countDown();
                }
            });
        }

        long startMs = System.currentTimeMillis();
        startGate.countDown();

        try {
            doneGate.await(60, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            pool.shutdown();
        }
        long elapsedMs = System.currentTimeMillis() - startMs;

        Account afterA = bankService.getAccountDetails(accountA);
        Account afterB = bankService.getAccountDetails(accountB);
        BigDecimal combinedAfter = afterA.getBalance().add(afterB.getBalance());

        return new LoadTestReport(
                totalTasks,
                succeeded.get(),
                failed.get(),
                combinedBefore,
                combinedAfter,
                elapsedMs
        );
    }

    public static class LoadTestReport {
        private final int totalAttempted;
        private final int succeeded;
        private final int failed;
        private final BigDecimal combinedBefore;
        private final BigDecimal combinedAfter;
        private final long elapsedMs;

        public LoadTestReport(int totalAttempted, int succeeded, int failed,
                              BigDecimal combinedBefore, BigDecimal combinedAfter, long elapsedMs) {
            this.totalAttempted = totalAttempted;
            this.succeeded = succeeded;
            this.failed = failed;
            this.combinedBefore = combinedBefore;
            this.combinedAfter = combinedAfter;
            this.elapsedMs = elapsedMs;
        }

        public int getTotalAttempted() {
            return totalAttempted;
        }

        public int getSucceeded() {
            return succeeded;
        }

        public int getFailed() {
            return failed;
        }

        public BigDecimal getCombinedBefore() {
            return combinedBefore;
        }

        public BigDecimal getCombinedAfter() {
            return combinedAfter;
        }

        public long getElapsedMs() {
            return elapsedMs;
        }

        public boolean isBalanceConsistent() {
            return combinedBefore.compareTo(combinedAfter) == 0;
        }
    }
}
