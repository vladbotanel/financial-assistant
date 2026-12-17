package com.financialassistant.category;

import com.financialassistant.transaction.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findByUserIdOrderByName(Long userId);

    List<Category> findByUserIdAndTypeOrderByName(Long userId, TransactionType type);

    boolean existsByUserIdAndTypeAndNameIgnoreCase(Long userId, TransactionType type, String name);

    void deleteByUserId(Long userId);
}
