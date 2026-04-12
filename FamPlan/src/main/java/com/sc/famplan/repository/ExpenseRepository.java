package com.sc.famplan.repository;

import com.sc.famplan.dto.CategorySummaryDTO;
import com.sc.famplan.entity.Expense;
import com.sc.famplan.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ExpenseRepository extends JpaRepository<Expense, Long>, JpaSpecificationExecutor<Expense> {
    @Query("""
            select sum(e.amount)
            from Expense e
            where e.user = :user
            """)
    Double getTotalByUser(@Param("user") User user);

    @Query("""
            select sum(e.amount)
            from Expense e
            where e.user = :user
              and e.date between :startDate and :endDate
            """)
    Double getTotalByUserBetweenDates(@Param("user") User user,
                                      @Param("startDate") LocalDate startDate,
                                      @Param("endDate") LocalDate endDate);

    @Query("""
            select new com.sc.famplan.dto.CategorySummaryDTO(c.name, sum(e.amount))
            from Expense e
            join e.category c
            where e.user = :user
            group by c.name
            order by c.name
            """)
    List<CategorySummaryDTO> getTotalbyCategoryByCategory(@Param("user") User user);

    @Query("""
            select new com.sc.famplan.dto.CategorySummaryDTO(c.name, sum(e.amount))
            from Expense e
            join e.category c
            where e.user = :user
              and e.date between :startDate and :endDate
            group by c.name
            order by c.name
            """)
    List<CategorySummaryDTO> summarizeByCategoryForUserBetweenDates(@Param("user") User user,
                                                                    @Param("startDate") LocalDate startDate,
                                                                    @Param("endDate") LocalDate endDate);

    Optional<Expense> findByIdAndUserEmail(Long id, String email);
}
