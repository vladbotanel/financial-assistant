package com.financialassistant.transaction;

import com.financialassistant.report.CategoryTotal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    /** Custom query (JPQL): cat s-a cheltuit pe o categorie intr-un interval - folosit la bugete. */
    @Query("""
            select coalesce(sum(t.amount), 0) from Transaction t
            where t.category.id = :categoryId and t.type = com.financialassistant.transaction.TransactionType.EXPENSE
              and t.date between :from and :to
            """)
    BigDecimal sumExpensesForCategory(@Param("categoryId") Long categoryId,
                                      @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Custom query (JPQL cu GROUP BY): totaluri pe categorie pentru un utilizator, tip si perioada. */
    @Query("""
            select new com.financialassistant.report.CategoryTotal(c.id, c.name, c.color, sum(t.amount), count(t))
            from Transaction t left join t.category c
            where t.account.user.id = :userId and t.type = :type and t.date between :from and :to
            group by c.id, c.name, c.color
            order by sum(t.amount) desc
            """)
    List<CategoryTotal> totalsByCategory(@Param("userId") Long userId, @Param("type") TransactionType type,
                                         @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select coalesce(sum(t.amount), 0) from Transaction t
            where t.account.user.id = :userId and t.type = :type and t.date between :from and :to
            """)
    BigDecimal sumByType(@Param("userId") Long userId, @Param("type") TransactionType type,
                         @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Custom query (SQL nativ): venituri si cheltuieli pe fiecare luna, incepand cu o data. */
    @Query(value = """
            SELECT YEAR(t.date) AS yr, MONTH(t.date) AS mon,
                   COALESCE(SUM(CASE WHEN t.type = 'INCOME' THEN t.amount ELSE 0 END), 0) AS income,
                   COALESCE(SUM(CASE WHEN t.type = 'EXPENSE' THEN t.amount ELSE 0 END), 0) AS expense
            FROM transactions t
            JOIN accounts a ON a.id = t.account_id
            WHERE a.user_id = :userId AND t.date >= :from
            GROUP BY YEAR(t.date), MONTH(t.date)
            ORDER BY YEAR(t.date), MONTH(t.date)
            """, nativeQuery = true)
    List<MonthlyTotalsView> monthlyTotals(@Param("userId") Long userId, @Param("from") LocalDate from);

    /** Custom query (JPQL): cele mai mari cheltuieli dintr-o perioada. */
    @Query("""
            select t from Transaction t
            where t.account.user.id = :userId and t.type = com.financialassistant.transaction.TransactionType.EXPENSE
              and t.date between :from and :to
            order by t.amount desc
            """)
    List<Transaction> largestExpenses(@Param("userId") Long userId, @Param("from") LocalDate from,
                                      @Param("to") LocalDate to, org.springframework.data.domain.Limit limit);

    /**
     * Custom query (JPQL): tranzactiile carora utilizatorul le-a ales singur categoria (nu AI-ul), cele mai recente
     * primele. Folosite de categorizarea automata ca sa "invete" din alegerile lui.
     */
    @Query("""
            select t from Transaction t
            where t.account.user.id = :userId and t.type = :type and t.category is not null
              and t.aiCategorized = false and t.description is not null and t.recurringPayment is null
            order by t.date desc, t.id desc
            """)
    List<Transaction> confirmedCategorizations(@Param("userId") Long userId, @Param("type") TransactionType type,
                                               org.springframework.data.domain.Limit limit);

    List<Transaction> findTop10ByAccountUserIdOrderByDateDescIdDesc(Long userId);

    List<Transaction> findByAccountUserIdAndDateAfter(Long userId, LocalDate after);

    boolean existsByAccountId(Long accountId);

    boolean existsByCategoryId(Long categoryId);

    @Modifying
    @Query("update Transaction t set t.recurringPayment = null where t.recurringPayment.id = :recurringId")
    void detachRecurringPayment(@Param("recurringId") Long recurringId);

    @Modifying(flushAutomatically = true)
    @Query("delete from Transaction t where t.account.id in (select a.id from Account a where a.user.id = :userId)")
    void deleteByUserId(@Param("userId") Long userId);

    interface MonthlyTotalsView {
        Number getYr();

        Number getMon();

        BigDecimal getIncome();

        BigDecimal getExpense();
    }
}
