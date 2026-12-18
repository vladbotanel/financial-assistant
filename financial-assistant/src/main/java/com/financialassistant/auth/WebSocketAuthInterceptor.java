package com.financialassistant.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Securitatea WebSocket-ului: la CONNECT clientul trimite headerul "Authorization: Bearer token",
 * iar la SUBSCRIBE se poate abona doar la /topic/users/{idul lui}/... (adminul la oricare).
 */
@Component
@RequiredArgsConstructor
public class WebSocketAuthInterceptor implements ChannelInterceptor {
    private static final Pattern USER_TOPIC = Pattern.compile("^/topic/users/(\\d+)/.*");

    private final AuthService authService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) return message;

        if (accessor.getCommand() == StompCommand.CONNECT) {
            CurrentUser user = authService.resolve(AuthService.bearer(accessor.getFirstNativeHeader("Authorization")));
            if (user == null) throw new MessageDeliveryException("Trebuie sa te autentifici");
            accessor.setUser(user);
        } else if (accessor.getCommand() == StompCommand.SUBSCRIBE || accessor.getCommand() == StompCommand.SEND) {
            if (!(accessor.getUser() instanceof CurrentUser user)) throw new MessageDeliveryException("Trebuie sa te autentifici");
            String destination = accessor.getDestination() == null ? "" : accessor.getDestination();
            Matcher m = USER_TOPIC.matcher(destination);
            boolean own = m.matches() && Long.parseLong(m.group(1)) == user.id();
            if (!own && !user.isAdmin()) throw new MessageDeliveryException("Nu ai acces la " + destination);
        }
        return message;
    }
}
