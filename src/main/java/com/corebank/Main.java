package com.corebank;

import com.corebank.config.DatabaseConfig;
import com.corebank.dao.AccountDAO;
import com.corebank.dao.CustomerDAO;
import com.corebank.dao.FraudAlertDAO;
import com.corebank.dao.TransactionDAO;
import com.corebank.exception.BankingException;
import com.corebank.model.Account;
import com.corebank.model.AccountSummaryDTO;
import com.corebank.model.Customer;
import com.corebank.model.FraudAlert;
import com.corebank.model.Transaction;
import com.corebank.service.AnalyticsService;
import com.corebank.service.BankService;
import com.corebank.service.FraudDetectionService;
import com.corebank.service.TransferLoadTestService;
import com.corebank.util.ConsoleFormatter;
import com.corebank.util.StatementExporter;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

public class Main {

    private final Scanner scanner;
    private final BankService bankService;
    private final AnalyticsService analyticsService;
    private final TransferLoadTestService loadTestService;

    public Main() {
        this.scanner = new Scanner(System.in);
        CustomerDAO customerDAO = new CustomerDAO();
        AccountDAO accountDAO = new AccountDAO();
        TransactionDAO transactionDAO = new TransactionDAO();
        FraudAlertDAO fraudAlertDAO = new FraudAlertDAO();
        FraudDetectionService fraudDetectionService = new FraudDetectionService(fraudAlertDAO);

        this.bankService = new BankService(customerDAO, accountDAO, transactionDAO, fraudDetectionService);
        this.analyticsService = new AnalyticsService(accountDAO, transactionDAO);
        this.loadTestService = new TransferLoadTestService(bankService);
    }

    public static void main(String[] args) {
        ConsoleFormatter.printHeader("Core Banking System");

        if (!DatabaseConfig.getInstance().testConnection()) {
            System.out.println("Database connection failed.");
            System.out.println("Check that MySQL is running, sql/schema.sql has been executed, and db.properties is configured.");
            return;
        }
        System.out.println("Connected to core_banking_db.");

        new Main().run();
    }

    private void run() {
        boolean running = true;
        while (running) {
            printMenu();
            String choice = prompt("Enter option");
            try {
                switch (choice) {
                    case "1":
                        registerCustomer();
                        break;
                    case "2":
                        openAccount();
                        break;
                    case "3":
                        listCustomersAndAccounts();
                        break;
                    case "4":
                        deposit();
                        break;
                    case "5":
                        withdraw();
                        break;
                    case "6":
                        transferFunds();
                        break;
                    case "7":
                        viewAndExportStatement();
                        break;
                    case "8":
                        showAnalytics();
                        break;
                    case "9":
                        manageFraudAlerts();
                        break;
                    case "10":
                        adminMenu();
                        break;
                    case "11":
                        runTransferLoadTest();
                        break;
                    case "0":
                        running = false;
                        System.out.println("Exiting...");
                        break;
                    default:
                        System.out.println("Invalid option. Choose between 0 and 11.");
                }
            } catch (BankingException e) {
                System.out.println("Error: " + e.getMessage());
            } catch (NumberFormatException e) {
                System.out.println("Invalid numeric input.");
            } catch (IllegalArgumentException e) {
                System.out.println("Invalid input: " + e.getMessage());
            } catch (Exception e) {
                System.out.println("Unexpected error: " + e.getMessage());
            }
        }
        scanner.close();
    }

    private void printMenu() {
        ConsoleFormatter.printHeader("Menu");
        System.out.println("1.  Register Customer");
        System.out.println("2.  Open Account (Savings / Current)");
        System.out.println("3.  View Customers & Accounts");
        System.out.println("4.  Deposit");
        System.out.println("5.  Withdraw");
        System.out.println("6.  Transfer Funds");
        System.out.println("7.  Account Statement & CSV Export");
        System.out.println("8.  Account Analytics & Reports");
        System.out.println("9.  Fraud Alerts");
        System.out.println("10. Admin Actions (Freeze/Unfreeze, Interest)");
        System.out.println("11. Run Concurrent Transfer Test");
        System.out.println("0.  Exit");
        ConsoleFormatter.printSeparator();
    }

