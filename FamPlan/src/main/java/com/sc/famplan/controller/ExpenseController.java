package com.sc.famplan.controller;

import com.sc.famplan.dto.ExpenseSummaryDTO;
import com.sc.famplan.entity.Expense;
import com.sc.famplan.service.ExpenseService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/expenses")
public class ExpenseController {
    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @GetMapping
    public Page<ExpenseResponse> getExpenses(Authentication authentication,
                                             @RequestParam(required = false)
                                             @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                             LocalDate startDate,
                                             @RequestParam(required = false)
                                             @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                             LocalDate endDate,
                                             @RequestParam(required = false) Long categoryId,
                                             @PageableDefault(size = 20, sort = "date") Pageable pageable) {
        return expenseService.getExpenses(authentication.getName(), startDate, endDate, categoryId, pageable);
    }

    @GetMapping("/summary")
    public ExpenseSummaryDTO getExpenseSummary(Authentication authentication,
                                               @RequestParam(required = false)
                                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                               LocalDate startDate,
                                               @RequestParam(required = false)
                                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                               LocalDate endDate) {
        return expenseService.getExpenseSummary(authentication.getName(), startDate, endDate);
    }

    @GetMapping("/{id}")
    public ExpenseResponse getExpense(@PathVariable Long id, Authentication authentication) {
        return expenseService.getExpense(id, authentication.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseResponse createExpense(@RequestBody ExpenseRequest request, Authentication authentication) {
        return expenseService.createExpense(request, authentication.getName());
    }

    @PutMapping("/{id}")
    public ExpenseResponse updateExpense(@PathVariable Long id,
                                         @RequestBody ExpenseRequest request,
                                         Authentication authentication) {
        return expenseService.updateExpense(id, request, authentication.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteExpense(@PathVariable Long id, Authentication authentication) {
        expenseService.deleteExpense(id, authentication.getName());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleResponseStatusException(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode())
                .body(Map.of("error", ex.getReason() == null ? "Request failed" : ex.getReason()));
    }

    public record ExpenseRequest(Double amount,
                                 String description,
                                 LocalDate date,
                                 Long categoryId,
                                 Long householdId) {
    }

    public record ExpenseResponse(Long id,
                                  Double amount,
                                  String description,
                                  LocalDate date,
                                  Long categoryId,
                                  String categoryName,
                                  Long householdId,
                                  String householdName,
                                  Long userId,
                                  String userEmail) {
        public static ExpenseResponse from(Expense expense) {
            return new ExpenseResponse(
                    expense.getId(),
                    expense.getAmount(),
                    expense.getDescription(),
                    expense.getDate(),
                    expense.getCategory() == null ? null : expense.getCategory().getId(),
                    expense.getCategory() == null ? null : expense.getCategory().getName(),
                    expense.getHousehold() == null ? null : expense.getHousehold().getId(),
                    expense.getHousehold() == null ? null : expense.getHousehold().getName(),
                    expense.getUser() == null ? null : expense.getUser().getId(),
                    expense.getUser() == null ? null : expense.getUser().getEmail()
            );
        }
    }
}
