package com.financialassistant.goal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface GoalContributionRepository extends JpaRepository<GoalContribution, Long> {
    List<GoalContribution> findByGoalIdOrderByDateDescIdDesc(Long goalId);

    List<GoalContribution> findByAccountUserIdAndDateAfter(Long userId, LocalDate after);

    boolean existsByAccountId(Long accountId);

    void deleteByGoalId(Long goalId);

    @Modifying(flushAutomatically = true)
    @Query("delete from GoalContribution c where c.goal.id in (select g.id from SavingsGoal g where g.user.id = :userId)")
    void deleteByUserId(@Param("userId") Long userId);
}
