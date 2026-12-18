package com.financialassistant.auth;

import com.financialassistant.user.UserDtos.UserResponse;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 255, message = "maxim 255 de caractere") String fullName,
            @NotBlank @Email @Size(max = 255, message = "maxim 255 de caractere") String email,
            @NotBlank @Size(min = 6, max = 100, message = "parola trebuie sa aiba intre 6 si 100 de caractere") String password,
            @Pattern(regexp = "[A-Z]{3}", message = "moneda trebuie sa fie un cod de 3 litere, ex: RON") String currency) {
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    /** Raspunsul la login / inregistrare: tokenul de trimis la fiecare cerere + datele utilizatorului. */
    public record AuthResponse(String token, UserResponse user) {
    }
}
