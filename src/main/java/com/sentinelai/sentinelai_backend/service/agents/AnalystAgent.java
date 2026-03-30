package com.sentinelai.sentinelai_backend.service.agents;

import com.sentinelai.sentinelai_backend.model.AnalystResult;
import com.sentinelai.sentinelai_backend.model.DetectiveResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.sentinelai.sentinelai_backend.repository.EventRepository;
import com.sentinelai.sentinelai_backend.model.Event;
import org.springframework.beans.factory.annotation.Autowired;
import java.util.stream.Collectors;

@Service
@Slf4j
public class AnalystAgent extends BaseAgent {

    @Autowired
    private EventRepository eventRepository;

    private static final String SYSTEM_PROMPT =
        "You are an expert data analyst and forensic investigator. " +
        "A confirmed anomaly has been detected. Your ONLY job is to find " +
        "the root cause and historical context. " +
        "Do NOT recommend actions — that is another agent's job. " +
        "Analyze carefully and return ONLY a JSON object with NO extra text: " +
        "{ " +
        "\"rootCause\": \"specific root cause explanation\", " +
        "\"historicalContext\": \"what the history shows\", " +
        "\"patternMatch\": \"does this match known fraud/attack patterns\", " +
        "\"contributingFactors\": [\"factor1\", \"factor2\"], " +
        "\"severity\": \"HIGH/MEDIUM/LOW\" " +
        "}";

    @Override
    public Map<String, Object> analyze(
            Map<String, Object> event,
            Map<String, Object> context) {

        AnalystResult result = analyzeAndReturn(event, context, null);

        Map<String, Object> resultMap = new java.util.HashMap<>();
        resultMap.put("rootCause", result.getRootCause());
        resultMap.put("historicalContext", result.getHistoricalContext());
        resultMap.put("patternMatch", result.getPatternMatch());
        resultMap.put("contributingFactors", result.getContributingFactors());
        resultMap.put("severity", result.getSeverity());
        resultMap.put("agent", result.getAgent());
        resultMap.put("eventId", result.getEventId());
        return resultMap;
    }

    /**
     * MAIN METHOD — Takes event + detective result + event history
     * Returns proper AnalystResult object
     */
    public AnalystResult analyzeAndReturn(
            Map<String, Object> event,
            Map<String, Object> context,
            DetectiveResult detectiveResult) {

        log.info("Analyst Agent analyzing event: {}", event.get("eventId"));

        String userMessage = buildAnalystPrompt(event, context, detectiveResult);
        String response = callClaudeWithRetry(SYSTEM_PROMPT, userMessage);

        if (response == null) {
            log.error("Analyst Agent got no response from Claude");
            return buildDefaultResult(event);
        }

        Map<String, Object> parsed = claudeApiService.parseJsonResponse(response);

        // Safely parse contributingFactors list
        List<String> factors = new ArrayList<>();
        Object rawFactors = parsed.get("contributingFactors");
        if (rawFactors instanceof List) {
            for (Object f : (List<?>) rawFactors) {
                factors.add(String.valueOf(f));
            }
        }

        AnalystResult result = AnalystResult.builder()
                .rootCause(String.valueOf(
                        parsed.getOrDefault("rootCause", "Unknown")))
                .historicalContext(String.valueOf(
                        parsed.getOrDefault("historicalContext", "No history")))
                .patternMatch(String.valueOf(
                        parsed.getOrDefault("patternMatch", "No pattern match")))
                .contributingFactors(factors)
                .severity(String.valueOf(
                        parsed.getOrDefault("severity", "MEDIUM")))
                .agent("ANALYST")
                .eventId(String.valueOf(event.get("eventId")))
                .build();

        log.info("Analyst result: rootCause={}, severity={}",
                result.getRootCause(), result.getSeverity());

        return result;
    }

    /**
     * Builds the prompt for Claude
     * Includes event + detective findings + user history
     */
    private String buildAnalystPrompt(
            Map<String, Object> event,
            Map<String, Object> context,
            DetectiveResult detectiveResult) {

        StringBuilder prompt = new StringBuilder();

        // Part 1 — The confirmed anomaly
        prompt.append("A confirmed anomaly has been detected. Find the root cause:\n\n");
        prompt.append(buildEventContext(event));

        // Part 2 — What the Detective found
        prompt.append("\nDETECTIVE FINDINGS:\n");
        if (detectiveResult != null) {
            prompt.append("  Anomaly Type: ")
                  .append(detectiveResult.getAnomalyType()).append("\n");
            prompt.append("  Confidence: ")
                  .append(detectiveResult.getConfidence()).append("\n");
            prompt.append("  Detective Reasoning: ")
                  .append(detectiveResult.getReasoning()).append("\n");
        } else {
            prompt.append("  Anomaly confirmed by detection system\n");
        }

        // Part 3 — User's normal behavior baseline
        prompt.append("\nUSER BASELINE (normal behavior):\n");
        if (context != null && !context.isEmpty()) {
            for (Map.Entry<String, Object> entry : context.entrySet()) {
                prompt.append("  ")
                      .append(entry.getKey())
                      .append(": ")
                      .append(entry.getValue())
                      .append("\n");
            }
        }
        // Part 4 — Real history from PostgreSQL
        String userId = String.valueOf(event.getOrDefault("userId", "unknown"));
        prompt.append("\n").append(fetchUserHistory(userId));
        prompt.append("\nFind the root cause and historical context. ");
        prompt.append("Return ONLY JSON.");
        return prompt.toString();
    }

    /**
     * Safety net if Claude fails
     */
    private AnalystResult buildDefaultResult(Map<String, Object> event) {
        return AnalystResult.builder()
                .rootCause("Could not determine — manual analysis required")
                .historicalContext("No history available")
                .patternMatch("Unknown pattern")
                .contributingFactors(List.of("analysis_failed"))
                .severity("MEDIUM")
                .agent("ANALYST")
                .eventId(String.valueOf(event.get("eventId")))
                .build();
    }

    /**
 * Fetches last 10 events for this user from PostgreSQL
 * Gives Claude real historical context
 */
    private String fetchUserHistory(String userId) {
        try {
            List<Event> recentEvents = eventRepository
                    .findTop10ByUserIdOrderByCreatedAtDesc(userId);

            if (recentEvents == null || recentEvents.isEmpty()) {
                return "No previous events found for this user";
            }

            StringBuilder history = new StringBuilder();
            history.append("LAST ").append(recentEvents.size())
                .append(" EVENTS FOR THIS USER:\n");

            for (Event event : recentEvents) {
                history.append("  - Type: ").append(event.getEventType())
                    .append(", Status: ").append(event.getStatus())
                    .append(", Score: ").append(event.getAnomalyScore())
                    .append("\n");
            }
            return history.toString();

        } catch (Exception e) {
            return "Could not fetch history: " + e.getMessage();
        }
    }
}