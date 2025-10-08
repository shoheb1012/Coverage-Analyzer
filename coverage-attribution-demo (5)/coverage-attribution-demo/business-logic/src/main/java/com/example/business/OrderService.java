package com.example.business;

import com.example.core.Calculator;
import com.example.core.StringHelper;
import com.example.data.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Business logic that uses shared-core and data-layer
 */
public class OrderService {

    private final Calculator calculator = new Calculator();
    private final StringHelper stringHelper = new StringHelper();
    private final UserRepository userRepository = new UserRepository();

    public BigDecimal calculateTotal(List<OrderItem> items) {
        BigDecimal total = BigDecimal.ZERO;

        for (OrderItem item : items) {
            // Using Calculator.multiply() from shared-core
            int itemTotal = calculator.multiply(item.getQuantity(), item.getPrice().intValue());
            total = total.add(BigDecimal.valueOf(itemTotal));
        }

        return total;
    }

    public BigDecimal applyDiscount(BigDecimal amount, int discountPercent) {
        // Using Calculator from shared-core
        int discountAmount = calculator.divide(
                calculator.multiply(amount.intValue(), discountPercent),
                100
        );
        return amount.subtract(BigDecimal.valueOf(discountAmount));
    }

    public String generateOrderSummary(String userId, List<OrderItem> items) {
        UserRepository.User user = userRepository.findUser(userId);
        if (user == null) {
            return "Invalid user";
        }

        // Using StringHelper.capitalize() from shared-core
        String customerName = stringHelper.capitalize(user.getName());
        BigDecimal total = calculateTotal(items);

        return String.format("Order for %s: %d items, Total: $%.2f",
                customerName, items.size(), total);
    }

    public boolean isValidOrderDescription(String description) {
        // Using StringHelper from shared-core
        if (stringHelper.isEmpty(description)) {
            return false;
        }

        // Using Calculator from shared-core
        int wordCount = stringHelper.countWords(description);
        return calculator.isEven(wordCount) || wordCount > 3;
    }

    public static class OrderItem {
        private String name;
        private int quantity;
        private BigDecimal price;

        public OrderItem(String name, int quantity, BigDecimal price) {
            this.name = name;
            this.quantity = quantity;
            this.price = price;
        }

        // Getters
        public String getName() { return name; }
        public int getQuantity() { return quantity; }
        public BigDecimal getPrice() { return price; }
    }
}
