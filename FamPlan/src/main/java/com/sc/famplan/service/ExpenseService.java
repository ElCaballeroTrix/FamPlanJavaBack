package com.sc.famplan.service;

import com.sc.famplan.controller.ExpenseController;
import com.sc.famplan.dto.CategorySummaryDTO;
import com.sc.famplan.dto.ExpenseSummaryDTO;
import com.sc.famplan.entity.Category;
import com.sc.famplan.entity.Expense;
import com.sc.famplan.entity.Household;
import com.sc.famplan.entity.User;
import com.sc.famplan.repository.CategoryRepository;
import com.sc.famplan.repository.ExpenseRepository;
import com.sc.famplan.repository.HouseholdRepository;
import com.sc.famplan.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Set;

@Service
public class ExpenseService {
    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final HouseholdRepository householdRepository;

    public ExpenseService(ExpenseRepository expenseRepository,
                          UserRepository userRepository,
                          CategoryRepository categoryRepository,
                          HouseholdRepository householdRepository) {
        this.expenseRepository = expenseRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.householdRepository = householdRepository;
    }

    public Page<ExpenseController.ExpenseResponse> getExpenses(String email,
                                                               LocalDate startDate,
                                                               LocalDate endDate,
                                                               Long categoryId,
                                                               Pageable pageable) {
        validateDateRange(startDate, endDate);

        return expenseRepository.findAll(buildSpecification(email, startDate, endDate, categoryId), pageable)
                .map(ExpenseController.ExpenseResponse::from);
    }

    public ExpenseSummaryDTO getExpenseSummary(String email, LocalDate startDate, LocalDate endDate) {
        validateDateRange(startDate, endDate);

        User user = getUserByEmail(email);
        Double totalAmount = getTotalAmount(user, startDate, endDate);
        var categories = getCategorySummaries(user, startDate, endDate).stream()
                .map(summary -> new CategorySummaryDTO(summary.categoryName(), defaultIfNull(summary.totalAmount())))
                .toList();

        return new ExpenseSummaryDTO(defaultIfNull(totalAmount), categories);
    }

    public ExpenseController.ExpenseResponse getExpense(Long id, String email) {
        return ExpenseController.ExpenseResponse.from(getOwnedExpense(id, email));
    }

    public ExpenseController.ExpenseResponse createExpense(ExpenseController.ExpenseRequest request, String email) {
        User user = getUserByEmail(email);

        Expense expense = new Expense();
        applyRequest(expense, request, user);

        return ExpenseController.ExpenseResponse.from(expenseRepository.save(expense));
    }

    public ExpenseController.ExpenseResponse updateExpense(Long id,
                                                           ExpenseController.ExpenseRequest request,
                                                           String email) {
        Expense expense = getOwnedExpense(id, email);
        User user = expense.getUser();
        applyRequest(expense, request, user);

        return ExpenseController.ExpenseResponse.from(expenseRepository.save(expense));
    }

    public void deleteExpense(Long id, String email) {
        Expense expense = getOwnedExpense(id, email);
        expenseRepository.delete(expense);
    }

    private Expense getOwnedExpense(Long id, String email) {
        return expenseRepository.findByIdAndUserEmail(id, email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found"));
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private void applyRequest(Expense expense, ExpenseController.ExpenseRequest request, User user) {
        validateRequest(request);

        expense.setAmount(request.amount());
        expense.setDescription(request.description().trim());
        expense.setDate(request.date());
        expense.setCategory(getCategory(request.categoryId()));
        expense.setHousehold(getHousehold(request.householdId(), user));
        expense.setUser(user);
    }

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start date must be before or equal to end date");
        }
    }

    private Double getTotalAmount(User user, LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null) {
            return expenseRepository.getTotalByUserBetweenDates(user, startDate, endDate);
        }
        return expenseRepository.getTotalByUser(user);
    }

    private java.util.List<CategorySummaryDTO> getCategorySummaries(User user, LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null) {
            return expenseRepository.summarizeByCategoryForUserBetweenDates(user, startDate, endDate);
        }
        return expenseRepository.getTotalbyCategoryByCategory(user);
    }

    private Double defaultIfNull(Double amount) {
        return amount == null ? 0.0 : amount;
    }

    private Specification<Expense> buildSpecification(String email,
                                                      LocalDate startDate,
                                                      LocalDate endDate,
                                                      Long categoryId) {
        return (root, query, criteriaBuilder) -> {
            var predicate = criteriaBuilder.equal(root.get("user").get("email"), email);

            if (startDate != null) {
                predicate = criteriaBuilder.and(predicate,
                        criteriaBuilder.greaterThanOrEqualTo(root.get("date"), startDate));
            }

            if (endDate != null) {
                predicate = criteriaBuilder.and(predicate,
                        criteriaBuilder.lessThanOrEqualTo(root.get("date"), endDate));
            }

            if (categoryId != null) {
                predicate = criteriaBuilder.and(predicate,
                        criteriaBuilder.equal(root.get("category").get("id"), categoryId));
            }

            return predicate;
        };
    }

    private void validateRequest(ExpenseController.ExpenseRequest request) {
        if (request.amount() == null || request.amount() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Amount must be greater than zero");
        }
        if (request.description() == null || request.description().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Description is required");
        }
        if (request.date() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date is required");
        }
        if (request.categoryId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category is required");
        }
    }

    private Category getCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category not found"));
    }

    private Household getHousehold(Long householdId, User user) {
        if (householdId == null) {
            return null;
        }

        Household household = householdRepository.findById(householdId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Household not found"));

        Set<Household> households = user.getHouseholds();
        if (households == null || households.stream().noneMatch(item -> household.getId().equals(item.getId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Household does not belong to the authenticated user");
        }

        return household;
    }
}
