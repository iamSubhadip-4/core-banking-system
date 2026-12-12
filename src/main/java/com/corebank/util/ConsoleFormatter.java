package com.corebank.util;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class ConsoleFormatter {

    private static final NumberFormat INR_FORMAT = NumberFormat.getNumberInstance(new Locale("en", "IN"));
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm:ss");

    static {
        INR_FORMAT.setMinimumFractionDigits(2);
        INR_FORMAT.setMaximumFractionDigits(2);
    }

    private ConsoleFormatter() {
    }

    public static String inr(BigDecimal amount) {
        if (amount == null) {
            return "Rs. 0.00";
        }
        return "Rs. " + INR_FORMAT.format(amount);
    }

    public static String dateTime(LocalDateTime dt) {
        return dt != null ? dt.format(DATE_TIME_FMT) : "-";
    }

    public static void printHeader(String title) {
        System.out.println("\n--- " + title + " ---");
    }

    public static void printSeparator() {
        System.out.println("--------------------------------------------------------------------------------");
    }
}
