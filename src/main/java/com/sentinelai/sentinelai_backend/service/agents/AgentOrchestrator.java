package com.sentinelai.sentinelai_backend.service.agents;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinelai.sentinelai_backend.model.*;
import com.sentinelai.sentinelai_backend.repository.IncidentRepository;
import com.sentinelai.sentinelai_backend.service.RedisBaselineService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;

@Service
@Slf4j
public class AgentOrchestrator {

    @Autowired
    private DetectiveAgent detectiveAgent;

    @Autowired
    private AnalystAgent analystAgent;

    @Autowired
    private RiskAgent riskAgent;

    @Autowired
    private ActionAgent actionAgent;

    @Autowired
    private ReportAgent reportAgent;

    @Autowired
    private IncidentRepository incidentRepository;

    @Autowired
    private RedisBaselineService redisBaselineService;

    // For converting objects to JSON strings for storage
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * MAIN METHOD — The Manager that coordinates all 5 agents
     *
     * Takes a suspicious event and runs it through all 5 agents
     * Returns complete Incident report saved to PostgreSQL
     *
     * 🍼 Like a manager who:
     * 1. Calls the Detective first
     * 2. If Detective says false alarm — sends everyone home
     * 3. If real — calls Analyst, Risk, Action, Reporter in sequence
     * 4. Files the complete report
     */
    public Incident processAnomaly(Map<String, Object> event) {
        String eventId = String.valueOf(event.get("eventId"));
        String userId = String.valueOf(event.get("userId"));

        log.info("AgentOrchestrator starting pipeline for event: {}", eventId);
        // Check if incident already exists for this event
        if (incidentRepository.findByEventId(eventId) != null) {
            log.info("Incident already exists for event: {} — skipping", eventId);
            return null;
        }

        try {
            // ── Step 1: Get Redis baseline for this user ──────────────
            Map<String, Object> baseline = getBaseline(userId);

            // ── Step 2: Detective Agent ───────────────────────────────
            log.info("Running Detective Agent...");
            DetectiveResult detectiveResult = detectiveAgent
                    .analyzeAndReturn(event, baseline);
            log.info("Detective confirmed={} for event={}",
                detectiveResult.isConfirmed(), eventId);

            // If Detective says false alarm — STOP HERE
            // No need to run other agents — saves API costs
            if (!detectiveResult.isConfirmed()) {
                log.info("Detective says FALSE ALARM for event: {} — stopping pipeline",
                        eventId);
                return null;
            }

            log.info("Detective CONFIRMED anomaly — continuing pipeline");

            // ── Step 3: Analyst Agent ─────────────────────────────────
            log.info("Running Analyst Agent...");
            AnalystResult analystResult = analystAgent
                    .analyzeAndReturn(event, baseline, detectiveResult);

            // ── Step 4: Risk Agent ────────────────────────────────────
            log.info("Running Risk Agent...");
            RiskResult riskResult = riskAgent
                    .analyzeAndReturn(event, baseline,
                            detectiveResult, analystResult);

            // ── Step 5: Action Agent ──────────────────────────────────
            log.info("Running Action Agent...");
            ActionResult actionResult = actionAgent
                    .analyzeAndReturn(event, baseline,
                            detectiveResult, analystResult, riskResult);

            // ── Step 6: Reporter Agent ────────────────────────────────
            log.info("Running Reporter Agent...");
            String incidentReport = reportAgent.generateReport(
                    event, detectiveResult, analystResult,
                    riskResult, actionResult);

            // ── Step 7: Save complete incident to PostgreSQL ──────────
            log.info("Saving incident to PostgreSQL...");
            Incident incident = buildIncident(
                    event, detectiveResult, analystResult,
                    riskResult, actionResult, incidentReport);

            Incident saved = incidentRepository.save(incident);
            log.info("Incident saved to PostgreSQL with ID: {}", saved.getId());

            return saved;

        } catch (Exception e) {
            log.error("AgentOrchestrator failed for event {}: {}",
                    eventId, e.getMessage());
            return null;
        }
    }

    /**
     * Gets Redis baseline as Map for passing to agents
     */
    private Map<String, Object> getBaseline(String userId) {
        try {
            BaselinePattern baseline = redisBaselineService
                    .getBaseline(userId);
            if (baseline == null) return Map.of();

            return Map.of(
                "avgAmount", baseline.getAvgAmount(),
                "maxAmount", baseline.getMaxAmount(),
                "activeHourStart", baseline.getActiveHourStart(),
                "activeHourEnd", baseline.getActiveHourEnd(),
                "knownLocations", baseline.getKnownLocations() != null ?
                        baseline.getKnownLocations().toString() : "[]",
                "dailyFrequency", baseline.getDailyFrequency(),
                "eventCount", baseline.getEventCount()
            );
        } catch (Exception e) {
            log.warn("Could not get baseline for {}: {}", userId, e.getMessage());
            return Map.of();
        }
    }

    /**
     * Builds Incident entity from all agent outputs
     */
    private Incident buildIncident(
            Map<String, Object> event,
            DetectiveResult detectiveResult,
            AnalystResult analystResult,
            RiskResult riskResult,
            ActionResult actionResult,
            String incidentReport) {

        return Incident.builder()
                .eventId(String.valueOf(event.get("eventId")))
                .userId(String.valueOf(event.get("userId")))
                .eventType(String.valueOf(
                        event.getOrDefault("eventType", "UNKNOWN")))
                .source(String.valueOf(
                        event.getOrDefault("source", "unknown")))
                .detectiveOutput(toJson(detectiveResult))
                .analystOutput(toJson(analystResult))
                .riskOutput(toJson(riskResult))
                .actionOutput(toJson(actionResult))
                .incidentReport(incidentReport)
                .severity(riskResult.getSeverity())
                .riskScore(riskResult.getRiskScore())
                .resolved(false)
                .createdAt(LocalDateTime.now())
                .build();
    }

    /**
     * Converts any object to JSON string for PostgreSQL storage
     */
    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }
}