package com.financialassistant.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.financialassistant.common.BusinessException;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Client HTTP pentru modelul AI rulat local cu Ollama (POST /api/chat). */
@Component
public class OllamaClient {

    public record Message(String role, String content) {
        public static Message system(String c) { return new Message("system", c); }
        public static Message user(String c) { return new Message("user", c); }
    }

    public record ChatResult(String content, int promptTokens, int responseTokens) {
        public int totalTokens() { return promptTokens + responseTokens; }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record OllamaChatResponse(Message message,
                              @JsonProperty("prompt_eval_count") Integer promptEvalCount,
                              @JsonProperty("eval_count") Integer evalCount) {
    }

    private final RestClient client;
    @Getter
    private final String model;
    @Getter
    private final int contextSize;

    public OllamaClient(@Value("${ollama.url}") String url,
                        @Value("${ollama.model}") String model,
                        @Value("${ollama.context-size}") int contextSize,
                        @Value("${ollama.timeout-seconds:120}") int timeoutSeconds) {
        this.model = model;
        this.contextSize = contextSize;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(timeoutSeconds));
        this.client = RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    public ChatResult chat(List<Message> messages, double temperature) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        body.put("stream", false);
        body.put("options", Map.of("num_ctx", contextSize, "temperature", temperature));
        try {
            OllamaChatResponse response = client.post()
                    .uri("/api/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(OllamaChatResponse.class);
            if (response == null || response.message() == null) {
                throw new BusinessException(HttpStatus.BAD_GATEWAY, "Raspuns gol de la modelul AI");
            }
            return new ChatResult(response.message().content().trim(),
                    response.promptEvalCount() == null ? 0 : response.promptEvalCount(),
                    response.evalCount() == null ? 0 : response.evalCount());
        } catch (RestClientException e) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Serviciul AI (Ollama) nu raspunde. Verifica daca Ollama ruleaza si modelul '" + model
                            + "' este descarcat. Detalii: " + e.getMessage());
        }
    }

    public boolean isAvailable() {
        try {
            client.get().uri("/api/version").retrieve().toBodilessEntity();
            return true;
        } catch (RestClientException e) {
            return false;
        }
    }
}
