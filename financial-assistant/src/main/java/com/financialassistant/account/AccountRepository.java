package com.financialassistant.account;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface AccountRepository extends JpaRepository<Account, Long> {
    List<Account> findByUserIdAndDeletedFalseOrderByName(Long userId);

    List<Account> findByUserIdAndTypeAndDeletedFalseOrderByName(Long userId, AccountType type);
    /** Custom query: averea totala a unui utilizator (suma soldurilor). */
    @Query("select coalesce(sum(a.balance), 0) from Account a where a.user.id = :userId")
    BigDecimal totalBalance(@Param("userId") Long userId);

    void deleteByUserId(Long userId);
}
