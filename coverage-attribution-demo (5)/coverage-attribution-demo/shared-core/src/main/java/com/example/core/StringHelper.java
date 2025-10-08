package com.example.core;

/**
 * String utilities shared across modules
 */
public class StringHelper {

    public String reverse(String input) {
        if (input == null) return null;
        return new StringBuilder(input).reverse().toString();
    }

    public boolean isEmpty(String input) {
        return input == null || input.trim().isEmpty();
    }

    public String capitalize(String input) {
        if (isEmpty(input)) return input;
        return input.substring(0, 1).toUpperCase() + input.substring(1).toLowerCase();
    }

    public int countWords(String input) {
        if (isEmpty(input)) return 0;
        return input.trim().split("\\s+").length;
    }

    public String truncate(String input, int maxLength) {
        if (input == null || input.length() <= maxLength) {
            return input;
        }
        return input.substring(0, maxLength) + "...";
    }
}