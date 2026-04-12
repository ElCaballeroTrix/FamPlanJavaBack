package com.sc.famplan.config;

import com.sc.famplan.entity.Category;
import com.sc.famplan.repository.CategoryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class CategoryDataInitializer {
    private static final List<String> DEFAULT_CATEGORIES = List.of(
            "Rent",
            "Car Loans",
            "Student Loans",
            "Clothing",
            "Groceries",
            "Entertainment",
            "Gas",
            "Dining Out"
    );

    @Bean
    CommandLineRunner initializeCategories(CategoryRepository categoryRepository) {
        return args -> {
            for (String name : DEFAULT_CATEGORIES) {
                if (categoryRepository.existsByName(name)) {
                    continue;
                }

                Category category = new Category();
                category.setName(name);
                categoryRepository.save(category);
            }
        };
    }
}
