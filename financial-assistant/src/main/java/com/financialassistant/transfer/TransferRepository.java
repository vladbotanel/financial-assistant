package com.financialassistant.transfer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TransferRepository extends JpaRepository<Transfer, Long> {
    @Query("select t from Transfer t where t.fromAccount.user.id = :userId order by t.date desc, t.id desc")
    List<Transfer> findByUserId(@Param("userId") Long userId);

    @Query("""
            select t from Transfer t where t.fromAccount.id = :accountId or t.toAccount.id = :accountId
            order by t.date desc, t.id desc
            """)
    List<Transfer> findByAccountId(@Param("accountId") Long accountId);

    boolean existsByFromAccountIdOrToAccountId(Long fromAccountId, Long toAccountId);

    @Modifying(flushAutomatically = true)
    @Query("delete from Transfer t where t.fromAccount.id in (select a.id from Account a where a.user.id = :userId)")
    void deleteByUserId(@Param("userId") Long userId);
}
