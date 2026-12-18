package com.financialassistant.config;

import com.financialassistant.auth.WebSocketAuthInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * Mecanismul de "server activ": clientii (web + mobil) se conecteaza prin STOMP peste WebSocket la
 * ws://host:8083/ws si se aboneaza la:
 * <ul>
 *   <li>/topic/users/{userId}/notifications - alerte (buget depasit, plata scadenta, obiectiv atins)</li>
 *   <li>/topic/users/{userId}/updates - evenimente de date (tranzactie adaugata, sold modificat) ca
 *       dashboard-ul sa se reimprospateze singur</li>
 * </ul>
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    private final WebSocketAuthInterceptor authInterceptor;

    /** La conectare se cere tokenul de login; fiecare se poate abona doar la topic-urile lui. */
    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns("*");
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }
}