    private void registerCustomer() throws BankingException {
        ConsoleFormatter.printHeader("Register Customer");
        String name = prompt("Full Name");
        String email = prompt("Email");
        String phone = prompt("Mobile (10 digits)");
        String pan = prompt("PAN (e.g. ABCDE1234F)");

        Customer created = bankService.registerCustomer(name, email, phone, pan);
        System.out.println("Created: " + created);
    }

    private void openAccount() throws BankingException {
        ConsoleFormatter.printHeader("Open Account");
        int customerId = Integer.parseInt(prompt("Customer ID"));
        String typeStr = prompt("Account Type (SAVINGS / CURRENT)").toUpperCase();
        Account.AccountType type = Account.AccountType.valueOf(typeStr);
        BigDecimal initialDeposit = new BigDecimal(prompt("Initial Deposit (INR)"));

        Account account = bankService.openAccount(customerId, type, initialDeposit);
        System.out.println("Account opened: " + account);
    }

    private void listCustomersAndAccounts() throws BankingException {
        ConsoleFormatter.printHeader("Customers");
        List<Customer> customers = bankService.getAllCustomers();
        System.out.printf("%-5s %-22s %-28s %-12s %-12s%n", "ID", "Name", "Email", "Phone", "PAN");
        ConsoleFormatter.printSeparator();
        for (Customer c : customers) {
            System.out.printf("%-5d %-22s %-28s %-12s %-12s%n",
                    c.getCustomerId(), c.getFullName(), c.getEmail(), c.getPhone(), c.getPanNumber());
        }

        ConsoleFormatter.printHeader("Accounts");
        List<AccountSummaryDTO> summaries = bankService.getAllAccountSummaries();
        System.out.printf("%-14s %-20s %-9s %-16s %-8s %-6s %-16s%n",
                "Account No", "Customer", "Type", "Balance", "Status", "Txns", "Total Volume");
        ConsoleFormatter.printSeparator();
        for (AccountSummaryDTO s : summaries) {
            System.out.printf("%-14s %-20s %-9s %-16s %-8s %-6d %-16s%n",
                    s.getAccountNumber(), s.getCustomerName(), s.getAccountType(),
                    ConsoleFormatter.inr(s.getBalance()), s.getStatus(),
                    s.getTotalTransactions(), ConsoleFormatter.inr(s.getTotalVolume()));
        }
    }

    private void deposit() throws BankingException {
        ConsoleFormatter.printHeader("Deposit");
        String accNo = prompt("Account Number").toUpperCase();
        BigDecimal amount = new BigDecimal(prompt("Amount (INR)"));
        String desc = prompt("Remarks (optional)");

        Transaction tx = bankService.deposit(accNo, amount, desc);
        System.out.printf("Done. Ref: %s | Amount: %s | Balance: %s%n",
                tx.getReferenceNo(), ConsoleFormatter.inr(tx.getAmount()), ConsoleFormatter.inr(tx.getBalanceAfter()));
    }

    private void withdraw() throws BankingException {
        ConsoleFormatter.printHeader("Withdraw");
        String accNo = prompt("Account Number").toUpperCase();
        BigDecimal amount = new BigDecimal(prompt("Amount (INR)"));
        String desc = prompt("Remarks (optional)");

        Transaction tx = bankService.withdraw(accNo, amount, desc);
        System.out.printf("Done. Ref: %s | Amount: %s | Balance: %s%n",
                tx.getReferenceNo(), ConsoleFormatter.inr(tx.getAmount()), ConsoleFormatter.inr(tx.getBalanceAfter()));
    }

