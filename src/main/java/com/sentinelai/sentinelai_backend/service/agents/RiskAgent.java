package com.sentinelai.sentinelai_backend.service.agents;

import com.sentinelai.sentinelai_backend.model.AnalystResult;
import com.sentinelai.sentinelai_backend.model.DetectiveResult;
import com.sentinelai.sentinelai_backend.model.RiskResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
public class RiskAgent extends BaseAgent {

    private static final String SYSTEM_PROMPT =
        "You are an expert business risk assessor and financial crime analyst. " +
        "A confirmed anomaly has been investigated. Your ONLY job is to assess " +
        "the business risk and impact. " +
        "Do NOT recommend actions — that is another agent's job. " +
        "Analyze carefully and return ONLY a JSON object with NO extra text: " +
        "{ " +
        "\"severity\": \"HIGH/MEDIUM/LOW\", " +
        "\"riskScore\": 0-100, " +
        "\"businessImpact\": \"specific impact description\", " +
        "\"urgency\": \"IMMEDIATE/URGENT/MONITOR\" " +
        "}";

    @Override
    public Map<String, Object> analyze(
            Map<String, Object> event,
            Map<String, Object> context) {

        RiskResult result = analyzeAndReturn(event, context, null, null);

        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("severity", result.getSeverity());
        resultMap.put("riskScore", result.getRiskScore());
        resultMap.put("businessImpact", result.getBusinessImpact());
        resultMap.put("urgency", result.getUrgency());
        resultMap.put("agent", result.getAgent());
        resultMap.put("eventId", result.getEventId());
        return resultMap;
    }

    /**
     * MAIN METHOD — Takes all previous agent outputs
     * Returns proper RiskResult object
     */
    public RiskResult analyzeAndReturn(
            Map<String, Object> event,
            Map<String, Object> context,
            DetectiveResult detectiveResult,
            AnalystResult analystResult) {

        log.info("Risk Agent analyzing event: {}", event.get("eventId"));

        String userMessage = buildRiskPrompt(
                event, context, detectiveResult, analystResult);
        String response = callClaudeWithRetry(SYSTEM_PROMPT, userMessage);

        if (response == null) {
            log.error("Risk Agent got no response from Claude");
            return buildDefaultResult(event);
        }

        Map<String, Object> parsed = claudeApiService.parseJsonResponse(response);

        RiskResult result = RiskResult.builder()
                .severity(String.valueOf(
                        parsed.getOrDefault("severity", "MEDIUM")))
                .riskScore(parseInteger(parsed.get("riskScore")))
                .businessImpact(String.valueOf(
                        parsed.getOrDefault("businessImpact", "Unknown impact")))
                .urgency(String.valueOf(
                        parsed.getOrDefault("urgency", "URGENT")))
                .agent("RISK")
                .eventId(String.valueOf(event.get("eventId")))
                .build();

        log.info("Risk result: severity={}, riskScore={}, urgency={}",
                result.getSeverity(),
                result.getRiskScore(),
                result.getUrgency());

        return result;
    }

    /**
     * Builds prompt combining all previous agent findings
     */
    private String buildRiskPrompt(
            Map<String, Object> event,
            Map<String, Object> context,
            DetectiveResult detectiveResult,
            AnalystResult analystResult) {

        StringBuilder prompt = new StringBuilder();
        prompt.append("Assess the business risk of this confirmed anomaly:\n\n");
        prompt.append(buildEventContext(event));

        // Detective findings
        prompt.append("\nDETECTIVE FINDINGS:\n");
        if (detectiveResult != null) {
            prompt.append("  Confirmed: ").append(detectiveResult.isConfirmed()).append("\n");
            prompt.append("  Confidence: ").append(detectiveResult.getConfidence()).append("\n");
            prompt.append("  Anomaly Type: ").append(detectiveResult.getAnomalyType()).append("\n");
            prompt.append("  Reasoning: ").append(detectiveResult.getReasoning()).append("\n");
        }

        // Analyst findings
        prompt.append("\nANALYST FINDINGS:\n");
        if (analystResult != null) {
            prompt.append("  Root Cause: ").append(analystResult.getRootCause()).append("\n");
            prompt.append("  Pattern Match: ").append(analystResult.getPatternMatch()).append("\n");
            prompt.append("  Severity: ").append(analystResult.getSeverity()).append("\n");
            prompt.append("  Contributing Factors: ")
                  .append(analystResult.getContributingFactors()).append("\n");
        }

        prompt.append("\nWhat is the business risk and impact? ");
        prompt.append("Return ONLY JSON.");
        return prompt.toString();
    }

    /**
     * Safety net if Claude fails
     */
    private RiskResult buildDefaultResult(Map<String, Object> event) {
        return RiskResult.builder()
                .severity("HIGH")
                .riskScore(75)
                .businessImpact("Could not assess — treat as high risk")
                .urgency("IMMEDIATE")
                .agent("RISK")
                .eventId(String.valueOf(event.get("eventId")))
                .build();
    }

    private Integer parseInteger(Object value) {
        if (value instanceof Integer) return (Integer) value;
        if (value instanceof Number) return ((Number) value).intValue();
        try { return Integer.parseInt(String.valueOf(value)); }
        catch (Exception e) { return 75; }
    }
}