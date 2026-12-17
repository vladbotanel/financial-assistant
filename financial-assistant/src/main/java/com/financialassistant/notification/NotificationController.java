package com.financialassistant.notification;

import com.financialassistant.notification.NotificationDtos.NotificationRequest;
import com.financialassistant.notification.NotificationDtos.NotificationResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService service;

    @GetMapping
    public List<NotificationResponse> list(@RequestParam Long userId,
                                           @RequestParam(defaultValue = "false") boolean unreadOnly) {
        return service.list(userId, unreadOnly);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(@RequestParam Long userId) {
        return Map.of("unread", service.unreadCount(userId));
    }

    /** Trimite manual o notificare (util pentru a demonstra WebSocket-ul la prezentare). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public NotificationResponse create(@Valid @RequestBody NotificationRequest request) {
        return service.create(request);
    }

    @PatchMapping("/{id}/read")
    public NotificationResponse markRead(@PathVariable Long id) {
        return service.markRead(id);
    }

    @PatchMapping("/read-all")
    public Map<String, Integer> markAllRead(@RequestParam Long userId) {
        return Map.of("updated", service.markAllRead(userId));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
