package com.fitness.aiservice.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.Map;

@Service
@Slf4j
public class GeminiService {

    private final WebClient webClient;

    @Value("${gemini.api.url}")
    private String geminiApiUrl;

    @Value("${gemini.api.key}")
    private String geminiApiKey;

    public GeminiService(WebClient.Builder webClientBuilder) {
        this.webClient=webClientBuilder.build();
    }

    public String getAnswer(String question){
        if (geminiApiUrl == null || geminiApiUrl.isBlank() || geminiApiKey == null || geminiApiKey.isBlank()) {
            throw new IllegalStateException("Gemini API configuration is missing. Set GEMINI_API_URL and GEMINI_API_KEY.");
        }

        Map<String,Object> requestBody= Map.of(
                   "contents", new Object[]{
                           Map.of("parts", new Object[]{
                                   Map.of("text", question)
                           })
                }
        );

        String requestUrl = geminiApiUrl + geminiApiKey;
        log.info("Calling Gemini API for recommendation generation");

        String response = webClient.post()
                .uri(requestUrl)
                .header("Content-Type", "application/json")
                .bodyValue(requestBody)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(20))
                .block();

        if (response == null || response.isBlank()) {
            throw new IllegalStateException("Gemini API returned an empty response.");
        }

        return response;
    }

}
