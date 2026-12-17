package com.financialassistant.recurring;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface RecurringPaymentRepository extends JpaRepository<RecurringPayment, Long> {
    List<RecurringPayment> findByUserIdOrderByNextDueDate(Long userId);

    /** Custom query: platile active scadente pana la o anumita data (inclusiv cele restante). */
    @Query("select r from RecurringPayment r where r.active = true and r.nextDueDate <= :date order by r.nextDueDate")
    List<RecurringPayment> findDueUntil(@Param("date") LocalDate date);

    /** Custom query: platile active ale unui utilizator care urmeaza intr-un interval. */
    @Query("""
            select r from RecurringPayment r
            where r.user.id = :userId and r.active = true and r.nextDueDate between :from and :to
            order by r.nextDueDate
            """)
    List<RecurringPayment> findUpcoming(@Param("userId") Long userId, @Param("from") LocalDate from,
                                        @Param("to") LocalDate to);

    boolean existsByAccountId(Long accountId);

    boolean existsByCategoryId(Long categoryId);

    void deleteByUserId(Long userId);

    @Modifying
    @Query("update RecurringPayment r set r.active = false where r.account.id = :accountId")
    int deactivateByAccountId(@Param("accountId") Long accountId);
}