    private void transferFunds() throws BankingException {
        ConsoleFormatter.printHeader("Transfer Funds");
        String fromAcc = prompt("From Account").toUpperCase();
        String toAcc = prompt("To Account").toUpperCase();
        BigDecimal amount = new BigDecimal(prompt("Amount (INR)"));
        String desc = prompt("Remarks (optional)");

        BankService.TransferResult result = bankService.transferFunds(fromAcc, toAcc, amount, desc);
        System.out.printf("Transfer complete. Ref: %s | Amount: %s%n",
                result.getReferenceNo(), ConsoleFormatter.inr(amount));
        System.out.printf("  %s balance: %s%n", fromAcc, ConsoleFormatter.inr(result.getSourceNewBalance()));
        System.out.printf("  %s balance: %s%n", toAcc, ConsoleFormatter.inr(result.getTargetNewBalance()));

        if (!result.getTriggeredAlerts().isEmpty()) {
            System.out.println("\nAlerts flagged (" + result.getTriggeredAlerts().size() + "):");
            for (FraudAlert alert : result.getTriggeredAlerts()) {
                System.out.printf("  [%s] %s - %s%n", alert.getSeverity(), alert.getRuleName(), alert.getReason());
            }
        }
    }

    private void viewAndExportStatement() throws Exception {
        ConsoleFormatter.printHeader("Account Statement");
        String accNo = prompt("Account Number").toUpperCase();
        List<Transaction> txs = bankService.getTransactionHistory(accNo);

        if (txs.isEmpty()) {
            System.out.println("No transactions found for " + accNo);
            return;
        }

        System.out.printf("%-6s %-14s %-20s %-15s %-15s %-15s%n",
                "ID", "Reference", "Timestamp", "Type", "Amount", "Balance After");
        ConsoleFormatter.printSeparator();
        for (Transaction tx : txs) {
            System.out.printf("%-6d %-14s %-20s %-15s %-15s %-15s%n",
                    tx.getTransactionId(),
                    tx.getReferenceNo(),
                    ConsoleFormatter.dateTime(tx.getCreatedAt()),
                    tx.getTransactionType(),
                    ConsoleFormatter.inr(tx.getAmount()),
                    ConsoleFormatter.inr(tx.getBalanceAfter()));
        }

        String export = prompt("Export to CSV? (y/n)");
        if ("y".equalsIgnoreCase(export)) {
            Path file = StatementExporter.exportToCsv(accNo, txs);
            System.out.println("Saved to: " + file);
        }
    }

    private void showAnalytics() throws BankingException {
        ConsoleFormatter.printHeader("Analytics & Reports");
        System.out.println("1. Account Summary Report");
        System.out.println("2. Top 5 High-Value Transactions");
        System.out.println("3. Total Balance by Account Type");
        String sub = prompt("Choose report (1-3)");

        switch (sub) {
            case "1":
                String accNo = prompt("Account Number").toUpperCase();
                AnalyticsService.AccountAnalyticsReport report = analyticsService.generateAccountReport(accNo);
                System.out.println("Account        : " + report.getAccount());
                System.out.println("Transactions   : " + report.getTransactionCount());
                System.out.println("Total Credits  : " + ConsoleFormatter.inr(report.getTotalCredits()));
                System.out.println("Total Debits   : " + ConsoleFormatter.inr(report.getTotalDebits()));
                report.getLargestTransaction().ifPresent(tx ->
                        System.out.printf("Largest Tx     : %s (%s on %s)%n",
                                ConsoleFormatter.inr(tx.getAmount()), tx.getTransactionType(),
                                ConsoleFormatter.dateTime(tx.getCreatedAt())));
                System.out.println("Monthly Debits :");
                if (report.getMonthlyDebitBreakdown().isEmpty()) {
                    System.out.println("  None");
                } else {
                    report.getMonthlyDebitBreakdown().forEach((month, total) ->
                            System.out.printf("  %s : %s%n", month, ConsoleFormatter.inr(total)));
                }
                break;
            case "2":
                List<Transaction> top5 = analyticsService.getTopNHighValueTransactions(5);
                System.out.printf("%-6s %-14s %-15s %-15s %-22s%n", "ID", "Account", "Type", "Amount", "Description");
                ConsoleFormatter.printSeparator();
                top5.forEach(tx -> System.out.printf("%-6d %-14s %-15s %-15s %-22s%n",
                        tx.getTransactionId(), tx.getAccountNumber(), tx.getTransactionType(),
                        ConsoleFormatter.inr(tx.getAmount()), tx.getDescription()));
                break;
            case "3":
                Map<Account.AccountType, BigDecimal> grouped = analyticsService.getTotalBalanceByAccountType();
                grouped.forEach((type, sum) ->
                        System.out.printf("  %-10s : %s%n", type, ConsoleFormatter.inr(sum)));
                break;
            default:
                System.out.println("Invalid option.");
        }
    }

