package com.financialassistant.notification;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class NotificationDtos {
    private NotificationDtos() {
    }

    public record NotificationRequest(@NotNull Long userId, @NotBlank @Size(max = 255, message = "maxim 255 de caractere") String title,
                                      @Size(max = 1000, message = "maxim 1000 de caractere") String message) {
    }

    public record NotificationResponse(Long id, Long userId, NotificationType type, String title, String message,
                                       boolean read, LocalDateTime createdAt) {
        public static NotificationResponse from(Notification n) {
            return new NotificationResponse(n.getId(), n.getUser().getId(), n.getType(), n.getTitle(), n.getMessage(),
                    n.isRead(), n.getCreatedAt());
        }
    }
}
