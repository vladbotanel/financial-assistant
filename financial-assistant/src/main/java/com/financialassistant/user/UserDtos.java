package com.financialassistant.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class UserDtos {
    private UserDtos() {
    }

    public record UserRequest(
            @NotBlank @Size(max = 255, message = "maxim 255 de caractere") String fullName,
            @NotBlank @Email @Size(max = 255, message = "maxim 255 de caractere") String email,
            @Pattern(regexp = "[A-Z]{3}", message = "moneda trebuie sa fie un cod de 3 litere, ex: RON") String currency,
            /** optionala: daca lipseste la editare, parola ramane aceeasi */
            @Size(min = 6, max = 100, message = "parola trebuie sa aiba intre 6 si 100 de caractere") String password,
            /** optional: doar administratorul poate schimba rolul */
            Role role) {
        public UserRequest(String fullName, String email, String currency) {
            this(fullName, email, currency, null, null);
        }
    }

    public record UserResponse(Long id, String fullName, String email, String currency, Role role,
                               LocalDateTime createdAt) {
        public static UserResponse from(User u) {
            return new UserResponse(u.getId(), u.getFullName(), u.getEmail(), u.getCurrency(), u.getRole(),
                    u.getCreatedAt());
        }
    }
}
