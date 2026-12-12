package com.corebank.util;

import com.corebank.model.Transaction;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public final class StatementExporter {

    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter DISPLAY_TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private StatementExporter() {
    }

    public static Path exportToCsv(String accountNumber, List<Transaction> transactions) throws IOException {
        Path exportDir = Paths.get("exports");
        if (!Files.exists(exportDir)) {
            Files.createDirectories(exportDir);
        }

        String fileName = String.format("statement_%s_%s.csv", accountNumber, LocalDateTime.now().format(FILE_TS));
        Path outputFile = exportDir.resolve(fileName);

        try (BufferedWriter writer = Files.newBufferedWriter(outputFile, StandardCharsets.UTF_8)) {
            writer.write("TransactionID,ReferenceNo,Timestamp,Type,Counterparty,Amount(INR),BalanceAfter(INR),Description");
            writer.newLine();

            for (Transaction tx : transactions) {
                String line = String.join(",",
                        String.valueOf(tx.getTransactionId()),
                        escapeCsv(tx.getReferenceNo()),
                        tx.getCreatedAt() != null ? tx.getCreatedAt().format(DISPLAY_TS) : "",
                        tx.getTransactionType().name(),
                        escapeCsv(tx.getCounterpartyAccount() != null ? tx.getCounterpartyAccount() : "-"),
                        tx.getAmount().toPlainString(),
                        tx.getBalanceAfter().toPlainString(),
                        escapeCsv(tx.getDescription() != null ? tx.getDescription() : "")
                );
                writer.write(line);
                writer.newLine();
            }
        }
        return outputFile.toAbsolutePath();
    }

    private static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
