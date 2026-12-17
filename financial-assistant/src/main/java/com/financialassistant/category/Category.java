package com.financialassistant.category;

import com.financialassistant.transaction.TransactionType;
import com.financialassistant.user.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "categories")
@Getter
@Setter
@NoArgsConstructor
public class Category {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    /** O categorie e fie de venit, fie de cheltuiala */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    /** Culoare hex folosita in grafice, ex: #4CAF50 */
    @Column(length = 7)
    private String color;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    public Category(String name, TransactionType type, String color, User user) {
        this.name = name;
        this.type = type;
        this.color = color;
        this.user = user;
    }
}
