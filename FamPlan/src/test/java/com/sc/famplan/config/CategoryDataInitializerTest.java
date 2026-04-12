package com.sc.famplan.config;

import com.sc.famplan.repository.CategoryRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class CategoryDataInitializerTest {
    private static final List<String> REQUIRED_CATEGORIES = List.of(
            "Rent",
            "Car Loans",
            "Student Loans",
            "Clothing",
            "Groceries",
            "Entertainment",
            "Gas",
            "Dining Out"
    );

    @Autowired
    private CategoryRepository categoryRepository;

    @Test
    void seedsRequiredCategoriesOnStartup() {
        List<String> existingNames = categoryRepository.findAll().stream()
                .map(category -> category.getName())
                .toList();

        assertTrue(existingNames.containsAll(REQUIRED_CATEGORIES));
    }
}
