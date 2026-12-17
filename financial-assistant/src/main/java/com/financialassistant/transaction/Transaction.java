package com.financialassistant.transaction;

import com.financialassistant.account.Account;
import com.financialassistant.category.Category;
import com.financialassistant.recurring.RecurringPayment;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "transactions", indexes = @Index(name = "idx_transactions_date", columnList = "date"))
@Getter
@Setter
@NoArgsConstructor
public class Transaction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Suma e mereu pozitiva; directia banilor e data de {@link #type}. */
    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    private String description;

    @Column(nullable = false)
    private LocalDate date;

    @ManyToOne(optional = false)
    @JoinColumn(name = "account_id")
    private Account account;

    @ManyToOne
    @JoinColumn(name = "category_id")
    private Category category;

    /** true daca categoria a fost aleasa automat de AI */
    @Column(nullable = false)
    private boolean aiCategorized;

    /** Daca tranzactia a fost generata dintr-o plata recurenta */
    @ManyToOne
    @JoinColumn(name = "recurring_payment_id")
    private RecurringPayment recurringPayment;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    /** Efectul tranzactiei asupra soldului contului: +amount pentru venit, -amount pentru cheltuiala. */
    public BigDecimal signedAmount() {
        return type == TransactionType.INCOME ? amount : amount.negate();
    }
}
