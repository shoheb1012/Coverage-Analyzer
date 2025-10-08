package com.example.batch;

import com.example.core.Calculator;
import com.example.core.StringHelper;
import com.example.utils.DateHelper;
import com.example.data.UserRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

/**
 * Batch processor that uses shared-core, shared-utils, and data-layer
 */
public class DataProcessor {

    private final Calculator calculator = new Calculator();
    private final StringHelper stringHelper = new StringHelper();
    private final DateHelper dateHelper = new DateHelper();
    private final UserRepository userRepository = new UserRepository();

    public BatchResult processUserData(List<String> userNames, List<String> userIds) {
        BatchResult result = new BatchResult();

        if (userNames.size() != userIds.size()) {
            result.addError("User names and IDs count mismatch");
            return result;
        }

        // Using Calculator from shared-core
        int totalUsers = calculator.add(userNames.size(), 0);
        result.setTotalProcessed(totalUsers);

        for (int i = 0; i < userNames.size(); i++) {
            String name = userNames.get(i);
            String id = userIds.get(i);

            try {
                // Using StringHelper from shared-core
                if (stringHelper.isEmpty(name)) {
                    result.addError("Empty name for user ID: " + id);
                    continue;
                }

                String cleanName = stringHelper.capitalize(name.trim());
                UserRepository.User user = new UserRepository.User(id, cleanName, LocalDate.now());

                userRepository.saveUser(user);
                result.incrementSuccessful();

            } catch (Exception e) {
                result.addError("Failed to process user " + id + ": " + e.getMessage());
            }
        }

        return result;
    }

    public Report generateReport(LocalDate startDate, LocalDate endDate) {
        Report report = new Report();

        // Using DateHelper from shared-utils
        long daysBetween = dateHelper.daysBetween(startDate, endDate);
        String formattedStart = dateHelper.formatDate(startDate);
        String formattedEnd = dateHelper.formatDate(endDate);

        // Using Calculator from shared-core for statistics
        List<UserRepository.User> activeUsers = userRepository.findActiveUsers();
        int totalActive = activeUsers.size();
        int evenUserCount = calculator.isEven(totalActive) ? 1 : 0;

        report.setPeriod(formattedStart + " to " + formattedEnd);
        report.setDaysCovered(daysBetween);
        report.setActiveUsers(totalActive);
        report.setHasEvenActiveUsers(evenUserCount == 1);

        // Generate summary using StringHelper
        String summaryTemplate = "report for %d days with %d active users";
        String summary = String.format(summaryTemplate, daysBetween, totalActive);
        report.setSummary(stringHelper.capitalize(summary));

        return report;
    }

    public List<String> cleanTextData(List<String> rawData) {
        List<String> cleaned = new ArrayList<>();

        for (String data : rawData) {
            if (data == null) continue;

            // Using StringHelper from shared-core
            if (!stringHelper.isEmpty(data)) {
                String capitalized = stringHelper.capitalize(data);
                int wordCount = stringHelper.countWords(capitalized);

                // Using Calculator from shared-core
                if (calculator.isPrime(wordCount) || calculator.isEven(wordCount)) {
                    cleaned.add(capitalized);
                } else {
                    // Truncate odd non-prime word count entries
                    cleaned.add(stringHelper.truncate(capitalized, 10));
                }
            }
        }

        return cleaned;
    }

    public static class BatchResult {
        private int totalProcessed;
        private int successful;
        private List<String> errors = new ArrayList<>();

        public void setTotalProcessed(int total) { this.totalProcessed = total; }
        public void incrementSuccessful() { this.successful++; }
        public void addError(String error) { this.errors.add(error); }

        public int getTotalProcessed() { return totalProcessed; }
        public int getSuccessful() { return successful; }
        public int getFailed() { return totalProcessed - successful; }
        public List<String> getErrors() { return errors; }
    }

    public static class Report {
        private String period;
        private long daysCovered;
        private int activeUsers;
        private boolean hasEvenActiveUsers;
        private String summary;

        // Getters and Setters
        public String getPeriod() { return period; }
        public void setPeriod(String period) { this.period = period; }

        public long getDaysCovered() { return daysCovered; }
        public void setDaysCovered(long daysCovered) { this.daysCovered = daysCovered; }

        public int getActiveUsers() { return activeUsers; }
        public void setActiveUsers(int activeUsers) { this.activeUsers = activeUsers; }

        public boolean isHasEvenActiveUsers() { return hasEvenActiveUsers; }
        public void setHasEvenActiveUsers(boolean hasEvenActiveUsers) { this.hasEvenActiveUsers = hasEvenActiveUsers; }

        public String getSummary() { return summary; }
        public void setSummary(String summary) { this.summary = summary; }
    }
}
