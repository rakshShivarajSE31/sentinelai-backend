package com.sentinelai.sentinelai_backend.service.agents;

import com.sentinelai.sentinelai_backend.service.ClaudeApiService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;

@Slf4j
public abstract class BaseAgent {

    // Every agent gets the Claude telephone automatically
    @Autowired
    protected ClaudeApiService claudeApiService;

    /**
     * ABSTRACT METHOD — Every agent MUST implement this
     * Each agent does something different with the event
     *
     * event   = the suspicious event data
     * context = extra information (baseline, previous agent outputs)
     * Returns = the agent's analysis as a Map
     */
    public abstract Map<String, Object> analyze(
            Map<String, Object> event,
            Map<String, Object> context
    );

    /**
     * RETRY FUNCTION — Calls Claude up to 3 times if it fails
     *
     * Why? Claude API sometimes has temporary hiccups.
     * Instead of failing immediately, we try 3 times.
     */
    protected String callClaudeWithRetry(
            String systemPrompt,
            String userMessage
    ) {
        int maxRetries = 3;

        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            try {
                log.info("Calling Claude — attempt {}/{}", attempt, maxRetries);

                String response = claudeApiService.callClaude(
                        systemPrompt,
                        userMessage
                );

                if (response != null && !response.isEmpty()) {
                    log.info("Claude responded on attempt {}", attempt);
                    return response;
                }

                // Wait 2 seconds before retrying
                if (attempt < maxRetries) {
                    log.warn("Claude returned empty — retrying in 2s...");
                    Thread.sleep(2000);
                }

            } catch (Exception e) {
                log.error("Claude call failed on attempt {}: {}",
                        attempt, e.getMessage());

                if (attempt < maxRetries) {
                    try {
                        Thread.sleep(2000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        }

        log.error("All {} Claude attempts failed", maxRetries);
        return null;
    }

    /**
     * HELPER — Converts raw event data into readable text for Claude
     *
     * Raw event looks like:
     * {userId=user_42, amount=99999, location=Unknown, ...}
     *
     * This converts it to:
     * "userId: user_42 | amount: 99999 | location: Unknown | ..."
     *
     * Claude understands plain text much better than raw Java Maps
     */
    protected String buildEventContext(Map<String, Object> event) {
        if (event == null) return "No event data available";

        StringBuilder sb = new StringBuilder();
        sb.append("EVENT DETAILS:\n");

        for (Map.Entry<String, Object> entry : event.entrySet()) {
            sb.append("  ")
              .append(entry.getKey())
              .append(": ")
              .append(entry.getValue())
              .append("\n");
        }

        return sb.toString();
    }

    /**
     * HELPER — Gets agent's name for logging
     * Each agent overrides this to return their own name
     */
    protected String getAgentName() {
        return this.getClass().getSimpleName();
    }
}