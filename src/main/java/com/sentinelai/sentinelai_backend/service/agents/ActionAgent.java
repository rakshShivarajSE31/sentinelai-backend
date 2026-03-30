package com.sentinelai.sentinelai_backend.service.agents;

import com.sentinelai.sentinelai_backend.model.ActionResult;
import com.sentinelai.sentinelai_backend.model.AnalystResult;
import com.sentinelai.sentinelai_backend.model.DetectiveResult;
import com.sentinelai.sentinelai_backend.model.RiskResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class ActionAgent extends BaseAgent {

    private static final String SYSTEM_PROMPT =
        "You are an expert incident response specialist and security operations analyst. " +
        "You have received full analysis from Detective, Analyst, and Risk agents. " +
        "Your ONLY job is to recommend specific, concrete, immediate actions. " +
        "Be very specific — name exact systems, teams, and steps. " +
        "Return ONLY a JSON object with NO extra text: " +
        "{ " +
        "\"immediateAction\": \"single most important action right now\", " +
        "\"notifyList\": [\"person/team 1\", \"person/team 2\"], " +
        "\"escalate\": true/false, " +
        "\"timeframe\": \"how long to resolve\", " +
        "\"preventionSteps\": [\"step 1\", \"step 2\"] " +
        "}";

    @Override
    public Map<String, Object> analyze(
            Map<String, Object> event,
            Map<String, Object> context) {

        ActionResult result = analyzeAndReturn(
                event, context, null, null, null);

        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("immediateAction", result.getImmediateAction());
        resultMap.put("notifyList", result.getNotifyList());
        resultMap.put("escalate", result.isEscalate());
        resultMap.put("timeframe", result.getTimeframe());
        resultMap.put("preventionSteps", result.getPreventionSteps());
        resultMap.put("agent", result.getAgent());
        resultMap.put("eventId", result.getEventId());
        return resultMap;
    }

    /**
     * MAIN METHOD — Takes ALL previous agent outputs
     * Returns proper ActionResult object
     */
    public ActionResult analyzeAndReturn(
            Map<String, Object> event,
            Map<String, Object> context,
            DetectiveResult detectiveResult,
            AnalystResult analystResult,
            RiskResult riskResult) {

        log.info("Action Agent analyzing event: {}", event.get("eventId"));

        String userMessage = buildActionPrompt(
                event, context, detectiveResult, analystResult, riskResult);
        String response = callClaudeWithRetry(SYSTEM_PROMPT, userMessage);

        if (response == null) {
            log.error("Action Agent got no response from Claude");
            return buildDefaultResult(event);
        }

        Map<String, Object> parsed = claudeApiService.parseJsonResponse(response);

        // Safely parse lists
        List<String> notifyList = parseStringList(parsed.get("notifyList"));
        List<String> preventionSteps = parseStringList(
                parsed.get("preventionSteps"));

        ActionResult result = ActionResult.builder()
                .immediateAction(String.valueOf(
                        parsed.getOrDefault("immediateAction",
                                "Escalate to security team")))
                .notifyList(notifyList)
                .escalate(parseBoolean(parsed.get("escalate")))
                .timeframe(String.valueOf(
                        parsed.getOrDefault("timeframe", "Immediate")))
                .preventionSteps(preventionSteps)
                .agent("ACTION")
                .eventId(String.valueOf(event.get("eventId")))
                .build();

        log.info("Action result: immediateAction={}, escalate={}",
                result.getImmediateAction(),
                result.isEscalate());

        return result;
    }

    /**
     * Builds prompt combining ALL 3 previous agent findings
     */
    private String buildActionPrompt(
            Map<String, Object> event,
            Map<String, Object> context,
            DetectiveResult detectiveResult,
            AnalystResult analystResult,
            RiskResult riskResult) {

        StringBuilder prompt = new StringBuilder();
        prompt.append("Recommend immediate actions for this confirmed anomaly:\n\n");
        prompt.append(buildEventContext(event));

        // Detective findings
        prompt.append("\nDETECTIVE FINDINGS:\n");
        if (detectiveResult != null) {
            prompt.append("  Anomaly Type: ")
                  .append(detectiveResult.getAnomalyType()).append("\n");
            prompt.append("  Confidence: ")
                  .append(detectiveResult.getConfidence()).append("\n");
            prompt.append("  Reasoning: ")
                  .append(detectiveResult.getReasoning()).append("\n");
        }

        // Analyst findings
        prompt.append("\nANALYST FINDINGS:\n");
        if (analystResult != null) {
            prompt.append("  Root Cause: ")
                  .append(analystResult.getRootCause()).append("\n");
            prompt.append("  Pattern: ")
                  .append(analystResult.getPatternMatch()).append("\n");
            prompt.append("  Contributing Factors: ")
                  .append(analystResult.getContributingFactors()).append("\n");
        }

        // Risk findings
        prompt.append("\nRISK ASSESSMENT:\n");
        if (riskResult != null) {
            prompt.append("  Severity: ")
                  .append(riskResult.getSeverity()).append("\n");
            prompt.append("  Risk Score: ")
                  .append(riskResult.getRiskScore()).append("\n");
            prompt.append("  Business Impact: ")
                  .append(riskResult.getBusinessImpact()).append("\n");
            prompt.append("  Urgency: ")
                  .append(riskResult.getUrgency()).append("\n");
        }

        prompt.append("\nWhat specific actions should be taken immediately? ");
        prompt.append("Return ONLY JSON.");
        return prompt.toString();
    }

    /**
     * Safety net if Claude fails
     */
    private ActionResult buildDefaultResult(Map<String, Object> event) {
        return ActionResult.builder()
                .immediateAction("Escalate to security team immediately")
                .notifyList(List.of("Security Team", "Management"))
                .escalate(true)
                .timeframe("Immediate — within 15 minutes")
                .preventionSteps(List.of(
                        "Review account activity",
                        "Enable additional authentication"))
                .agent("ACTION")
                .eventId(String.valueOf(event.get("eventId")))
                .build();
    }

    // ── Helper parsers ───────────────────────────────────────────────
    private List<String> parseStringList(Object value) {
        List<String> result = new ArrayList<>();
        if (value instanceof List) {
            for (Object item : (List<?>) value) {
                result.add(String.valueOf(item));
            }
        }
        return result;
    }

    private boolean parseBoolean(Object value) {
        if (value instanceof Boolean) return (Boolean) value;
        return "true".equalsIgnoreCase(String.valueOf(value));
    }
}