package com.example.data;

import org.junit.Test;
import java.time.LocalDate;
import static org.junit.Assert.*;

/**
 * Tests that exercise shared-core StringHelper and shared-utils DateHelper
 */
public class UserRepositoryTest {

    @Test
    public void testSaveAndFindUser() {
        UserRepository repo = new UserRepository();
        UserRepository.User user = new UserRepository.User("1", "john doe", LocalDate.now());

        repo.saveUser(user); // Uses StringHelper.isEmpty()
        UserRepository.User found = repo.findUser("1");

        assertNotNull(found);
        assertEquals("john doe", found.getName());
    }

    @Test
    public void testGetUserSummary() {
        UserRepository repo = new UserRepository();
        UserRepository.User user = new UserRepository.User("1", "jane smith", LocalDate.now().minusDays(5));

        repo.saveUser(user);
        String summary = repo.getUserSummary("1"); // Uses StringHelper.capitalize() and DateHelper.daysBetween()

        assertTrue(summary.contains("Jane smith")); // Capitalized by StringHelper
        assertTrue(summary.contains("5 days ago")); // Calculated by DateHelper
    }

    @Test(expected = IllegalArgumentException.class)
    public void testSaveUserWithEmptyName() {
        UserRepository repo = new UserRepository();
        UserRepository.User user = new UserRepository.User("1", "", LocalDate.now());

        repo.saveUser(user); // Should use StringHelper.isEmpty() and throw exception
    }
}
