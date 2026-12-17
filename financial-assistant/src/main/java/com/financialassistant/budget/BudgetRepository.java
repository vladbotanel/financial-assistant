package com.financialassistant.budget;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BudgetRepository extends JpaRepository<Budget, Long> {
    List<Budget> findByUserIdAndYearAndMonthOrderByCategoryName(Long userId, int year, int month);

    List<Budget> findByUserIdOrderByYearDescMonthDesc(Long userId);

    Optional<Budget> findByCategoryIdAndYearAndMonth(Long categoryId, int year, int month);

    boolean existsByCategoryIdAndYearAndMonth(Long categoryId, int year, int month);

    boolean existsByCategoryIdAndYearAndMonthAndIdNot(Long categoryId, int year, int month, Long id);

    boolean existsByCategoryId(Long categoryId);

    void deleteByCategoryId(Long categoryId);

    void deleteByUserId(Long userId);
}
