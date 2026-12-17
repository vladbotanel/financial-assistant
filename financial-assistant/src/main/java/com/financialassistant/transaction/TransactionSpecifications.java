package com.financialassistant.transaction;

import com.financialassistant.transaction.TransactionDtos.TransactionFilter;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/** Construieste dinamic WHERE-ul pentru cautarea filtrata de tranzactii (JPA Criteria API). */
public final class TransactionSpecifications {
    private TransactionSpecifications() {
    }

    public static Specification<Transaction> matching(TransactionFilter f) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(root.get("account").get("user").get("id"), f.userId()));
            if (f.accountId() != null) p.add(cb.equal(root.get("account").get("id"), f.accountId()));
            if (f.categoryId() != null) p.add(cb.equal(root.get("category").get("id"), f.categoryId()));
            if (Boolean.TRUE.equals(f.uncategorized())) p.add(cb.isNull(root.get("category")));
            if (f.type() != null) p.add(cb.equal(root.get("type"), f.type()));
            if (f.from() != null) p.add(cb.greaterThanOrEqualTo(root.get("date"), f.from()));
            if (f.to() != null) p.add(cb.lessThanOrEqualTo(root.get("date"), f.to()));
            if (f.minAmount() != null) p.add(cb.greaterThanOrEqualTo(root.get("amount"), f.minAmount()));
            if (f.maxAmount() != null) p.add(cb.lessThanOrEqualTo(root.get("amount"), f.maxAmount()));
            if (f.q() != null && !f.q().isBlank()) {
                // % si _ sunt caractere speciale in LIKE: le escapam ca sa fie cautate ca text obisnuit
                String text = f.q().trim().toLowerCase()
                        .replace("!", "!!").replace("%", "!%").replace("_", "!_");
                p.add(cb.like(cb.lower(root.get("description")), "%" + text + "%", '!'));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
    }
}
