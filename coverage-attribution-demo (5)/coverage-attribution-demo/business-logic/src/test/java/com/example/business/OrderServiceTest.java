package com.example.business;

import com.example.core.Calculator;
import org.junit.Test;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

/**
 * Tests that exercise Calculator and StringHelper from shared-core
 */
public class OrderServiceTest {

    @Test
    public void testCalculateTotal() {
        OrderService service = new OrderService();
        List<OrderService.OrderItem> items = Arrays.asList(
                new OrderService.OrderItem("Item1", 2, BigDecimal.valueOf(10)),
                new OrderService.OrderItem("Item2", 3, BigDecimal.valueOf(5))
        );

        // This will use Calculator.multiply() from shared-core
        BigDecimal total = service.calculateTotal(items);
        assertEquals(BigDecimal.valueOf(35), total); // 2*10 + 3*5 = 35
    }

    @Test
    public void testApplyDiscount() {
        OrderService service = new OrderService();

        // This will use Calculator.multiply() and Calculator.divide() from shared-core
        BigDecimal discounted = service.applyDiscount(BigDecimal.valueOf(100), 10);
        assertEquals(BigDecimal.valueOf(90), discounted);
    }

    @Test
    public void testIsValidOrderDescription() {
        OrderService service = new OrderService();

        // These will use StringHelper.isEmpty(), StringHelper.countWords(), and Calculator.isEven()
        assertTrue(service.isValidOrderDescription("four word order description")); // 4 words, even
        assertTrue(service.isValidOrderDescription("this is a very long description")); // 6 words, > 3
        assertFalse(service.isValidOrderDescription("short")); // 1 word, odd and <= 3
        assertFalse(service.isValidOrderDescription("")); // empty
    }

    @Test
    public void addNumber()
    {
        Calculator calculator = new Calculator();
        assertEquals(2,calculator.add(1,1));
    }
}