    private void manageFraudAlerts() throws BankingException {
        ConsoleFormatter.printHeader("Open Fraud Alerts");
        List<FraudAlert> alerts = bankService.getPrioritizedFraudAlerts();
        if (alerts.isEmpty()) {
            System.out.println("No open alerts.");
            return;
        }

        System.out.printf("%-6s %-8s %-14s %-22s %s%n", "ID", "Severity", "Account", "Rule", "Reason");
        ConsoleFormatter.printSeparator();
        for (FraudAlert a : alerts) {
            System.out.printf("%-6d %-8s %-14s %-22s %s%n",
                    a.getAlertId(), a.getSeverity(), a.getAccountNumber(), a.getRuleName(), a.getReason());
        }

        String resolve = prompt("Enter Alert ID to resolve (or press Enter to skip)");
        if (!resolve.isEmpty()) {
            long alertId = Long.parseLong(resolve);
            boolean updated = bankService.resolveFraudAlert(alertId);
            System.out.println(updated ? "Alert #" + alertId + " resolved." : "Alert not found or already resolved.");
        }
    }

    private void adminMenu() throws BankingException {
        ConsoleFormatter.printHeader("Admin Actions");
        System.out.println("1. Freeze Account");
        System.out.println("2. Activate Account");
        System.out.println("3. Credit Annual Interest");
        String sub = prompt("Choose action (1-3)");

        switch (sub) {
            case "1":
                String freezeAcc = prompt("Account Number").toUpperCase();
                bankService.updateAccountStatus(freezeAcc, Account.AccountStatus.FROZEN);
                System.out.println("Account " + freezeAcc + " frozen.");
                break;
            case "2":
                String activeAcc = prompt("Account Number").toUpperCase();
                bankService.updateAccountStatus(activeAcc, Account.AccountStatus.ACTIVE);
                System.out.println("Account " + activeAcc + " activated.");
                break;
            case "3":
                int credited = bankService.creditAnnualInterestToAllEligibleAccounts();
                System.out.println("Interest credited to " + credited + " account(s).");
                break;
            default:
                System.out.println("Invalid option.");
        }
    }

    private void runTransferLoadTest() throws BankingException {
        ConsoleFormatter.printHeader("Concurrent Transfer Test");
        String accA = prompt("First Account (e.g. CB2026000001)").toUpperCase();
        String accB = prompt("Second Account (e.g. CB2026000002)").toUpperCase();
        int pairs = Integer.parseInt(prompt("Transfers per direction (e.g. 5)"));
        BigDecimal amt = new BigDecimal(prompt("Amount per transfer (INR)"));

        System.out.println("Running " + (pairs * 2) + " concurrent transfers...");
        TransferLoadTestService.LoadTestReport report =
                loadTestService.runBidirectionalTransferTest(accA, accB, pairs, amt);

        System.out.println("Attempted         : " + report.getTotalAttempted());
        System.out.println("Succeeded         : " + report.getSucceeded());
        System.out.println("Failed            : " + report.getFailed());
        System.out.println("Combined Before   : " + ConsoleFormatter.inr(report.getCombinedBefore()));
        System.out.println("Combined After    : " + ConsoleFormatter.inr(report.getCombinedAfter()));
        System.out.println("Balance Consistent: " + (report.isBalanceConsistent() ? "YES" : "NO"));
        System.out.println("Time Taken        : " + report.getElapsedMs() + " ms");
    }

    private String prompt(String label) {
        System.out.print(label + ": ");
        return scanner.nextLine().trim();
    }
}
