package com.sentinelai.sentinelai_backend.controller;

import com.sentinelai.sentinelai_backend.model.Incident;
import com.sentinelai.sentinelai_backend.repository.IncidentRepository;
import com.sentinelai.sentinelai_backend.service.ClaudeApiService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/query")
@CrossOrigin(origins = "*")
public class QueryController {

    @Autowired
    private ClaudeApiService claudeApiService;

    @Autowired
    private IncidentRepository incidentRepository;

    private static final String SYSTEM_PROMPT =
        "You are a helpful data analyst assistant for SentinelAI — " +
        "a security monitoring platform. " +
        "You will be given incident data from our PostgreSQL database " +
        "and a question from a user. " +
        "Answer the question clearly and concisely in plain English. " +
        "Use the data provided to give accurate answers. " +
        "If you cannot answer from the data provided, say so honestly.";

    /**
     * POST /api/query
     * Takes natural language question
     * Fetches data from PostgreSQL
     * Sends to Claude for intelligent answer
     *
     * 🍼 Like asking a smart assistant:
     * "How many HIGH incidents today?" →
     * Claude reads the data and answers in plain English
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> query(
            @RequestBody Map<String, Object> request) {

        String question = String.valueOf(
                request.getOrDefault("question", ""));

        if (question.isEmpty()) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", "Question cannot be empty");
            return ResponseEntity.badRequest().body(error);
        }

        log.info("Natural language query: {}", question);

        // Step 1 — Fetch relevant data from PostgreSQL
        String data = fetchRelevantData();

        // Step 2 — Build message for Claude
        String userMessage = "Here is the current incident data:\n\n"
                + data
                + "\n\nQuestion: " + question
                + "\n\nAnswer the question using the data above.";

        // Step 3 — Ask Claude
        String answer = claudeApiService.callClaude(
                SYSTEM_PROMPT, userMessage);

        // Step 4 — Return answer
        Map<String, Object> response = new HashMap<>();
        response.put("question", question);
        response.put("answer", answer != null ? answer :
                "Could not generate answer — please try again");
        response.put("dataPoints", getTotalIncidents());

        return ResponseEntity.ok(response);
    }

    /**
     * Fetches summary data from PostgreSQL for Claude to analyze
     */
    private String fetchRelevantData() {
        StringBuilder data = new StringBuilder();

        // Total counts
        long total = incidentRepository.count();
        long unresolved = incidentRepository.findByResolvedFalse().size();
        long resolved = total - unresolved;

        data.append("INCIDENT STATISTICS:\n");
        data.append("Total incidents: ").append(total).append("\n");
        data.append("Unresolved incidents: ").append(unresolved).append("\n");
        data.append("Resolved incidents: ").append(resolved).append("\n");

        // By severity
        long high = incidentRepository
                .findBySeverityOrderByCreatedAtDesc("HIGH").size();
        long medium = incidentRepository
                .findBySeverityOrderByCreatedAtDesc("MEDIUM").size();
        long low = incidentRepository
                .findBySeverityOrderByCreatedAtDesc("LOW").size();

        data.append("\nBY SEVERITY:\n");
        data.append("HIGH: ").append(high).append("\n");
        data.append("MEDIUM: ").append(medium).append("\n");
        data.append("LOW: ").append(low).append("\n");

        // Recent incidents
        List<Incident> recent = incidentRepository
                .findTop10ByOrderByCreatedAtDesc();
        data.append("\nRECENT 10 INCIDENTS:\n");
        for (Incident incident : recent) {
            data.append("- EventId: ").append(incident.getEventId())
                .append(", User: ").append(incident.getUserId())
                .append(", Severity: ").append(incident.getSeverity())
                .append(", RiskScore: ").append(incident.getRiskScore())
                .append(", Resolved: ").append(incident.getResolved())
                .append(", CreatedAt: ").append(incident.getCreatedAt())
                .append("\n");
        }

        return data.toString();
    }

    private long getTotalIncidents() {
        return incidentRepository.count();
    }
}