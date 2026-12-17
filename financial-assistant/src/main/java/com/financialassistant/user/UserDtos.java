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
            @Pattern(regexp = "[A-Z]{3}", message = "moneda trebuie sa fie un cod de 3 litere, ex: RON") String currency) {
    }

    public record UserResponse(Long id, String fullName, String email, String currency, LocalDateTime createdAt) {
        public static UserResponse from(User u) {
            return new UserResponse(u.getId(), u.getFullName(), u.getEmail(), u.getCurrency(), u.getCreatedAt());
        }
    }
}
