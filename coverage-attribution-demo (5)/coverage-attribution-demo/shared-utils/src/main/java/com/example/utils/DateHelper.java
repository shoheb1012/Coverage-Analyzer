package com.example.utils;

import com.example.core.Calculator;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/**
 * Date utilities that depend on shared-core
 */
public class DateHelper {

    private final Calculator calculator = new Calculator();

    public String formatDate(LocalDate date) {
        return date.format(DateTimeFormatter.ISO_LOCAL_DATE);
    }

    public long daysBetween(LocalDate start, LocalDate end) {
        long days = ChronoUnit.DAYS.between(start, end);
        return calculator.subtract((int) days, 0); // Using shared Calculator
    }

    public boolean isWeekend(LocalDate date) {
        int dayOfWeek = date.getDayOfWeek().getValue();
        return dayOfWeek == 6 || dayOfWeek == 7;
    }

    public LocalDate addBusinessDays(LocalDate date, int businessDays) {
        LocalDate result = date;
        int addedDays = 0;

        while (addedDays < businessDays) {
            result = result.plusDays(1);
            if (!isWeekend(result)) {
                addedDays++;
            }
        }
        return result;
    }
}