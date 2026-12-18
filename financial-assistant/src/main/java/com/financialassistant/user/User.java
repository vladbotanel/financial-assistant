package com.financialassistant.user;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String fullName;

    @Column(nullable = false, unique = true)
    private String email;

    /** Moneda preferata, ex: RON, EUR */
    @Column(nullable = false, length = 3)
    private String currency;

    /** Parola criptata cu BCrypt (niciodata in clar). */
    @Column(length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.ColumnDefault("'USER'")
    @Column(nullable = false, length = 10)
    private Role role = Role.USER;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;
}
