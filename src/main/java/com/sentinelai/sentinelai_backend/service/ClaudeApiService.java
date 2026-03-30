package com.sentinelai.sentinelai_backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class ClaudeApiService {

    // Reads your API key from application.properties
    @Value("${claude.api.key}")
    private String apiKey;

    // The Claude model we're using
    private static final String CLAUDE_MODEL = "claude-sonnet-4-20250514";

    // Claude's API endpoint URL
    private static final String CLAUDE_API_URL = "https://api.anthropic.com/v1/messages";

    // OkHttp client — our "telephone" to call Claude
    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .connectTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(120, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .build();

    // Jackson — converts Java objects to JSON and back
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * THE MAIN FUNCTION — Every agent uses this to talk to Claude
     *
     * systemPrompt = who Claude should be ("You are a detective...")
     * userMessage  = what to ask Claude ("Is this event suspicious?")
     * Returns      = Claude's answer as a String
     */
    public String callClaude(String systemPrompt, String userMessage) {
        try {
            log.info("Calling Claude API...");

            // Step 1 — Build the request body (the "letter")
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", CLAUDE_MODEL);
            requestBody.put("max_tokens", 1000);
            requestBody.put("system", systemPrompt);
            requestBody.put("messages", List.of(
                    Map.of("role", "user", "content", userMessage)
            ));

            // Step 2 — Convert to JSON string
            String jsonBody = objectMapper.writeValueAsString(requestBody);

            // Step 3 — Build the HTTP request with all required headers
            Request request = new Request.Builder()
                    .url(CLAUDE_API_URL)
                    .post(RequestBody.create(jsonBody,
                            MediaType.parse("application/json")))
                    .addHeader("x-api-key", apiKey)
                    .addHeader("anthropic-version", "2023-06-01")
                    .addHeader("content-type", "application/json")
                    .build();

            // Step 4 — Send the request and wait for response
            try (Response response = httpClient.newCall(request).execute()) {

                if (!response.isSuccessful()) {
                    log.error("Claude API error: {}", response.code());
                    return null;
                }

                // Step 5 — Read the response body
                String responseBody = response.body().string();

                // Step 6 — Extract just the text from Claude's response
                Map<String, Object> parsed = objectMapper
                        .readValue(responseBody, Map.class);

                List<Map<String, Object>> content =
                        (List<Map<String, Object>>) parsed.get("content");

                String claudeText = (String) content.get(0).get("text");
                log.info("Claude responded successfully");
                return claudeText;
            }

        } catch (Exception e) {
            log.error("Error calling Claude API: {}", e.getMessage());
            return null;
        }
    }

    /**
     * HELPER FUNCTION — Parses Claude's JSON response into a Java Map
     *
     * Claude returns text like: { "confirmed": true, "confidence": 0.95 }
     * This function converts that text into a Java Map we can use
     */
    public Map<String, Object> parseJsonResponse(String response) {
        if (response == null) return new HashMap<>();

        try {
            // Try to parse directly first
            return objectMapper.readValue(response, Map.class);
        } catch (Exception e) {
            // If direct parse fails, try to extract JSON from the text
            try {
                String extracted = extractJsonFromText(response);
                if (extracted != null) {
                    return objectMapper.readValue(extracted, Map.class);
                }
            } catch (Exception ex) {
                log.error("Could not parse JSON response: {}", response);
            }
            return new HashMap<>();
        }
    }

    /**
     * HELPER FUNCTION — Finds JSON inside a longer text response
     *
     * Sometimes Claude writes:
     * "Here is the analysis: { "confirmed": true } Hope this helps!"
     *
     * This function finds the { ... } part and returns just that
     */
    private String extractJsonFromText(String text) {
        if (text == null) return null;

        // Find the first { and last } — that's our JSON
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');

        if (start != -1 && end != -1 && end > start) {
            return text.substring(start, end + 1);
        }
        return null;
    }
}