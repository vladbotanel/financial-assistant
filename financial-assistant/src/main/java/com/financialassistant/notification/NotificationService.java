package com.financialassistant.notification;

import com.financialassistant.common.NotFoundException;
import com.financialassistant.notification.NotificationDtos.NotificationResponse;
import com.financialassistant.user.User;
import com.financialassistant.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationRepository notifications;
    private final UserService userService;
    private final LiveUpdatePublisher live;

    /** Salveaza notificarea si o trimite imediat prin WebSocket clientilor conectati. */
    @Transactional
    public NotificationResponse notify(User user, NotificationType type, String title, String message) {
        Notification n = new Notification();
        n.setUser(user);
        n.setType(type);
        n.setTitle(title);
        n.setMessage(message);
        n.setCreatedAt(LocalDateTime.now());
        NotificationResponse dto = NotificationResponse.from(notifications.save(n));
        live.sendNotification(user.getId(), dto);
        return dto;
    }

    @Transactional
    public NotificationResponse create(NotificationDtos.NotificationRequest request) {
        User user = userService.getEntity(request.userId());
        return notify(user, NotificationType.INFO, request.title(), request.message());
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> list(Long userId, boolean unreadOnly) {
        userService.getEntity(userId);
        List<Notification> result = unreadOnly
                ? notifications.findByUserIdAndReadFalseOrderByCreatedAtDescIdDesc(userId)
                : notifications.findByUserIdOrderByCreatedAtDescIdDesc(userId);
        return result.stream().map(NotificationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        userService.getEntity(userId);
        return notifications.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public NotificationResponse markRead(Long id) {
        Notification n = notifications.findById(id).orElseThrow(() -> new NotFoundException("Notificarea", id));
        n.setRead(true);
        return NotificationResponse.from(n);
    }

    @Transactional
    public int markAllRead(Long userId) {
        userService.getEntity(userId);
        return notifications.markAllRead(userId);
    }

    @Transactional
    public void delete(Long id) {
        if (!notifications.existsById(id)) throw new NotFoundException("Notificarea", id);
        notifications.deleteById(id);
    }
}
