package com.financialassistant.category;

import com.financialassistant.transaction.TransactionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class CategoryDtos {
    private CategoryDtos() {
    }

    public record CategoryRequest(
            @NotNull Long userId,
            @NotBlank @Size(max = 100, message = "maxim 100 de caractere") String name,
            @NotNull TransactionType type,
            @Pattern(regexp = "#[0-9A-Fa-f]{6}", message = "culoarea trebuie sa fie de forma #RRGGBB") String color) {
    }

    public record CategoryResponse(Long id, Long userId, String name, TransactionType type, String color) {
        public static CategoryResponse from(Category c) {
            return new CategoryResponse(c.getId(), c.getUser().getId(), c.getName(), c.getType(), c.getColor());
        }
    }
}
