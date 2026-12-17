package com.financialassistant.goal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SavingsGoalRepository extends JpaRepository<SavingsGoal, Long> {
    List<SavingsGoal> findByUserIdOrderByDeadlineAsc(Long userId);

    List<SavingsGoal> findByUserIdAndStatusOrderByDeadlineAsc(Long userId, GoalStatus status);

    void deleteByUserId(Long userId);
}
