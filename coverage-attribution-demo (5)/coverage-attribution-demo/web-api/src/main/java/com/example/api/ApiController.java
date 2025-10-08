package com.example.api;

import com.example.core.Calculator;
import com.example.core.StringHelper;
import com.example.business.OrderService;
import com.example.utils.DateHelper;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * REST API controller that uses multiple shared modules
 */
public class ApiController {

    private final Calculator calculator = new Calculator();
    private final StringHelper stringHelper = new StringHelper();
    private final OrderService orderService = new OrderService();
    private final DateHelper dateHelper = new DateHelper();

    public Map<String, Object> healthCheck() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "OK");
        response.put("timestamp", dateHelper.formatDate(LocalDate.now()));

        // Using Calculator from shared-core to generate some stats
        response.put("uptime_hours", calculator.multiply(2, 12)); // Mock uptime

        return response;
    }

    public Map<String, Object> validateInput(String input) {
        Map<String, Object> response = new HashMap<>();

        // Using StringHelper from shared-core
        boolean isEmpty = stringHelper.isEmpty(input);
        String capitalized = stringHelper.capitalize(input);
        int wordCount = stringHelper.countWords(input);

        // Using Calculator from shared-core
        boolean evenWordCount = calculator.isEven(wordCount);

        response.put("isEmpty", isEmpty);
        response.put("capitalized", capitalized);
        response.put("wordCount", wordCount);
        response.put("hasEvenWordCount", evenWordCount);

        return response;
    }

    public Map<String, Object> calculateBusinessDays(String startDate, int days) {
        Map<String, Object> response = new HashMap<>();

        try {
            LocalDate start = LocalDate.parse(startDate);

            // Using DateHelper from shared-utils
            LocalDate endDate = dateHelper.addBusinessDays(start, days);
            long totalDays = dateHelper.daysBetween(start, endDate);

            // Using Calculator from shared-core for additional calculations
            int weekends = calculator.subtract((int) totalDays, days);

            response.put("startDate", dateHelper.formatDate(start));
            response.put("endDate", dateHelper.formatDate(endDate));
            response.put("businessDays", days);
            response.put("totalCalendarDays", totalDays);
            response.put("weekendDays", weekends);
            response.put("success", true);

        } catch (Exception e) {
            response.put("success", false);
            response.put("error", e.getMessage());
        }

        return response;
    }

    public Map<String, Object> processText(String text, int maxLength) {
        Map<String, Object> response = new HashMap<>();

        if (text == null) {
            response.put("error", "Text cannot be null");
            return response;
        }

        // Using multiple methods from StringHelper (shared-core)
        String reversed = stringHelper.reverse(text);
        String capitalized = stringHelper.capitalize(text);
        String truncated = stringHelper.truncate(text, maxLength);
        int wordCount = stringHelper.countWords(text);

        // Using Calculator from shared-core
        boolean isPrimeWordCount = calculator.isPrime(wordCount);
        int doubleLength = calculator.multiply(text.length(), 2);

        response.put("original", text);
        response.put("reversed", reversed);
        response.put("capitalized", capitalized);
        response.put("truncated", truncated);
        response.put("wordCount", wordCount);
        response.put("isPrimeWordCount", isPrimeWordCount);
        response.put("doubleLength", doubleLength);

        return response;
    }
}
