package com.sc.famplan.controller;

import com.sc.famplan.entity.Category;
import com.sc.famplan.entity.Expense;
import com.sc.famplan.entity.Household;
import com.sc.famplan.entity.User;
import com.sc.famplan.repository.CategoryRepository;
import com.sc.famplan.repository.ExpenseRepository;
import com.sc.famplan.repository.HouseholdRepository;
import com.sc.famplan.repository.UserRepository;
import com.sc.famplan.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ExpenseControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private HouseholdRepository householdRepository;

    private User owner;
    private User otherUser;
    private Category groceries;
    private Category entertainment;
    private Household ownerHousehold;

    @BeforeEach
    void setUp() {
        expenseRepository.deleteAll();
        userRepository.deleteAll();
        categoryRepository.deleteAll();
        householdRepository.deleteAll();

        ownerHousehold = new Household();
        ownerHousehold.setName("Main Home");
        ownerHousehold = householdRepository.save(ownerHousehold);

        groceries = new Category();
        groceries.setName("Groceries");
        groceries = categoryRepository.save(groceries);

        entertainment = new Category();
        entertainment.setName("Entertainment");
        entertainment = categoryRepository.save(entertainment);

        owner = new User();
        owner.setName("owner");
        owner.setEmail("owner@example.com");
        owner.setPassword("owner-secret");
        owner.setHouseholds(Set.of(ownerHousehold));
        owner = userRepository.save(owner);

        otherUser = new User();
        otherUser.setName("other");
        otherUser.setEmail("other@example.com");
        otherUser.setPassword("other-secret");
        otherUser = userRepository.save(otherUser);
    }

    @Test
    void createExpenseUsesAuthenticatedUser() throws Exception {
        mockMvc.perform(post("/api/expenses")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 42.5,
                                  "description": "Weekly groceries",
                                  "date": "2026-03-31",
                                  "categoryId": %d,
                                  "householdId": %d
                                }
                                """.formatted(groceries.getId(), ownerHousehold.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userEmail").value(owner.getEmail()))
                .andExpect(jsonPath("$.categoryId").value(groceries.getId()))
                .andExpect(jsonPath("$.householdId").value(ownerHousehold.getId()));
    }

    @Test
    void listExpensesReturnsOnlyAuthenticatedUsersExpenses() throws Exception {
        saveExpense(owner, "Owner expense");
        saveExpense(otherUser, "Other expense");

        mockMvc.perform(get("/api/expenses")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].description").value("Owner expense"))
                .andExpect(jsonPath("$.content[0].userEmail").value(owner.getEmail()))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.number").value(0));
    }

    @Test
    void listExpensesSupportsPaginationAndSort() throws Exception {
        saveExpense(owner, "Older expense", groceries, LocalDate.of(2026, 3, 29), 10.0);
        saveExpense(owner, "Newest expense", groceries, LocalDate.of(2026, 4, 1), 30.0);
        saveExpense(owner, "Middle expense", groceries, LocalDate.of(2026, 3, 31), 20.0);

        mockMvc.perform(get("/api/expenses")
                        .queryParam("page", "0")
                        .queryParam("size", "2")
                        .queryParam("sort", "amount,asc")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].description").value("Older expense"))
                .andExpect(jsonPath("$.content[1].description").value("Middle expense"))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void listExpensesSupportsOptionalDateAndCategoryFilters() throws Exception {
        saveExpense(owner, "Groceries in range", groceries, LocalDate.of(2026, 3, 30), 15.0);
        saveExpense(owner, "Entertainment in range", entertainment, LocalDate.of(2026, 3, 30), 25.0);
        saveExpense(owner, "Groceries out of range", groceries, LocalDate.of(2026, 4, 5), 35.0);

        mockMvc.perform(get("/api/expenses")
                        .queryParam("startDate", "2026-03-29")
                        .queryParam("endDate", "2026-03-31")
                        .queryParam("categoryId", groceries.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].description").value("Groceries in range"));
    }

    @Test
    void listExpensesRejectsInvalidDateRange() throws Exception {
        mockMvc.perform(get("/api/expenses")
                        .queryParam("startDate", "2026-04-02")
                        .queryParam("endDate", "2026-04-01")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.getEmail())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Start date must be before or equal to end date"));
    }

    @Test
    void getExpenseSummaryReturnsTotalAndPerCategoryTotals() throws Exception {
        saveExpense(owner, "Groceries 1", groceries, LocalDate.of(2026, 3, 30), 15.0);
        saveExpense(owner, "Groceries 2", groceries, LocalDate.of(2026, 3, 31), 10.0);
        saveExpense(owner, "Entertainment 1", entertainment, LocalDate.of(2026, 3, 31), 25.0);
        saveExpense(otherUser, "Other user expense", groceries, LocalDate.of(2026, 3, 31), 200.0);

        mockMvc.perform(get("/api/expenses/summary")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(50.0))
                .andExpect(jsonPath("$.categories.length()").value(2))
                .andExpect(jsonPath("$.categories[0].categoryName").value("Entertainment"))
                .andExpect(jsonPath("$.categories[0].totalAmount").value(25.0))
                .andExpect(jsonPath("$.categories[1].categoryName").value("Groceries"))
                .andExpect(jsonPath("$.categories[1].totalAmount").value(25.0));
    }

    @Test
    void getExpenseSummarySupportsOptionalDateFilters() throws Exception {
        saveExpense(owner, "Before range", groceries, LocalDate.of(2026, 3, 28), 15.0);
        saveExpense(owner, "In range groceries", groceries, LocalDate.of(2026, 3, 30), 10.0);
        saveExpense(owner, "In range entertainment", entertainment, LocalDate.of(2026, 3, 31), 20.0);
        saveExpense(owner, "After range", entertainment, LocalDate.of(2026, 4, 2), 50.0);

        mockMvc.perform(get("/api/expenses/summary")
                        .queryParam("startDate", "2026-03-29")
                        .queryParam("endDate", "2026-03-31")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(30.0))
                .andExpect(jsonPath("$.categories.length()").value(2))
                .andExpect(jsonPath("$.categories[0].categoryName").value("Entertainment"))
                .andExpect(jsonPath("$.categories[0].totalAmount").value(20.0))
                .andExpect(jsonPath("$.categories[1].categoryName").value("Groceries"))
                .andExpect(jsonPath("$.categories[1].totalAmount").value(10.0));
    }

    @Test
    void getExpenseSummaryRejectsInvalidDateRange() throws Exception {
        mockMvc.perform(get("/api/expenses/summary")
                        .queryParam("startDate", "2026-04-02")
                        .queryParam("endDate", "2026-04-01")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.getEmail())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Start date must be before or equal to end date"));
    }

    @Test
    void getExpenseRejectsAccessToAnotherUsersExpense() throws Exception {
        Expense otherExpense = saveExpense(otherUser, "Other expense");

        mockMvc.perform(get("/api/expenses/{id}", otherExpense.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.getEmail())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Expense not found"));
    }

    @Test
    void updateExpenseReplacesValues() throws Exception {
        Expense expense = saveExpense(owner, "Before update");

        mockMvc.perform(put("/api/expenses/{id}", expense.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 99.9,
                                  "description": "After update",
                                  "date": "2026-04-01",
                                  "categoryId": %d,
                                  "householdId": %d
                                }
                                """.formatted(groceries.getId(), ownerHousehold.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(99.9))
                .andExpect(jsonPath("$.description").value("After update"))
                .andExpect(jsonPath("$.date").value("2026-04-01"));
    }

    @Test
    void deleteExpenseRemovesOwnedExpense() throws Exception {
        Expense expense = saveExpense(owner, "Delete me");

        mockMvc.perform(delete("/api/expenses/{id}", expense.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.getEmail())))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/expenses/{id}", expense.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.getEmail())))
                .andExpect(status().isNotFound());
    }

    @Test
    void createExpenseRejectsHouseholdOutsideAuthenticatedUser() throws Exception {
        Household otherHousehold = new Household();
        otherHousehold.setName("Other Home");
        otherHousehold = householdRepository.save(otherHousehold);

        mockMvc.perform(post("/api/expenses")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 42.5,
                                  "description": "Weekly groceries",
                                  "date": "2026-03-31",
                                  "categoryId": %d,
                                  "householdId": %d
                                }
                                """.formatted(groceries.getId(), otherHousehold.getId())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Household does not belong to the authenticated user"));
    }

    @Test
    void protectedEndpointReturnsMessageWhenJwtIsMissing() throws Exception {
        mockMvc.perform(get("/api/expenses"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("JWT token is missing"));
    }

    @Test
    void protectedEndpointReturnsMessageWhenJwtIsExpired() throws Exception {
        mockMvc.perform(get("/api/expenses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateExpiredToken(owner.getEmail())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("JWT token is expired"));
    }

    private Expense saveExpense(User user, String description) {
        return saveExpense(user, description, groceries, LocalDate.of(2026, 3, 31), 12.34);
    }

    private Expense saveExpense(User user,
                                String description,
                                Category category,
                                LocalDate date,
                                double amount) {
        Expense expense = new Expense();
        expense.setAmount(amount);
        expense.setDescription(description);
        expense.setDate(date);
        expense.setCategory(category);
        expense.setUser(user);
        expense.setHousehold(user.getHouseholds() == null || user.getHouseholds().isEmpty()
                ? null
                : user.getHouseholds().iterator().next());
        return expenseRepository.save(expense);
    }

    private String bearer(String email) {
        return "Bearer " + jwtService.generateToken(email);
    }
}
