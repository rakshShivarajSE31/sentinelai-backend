package com.sentinelai.sentinelai_backend.service.agents;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sentinelai.sentinelai_backend.model.DetectiveResult;

import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
public class DetectiveAgent extends BaseAgent {

    private static final String SYSTEM_PROMPT =
        "You are an expert fraud detection specialist and anomaly investigator. " +
        "Your ONLY job is to confirm or deny if a flagged event is truly anomalous. " +
        "You will be given event data and the user's normal behavior baseline. " +
        "Analyze carefully and return ONLY a JSON object with NO extra text: " +
        "{ " +
        "\"confirmed\": true/false, " +
        "\"confidence\": 0.0-1.0, " +
        "\"anomalyType\": \"type of anomaly\", " +
        "\"reasoning\": \"clear explanation\" " +
        "}";

    /**
     * Required by BaseAgent — converts DetectiveResult to Map
     */
    @Override
    public Map<String, Object> analyze(
            Map<String, Object> event,
            Map<String, Object> context) {

        DetectiveResult result = analyzeAndReturn(event, context);

        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("confirmed", result.isConfirmed());
        resultMap.put("confidence", result.getConfidence());
        resultMap.put("anomalyType", result.getAnomalyType());
        resultMap.put("reasoning", result.getReasoning());
        resultMap.put("agent", result.getAgent());
        resultMap.put("eventId", result.getEventId());
        return resultMap;
    }

    /**
     * MAIN METHOD — Returns proper DetectiveResult object
     * AgentOrchestrator uses this directly
     */
    public DetectiveResult analyzeAndReturn(
            Map<String, Object> event,
            Map<String, Object> context) {

        log.info("Detective Agent analyzing event: {}", event.get("eventId"));

        String userMessage = buildDetectivePrompt(event, context);
        String response = callClaudeWithRetry(SYSTEM_PROMPT, userMessage);

        if (response == null) {
            log.error("Detective Agent got no response from Claude");
            return buildDefaultResult(event);
        }

        Map<String, Object> parsed = claudeApiService.parseJsonResponse(response);

        DetectiveResult result = DetectiveResult.builder()
                .confirmed(parseBoolean(parsed.get("confirmed")))
                .confidence(parseDouble(parsed.get("confidence")))
                .anomalyType(String.valueOf(
                        parsed.getOrDefault("anomalyType", "UNKNOWN")))
                .reasoning(String.valueOf(
                        parsed.getOrDefault("reasoning", "No reasoning")))
                .agent("DETECTIVE")
                .eventId(String.valueOf(event.get("eventId")))
                .build();

        log.info("Detective result: confirmed={}, confidence={}",
                result.isConfirmed(), result.getConfidence());

        return result;
    }

    /**
     * Builds the prompt for Claude
     */
    private String buildDetectivePrompt(
            Map<String, Object> event,
            Map<String, Object> context) {

        StringBuilder prompt = new StringBuilder();
        prompt.append("Analyze this flagged event for anomalies:\n\n");
        prompt.append(buildEventContext(event));
        prompt.append("\nNORMAL BEHAVIOR BASELINE FOR THIS USER:\n");

        if (context != null && !context.isEmpty()) {
            for (Map.Entry<String, Object> entry : context.entrySet()) {
                prompt.append("  ")
                      .append(entry.getKey())
                      .append(": ")
                      .append(entry.getValue())
                      .append("\n");
            }
        } else {
            prompt.append("  No baseline available — new user\n");
        }

        prompt.append("\nIs this event truly anomalous or a false alarm? ");
        prompt.append("Return ONLY JSON.");
        return prompt.toString();
    }

    /**
     * Safety net — if Claude fails, flag for manual review
     */
    private DetectiveResult buildDefaultResult(Map<String, Object> event) {
        return DetectiveResult.builder()
                .confirmed(true)
                .confidence(0.5)
                .anomalyType("UNKNOWN")
                .reasoning("Could not analyze — flagged for manual review")
                .agent("DETECTIVE")
                .eventId(String.valueOf(event.get("eventId")))
                .build();
    }

    /**
     * Did Detective confirm this is a real anomaly?
     */
    public boolean isConfirmed(DetectiveResult result) {
        return result != null && result.isConfirmed();
    }

    private boolean parseBoolean(Object value) {
        if (value instanceof Boolean) return (Boolean) value;
        return "true".equalsIgnoreCase(String.valueOf(value));
    }

    private double parseDouble(Object value) {
        if (value instanceof Number) return ((Number) value).doubleValue();
        try { return Double.parseDouble(String.valueOf(value)); }
        catch (Exception e) { return 0.5; }
    }
}