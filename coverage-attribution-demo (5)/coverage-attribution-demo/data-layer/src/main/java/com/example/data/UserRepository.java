package com.example.data;

import com.example.core.StringHelper;
import com.example.utils.DateHelper;
import java.time.LocalDate;
import java.util.*;

/**
 * Data layer that uses both shared-core and shared-utils
 */
public class UserRepository {

    private final StringHelper stringHelper = new StringHelper();
    private final DateHelper dateHelper = new DateHelper();
    private final Map<String, User> users = new HashMap<>();

    public void saveUser(User user) {
        if (stringHelper.isEmpty(user.getName())) {
            throw new IllegalArgumentException("User name cannot be empty");
        }
        users.put(user.getId(), user);
    }

    public User findUser(String id) {
        return users.get(id);
    }

    public List<User> findActiveUsers() {
        List<User> activeUsers = new ArrayList<>();
        LocalDate thirtyDaysAgo = LocalDate.now().minusDays(30);

        for (User user : users.values()) {
            if (user.getLastLogin().isAfter(thirtyDaysAgo)) {
                activeUsers.add(user);
            }
        }
        return activeUsers;
    }

    public String getUserSummary(String userId) {
        User user = findUser(userId);
        if (user == null) return "User not found";

        String capitalizedName = stringHelper.capitalize(user.getName());
        long daysSinceLogin = dateHelper.daysBetween(user.getLastLogin(), LocalDate.now());

        return String.format("%s - Last login: %d days ago", capitalizedName, daysSinceLogin);
    }

    public static class User {
        private String id;
        private String name;
        private LocalDate lastLogin;

        public User(String id, String name, LocalDate lastLogin) {
            this.id = id;
            this.name = name;
            this.lastLogin = lastLogin;
        }

        // Getters
        public String getId() { return id; }
        public String getName() { return name; }
        public LocalDate getLastLogin() { return lastLogin; }
    }
}