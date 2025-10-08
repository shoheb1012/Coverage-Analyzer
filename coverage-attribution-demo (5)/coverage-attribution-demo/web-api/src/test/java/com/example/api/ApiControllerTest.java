package com.example.api;

import org.junit.Test;
import java.util.Map;
import static org.junit.Assert.*;

/**
 * Tests that exercise Calculator, StringHelper, and DateHelper from shared modules
 */
public class ApiControllerTest {

    @Test
    public void testHealthCheck() {
        ApiController controller = new ApiController();

        // This will use DateHelper.formatDate() and Calculator.multiply()
        Map<String, Object> response = controller.healthCheck();

        assertEquals("OK", response.get("status"));
        assertNotNull(response.get("timestamp"));
        assertEquals(24, response.get("uptime_hours")); // 2 * 12 from Calculator.multiply()
    }

    @Test
    public void testValidateInput() {
        ApiController controller = new ApiController();

        // This will use multiple StringHelper methods and Calculator.isEven()
        Map<String, Object> response = controller.validateInput("hello world test");

        assertEquals(false, response.get("isEmpty"));
        assertEquals("Hello world test", response.get("capitalized"));
        assertEquals(3, response.get("wordCount"));
        assertEquals(false, response.get("hasEvenWordCount")); // 3 is odd
    }

    @Test
    public void testCalculateBusinessDays() {
        ApiController controller = new ApiController();

        // This will use DateHelper methods and Calculator.subtract()
        Map<String, Object> response = controller.calculateBusinessDays("2024-01-01", 5);

        assertEquals(true, response.get("success"));
        assertEquals(5, response.get("businessDays"));
        assertNotNull(response.get("endDate"));
    }

    @Test
    public void testProcessText() {
        ApiController controller = new ApiController();

        // This will use multiple StringHelper methods and Calculator methods
        Map<String, Object> response = controller.processText("hello world", 8);

        assertEquals("hello world", response.get("original"));
        assertEquals("dlrow olleh", response.get("reversed"));
        assertEquals("Hello world", response.get("capitalized"));
        assertEquals("hello wo...", response.get("truncated"));
        assertEquals(2, response.get("wordCount"));
        assertEquals(true, response.get("isPrimeWordCount")); // 2 is prime
        assertEquals(22, response.get("doubleLength")); // 11 * 2
    }

    @Test
    public void testProcessTextWithNull() {
        ApiController controller = new ApiController();

        Map<String, Object> response = controller.processText(null, 10);

        assertEquals("Text cannot be null", response.get("error"));
    }


}