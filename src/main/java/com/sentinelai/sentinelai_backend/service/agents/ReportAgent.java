package com.sentinelai.sentinelai_backend.service.agents;

import com.sentinelai.sentinelai_backend.model.ActionResult;
import com.sentinelai.sentinelai_backend.model.AnalystResult;
import com.sentinelai.sentinelai_backend.model.DetectiveResult;
import com.sentinelai.sentinelai_backend.model.RiskResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@Slf4j
public class ReportAgent extends BaseAgent {

    private static final String SYSTEM_PROMPT =
        "You are an expert technical writer and incident report specialist. " +
        "You have received complete analysis from 4 specialized AI agents. " +
        "Your job is to write a clear, professional incident report for management. " +
        "Use plain English — no technical jargon. " +
        "Structure your report with these sections: " +
        "1. INCIDENT SUMMARY (2-3 sentences) " +
        "2. WHAT HAPPENED (details of the anomaly) " +
        "3. ROOT CAUSE (why it happened) " +
        "4. BUSINESS IMPACT (financial and operational impact) " +
        "5. IMMEDIATE ACTIONS REQUIRED (what to do right now) " +
        "6. PREVENTION RECOMMENDATIONS (how to stop this happening again) " +
        "Write in plain English. Be specific. Be concise.";

    @Override
    public Map<String, Object> analyze(
            Map<String, Object> event,
            Map<String, Object> context) {
        String report = generateReport(event, null, null, null, null);
        return Map.of("report", report, "agent", "REPORTER");
    }

    /**
     * MAIN METHOD — Takes ALL 4 agent outputs
     * Returns plain English incident report as String
     */
    public String generateReport(
            Map<String, Object> event,
            DetectiveResult detectiveResult,
            AnalystResult analystResult,
            RiskResult riskResult,
            ActionResult actionResult) {

        log.info("Reporter Agent generating report for: {}",
                event.get("eventId"));

        String userMessage = buildReportPrompt(
                event, detectiveResult, analystResult,
                riskResult, actionResult);

        String response = callClaudeWithRetry(SYSTEM_PROMPT, userMessage);

        if (response == null) {
            log.error("Reporter Agent got no response from Claude");
            return buildDefaultReport(event);
        }

        log.info("Reporter Agent generated report successfully");
        return response;
    }

    /**
     * Builds prompt with ALL 4 agent findings
     */
    private String buildReportPrompt(
            Map<String, Object> event,
            DetectiveResult detectiveResult,
            AnalystResult analystResult,
            RiskResult riskResult,
            ActionResult actionResult) {

        StringBuilder prompt = new StringBuilder();
        prompt.append("Write a complete incident report using all findings below:\n\n");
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
            prompt.append("  Historical Context: ")
                  .append(analystResult.getHistoricalContext()).append("\n");
            prompt.append("  Pattern Match: ").append(analystResult.getPatternMatch()).append("\n");
            prompt.append("  Contributing Factors: ")
                  .append(analystResult.getContributingFactors()).append("\n");
        }

        // Risk findings
        prompt.append("\nRISK ASSESSMENT:\n");
        if (riskResult != null) {
            prompt.append("  Severity: ").append(riskResult.getSeverity()).append("\n");
            prompt.append("  Risk Score: ").append(riskResult.getRiskScore()).append("\n");
            prompt.append("  Business Impact: ")
                  .append(riskResult.getBusinessImpact()).append("\n");
            prompt.append("  Urgency: ").append(riskResult.getUrgency()).append("\n");
        }

        // Action findings
        prompt.append("\nACTION RECOMMENDATIONS:\n");
        if (actionResult != null) {
            prompt.append("  Immediate Action: ")
                  .append(actionResult.getImmediateAction()).append("\n");
            prompt.append("  Notify: ").append(actionResult.getNotifyList()).append("\n");
            prompt.append("  Escalate: ").append(actionResult.isEscalate()).append("\n");
            prompt.append("  Timeframe: ").append(actionResult.getTimeframe()).append("\n");
            prompt.append("  Prevention: ")
                  .append(actionResult.getPreventionSteps()).append("\n");
        }

        prompt.append("\nWrite the complete incident report now.");
        return prompt.toString();
    }

    /**
     * Safety net if Claude fails
     */
    private String buildDefaultReport(Map<String, Object> event) {
        return "INCIDENT REPORT\n\n" +
               "Event ID: " + event.get("eventId") + "\n" +
               "Status: Anomaly detected — automated report generation failed.\n" +
               "Action Required: Manual investigation needed immediately.\n";
    }
}