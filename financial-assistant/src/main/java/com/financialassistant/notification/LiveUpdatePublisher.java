package com.financialassistant.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;

/**
 * Trimite mesaje in timp real prin WebSocket (STOMP) catre clientii abonati.
 * Daca suntem intr-o tranzactie de baza de date, mesajul pleaca DOAR dupa commit,
 * ca un client care primeste evenimentul si re-citeste datele sa vada deja modificarea.
 */
@Component
@RequiredArgsConstructor
public class LiveUpdatePublisher {

    public record LiveEvent(String event, Object payload, LocalDateTime timestamp) {
    }

    private final SimpMessagingTemplate messaging;

    public static String notificationsTopic(Long userId) {
        return "/topic/users/" + userId + "/notifications";
    }

    public static String updatesTopic(Long userId) {
        return "/topic/users/" + userId + "/updates";
    }

    public void sendNotification(Long userId, Object notification) {
        send(notificationsTopic(userId), notification);
    }

    /** Ex: event = "TRANSACTION_CREATED", payload = tranzactia creata. */
    public void sendUpdate(Long userId, String event, Object payload) {
        send(updatesTopic(userId), new LiveEvent(event, payload, LocalDateTime.now()));
    }

    private void send(String destination, Object payload) {
        Runnable action = () -> messaging.convertAndSend(destination, payload);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
