package com.example.batch;

import org.junit.Test;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

/**
 * Tests that exercise Calculator, StringHelper, and DateHelper from shared modules
 */
public class DataProcessorTest {

    @Test
    public void testProcessUserData() {
        DataProcessor processor = new DataProcessor();

        List<String> names = Arrays.asList("john doe", "jane smith", "");
        List<String> ids = Arrays.asList("1", "2", "3");

        // This will use Calculator.add(), StringHelper.isEmpty(), StringHelper.capitalize()
        DataProcessor.BatchResult result = processor.processUserData(names, ids);

        assertEquals(3, result.getTotalProcessed());
        assertEquals(2, result.getSuccessful()); // Empty name should fail
        assertEquals(1, result.getFailed());
        assertFalse(result.getErrors().isEmpty());
    }

    @Test
    public void testGenerateReport() {
        DataProcessor processor = new DataProcessor();

        LocalDate start = LocalDate.of(2024, 1, 1);
        LocalDate end = LocalDate.of(2024, 1, 31);

        // This will use DateHelper.daysBetween(), DateHelper.formatDate(),
        // Calculator.isEven(), and StringHelper.capitalize()
        DataProcessor.Report report = processor.generateReport(start, end);

        assertEquals(30, report.getDaysCovered()); // Jan 1 to Jan 31
        assertTrue(report.getPeriod().contains("2024-01-01"));
        assertTrue(report.getPeriod().contains("2024-01-31"));
        assertNotNull(report.getSummary());
        assertTrue(report.getSummary().substring(0, 1).equals(report.getSummary().substring(0, 1).toUpperCase()));
    }

    @Test
    public void testCleanTextData() {
        DataProcessor processor = new DataProcessor();

        List<String> rawData = Arrays.asList(
                "hello world", // 2 words (even)
                "test", // 1 word (odd, non-prime) - should be truncated
                "this is good", // 3 words (odd, prime)
                null, // should be skipped
                "", // should be skipped
                "one two three four" // 4 words (even)
        );

        // This will use StringHelper.isEmpty(), StringHelper.capitalize(),
        // StringHelper.countWords(), Calculator.isPrime(), Calculator.isEven(), StringHelper.truncate()
        List<String> cleaned = processor.cleanTextData(rawData);

        assertEquals(4, cleaned.size()); // null and empty should be filtered out
        assertTrue(cleaned.contains("Hello world")); // 2 words (even)
        assertTrue(cleaned.contains("This is good")); // 3 words (prime)
        assertTrue(cleaned.contains("One two three four")); // 4 words (even)

        // "Test" should be truncated because 1 word is odd and non-prime
        assertTrue(cleaned.stream().anyMatch(s -> s.equals("Test") || s.equals("Test...")));
    }

    @Test
    public void testProcessUserDataMismatch() {
        DataProcessor processor = new DataProcessor();

        List<String> names = Arrays.asList("john", "jane");
        List<String> ids = Arrays.asList("1"); // Different size

        DataProcessor.BatchResult result = processor.processUserData(names, ids);

        assertEquals(0, result.getTotalProcessed());
        assertFalse(result.getErrors().isEmpty());
        assertTrue(result.getErrors().get(0).contains("mismatch"));
    }


}