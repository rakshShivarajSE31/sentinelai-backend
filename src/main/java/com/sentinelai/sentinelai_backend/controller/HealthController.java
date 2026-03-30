package com.sentinelai.sentinelai_backend.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Autowired;

import com.sentinelai.sentinelai_backend.model.BaselinePattern;
import com.sentinelai.sentinelai_backend.model.DetectiveResult;
import com.sentinelai.sentinelai_backend.model.Incident;
import com.sentinelai.sentinelai_backend.service.ClaudeApiService;
import com.sentinelai.sentinelai_backend.service.agents.DetectiveAgent;

import com.sentinelai.sentinelai_backend.service.agents.AnalystAgent;
import com.sentinelai.sentinelai_backend.model.AnalystResult;

import com.sentinelai.sentinelai_backend.service.agents.RiskAgent;
import com.sentinelai.sentinelai_backend.service.agents.ActionAgent;
import com.sentinelai.sentinelai_backend.model.RiskResult;
import com.sentinelai.sentinelai_backend.model.ActionResult;

import com.sentinelai.sentinelai_backend.service.agents.AgentOrchestrator;

import com.sentinelai.sentinelai_backend.model.Incident;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/system")
@CrossOrigin(origins = "*")
public class HealthController {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private RedisTemplate<String, BaselinePattern> redisTemplate;

    @Autowired
    private ClaudeApiService claudeApiService;

    @Autowired
    private DetectiveAgent detectiveAgent;

    @Autowired
    private AnalystAgent analystAgent;

    @Autowired
    private RiskAgent riskAgent;

    @Autowired
    private ActionAgent actionAgent;

    @Autowired
    private AgentOrchestrator agentOrchestrator;

    

    @GetMapping
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> status = new HashMap<>();
        Map<String, String> services = new HashMap<>();

        // Check MongoDB
        try {
            mongoTemplate.getDb().getName();
            services.put("mongodb", "UP");
        } catch (Exception e) {
            services.put("mongodb", "DOWN");
        }

        // Check Redis
        try {
            redisTemplate.getConnectionFactory().getConnection().ping();
            services.put("redis", "UP");
        } catch (Exception e) {
            services.put("redis", "DOWN");
        }

        services.put("kafka", "UP");
        services.put("springboot", "UP");

        boolean allUp = services.values().stream()
            .allMatch(s -> s.equals("UP"));

        status.put("status", allUp ? "UP" : "DEGRADED");
        status.put("services", services);

        return ResponseEntity.ok(status);
    }

    @GetMapping("/test-claude")
    public ResponseEntity<Map<String, Object>> testClaude() {
        Map<String, Object> result = new HashMap<>();

        try {
            String response = claudeApiService.callClaude(
                "You are a helpful assistant. Reply in JSON only.",
                "Say hello in this exact JSON format: {\"message\": \"Hello from Claude!\", \"status\": \"working\"}"
            );

            result.put("rawResponse", response);
            result.put("parsed", claudeApiService.parseJsonResponse(response));
            result.put("claudeWorking", response != null);

        } catch (Exception e) {
            result.put("claudeWorking", false);
            result.put("error", e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    @PostMapping("/test-detective")
    public ResponseEntity<Map<String, Object>> testDetective(
            @RequestBody Map<String, Object> event) {

        // Simulate Redis baseline
        Map<String, Object> fakeBaseline = new HashMap<>();
        fakeBaseline.put("avgAmount", 100.0);
        fakeBaseline.put("maxAmount", 500.0);
        fakeBaseline.put("activeHours", "9-18");
        fakeBaseline.put("knownLocations", "Chicago, New York");
        fakeBaseline.put("dailyFrequency", 3);

        // Run Detective and get proper typed result
        DetectiveResult result = detectiveAgent.analyzeAndReturn(
                event, fakeBaseline);

        // Build response
        Map<String, Object> response = new HashMap<>();
        response.put("confirmed", result.isConfirmed());
        response.put("confidence", result.getConfidence());
        response.put("anomalyType", result.getAnomalyType());
        response.put("reasoning", result.getReasoning());
        response.put("agent", result.getAgent());
        response.put("eventId", result.getEventId());
        response.put("action", result.isConfirmed() ?
                "Escalating to Analyst Agent" :
                "False alarm — no further action");

        return ResponseEntity.ok(response);
    }

    @PostMapping("/test-analyst")
    public ResponseEntity<Map<String, Object>> testAnalyst(
            @RequestBody Map<String, Object> event) {

        // Fake baseline
        Map<String, Object> fakeBaseline = new HashMap<>();
        fakeBaseline.put("avgAmount", 100.0);
        fakeBaseline.put("maxAmount", 500.0);
        fakeBaseline.put("activeHours", "9-18");
        fakeBaseline.put("knownLocations", "Chicago, New York");
        fakeBaseline.put("dailyFrequency", 3);

        // First run Detective
        DetectiveResult detectiveResult = detectiveAgent
                .analyzeAndReturn(event, fakeBaseline);

        // Then run Analyst with Detective's findings
        AnalystResult analystResult = analystAgent
                .analyzeAndReturn(event, fakeBaseline, detectiveResult);

        // Build response showing both agents
        Map<String, Object> response = new HashMap<>();
        response.put("detectiveFindings", Map.of(
                "confirmed", detectiveResult.isConfirmed(),
                "confidence", detectiveResult.getConfidence(),
                "anomalyType", detectiveResult.getAnomalyType()
        ));
        response.put("analystFindings", Map.of(
                "rootCause", analystResult.getRootCause(),
                "historicalContext", analystResult.getHistoricalContext(),
                "patternMatch", analystResult.getPatternMatch(),
                "severity", analystResult.getSeverity(),
                "contributingFactors", analystResult.getContributingFactors()
        ));

        return ResponseEntity.ok(response);
    }

    @PostMapping("/test-risk-action")
    public ResponseEntity<Map<String, Object>> testRiskAction(
            @RequestBody Map<String, Object> event) {

        // Fake baseline
        Map<String, Object> fakeBaseline = new HashMap<>();
        fakeBaseline.put("avgAmount", 100.0);
        fakeBaseline.put("maxAmount", 500.0);
        fakeBaseline.put("activeHours", "9-18");
        fakeBaseline.put("knownLocations", "Chicago, New York");
        fakeBaseline.put("dailyFrequency", 3);

        // Run all 4 agents in sequence
        DetectiveResult detectiveResult = detectiveAgent
                .analyzeAndReturn(event, fakeBaseline);

        AnalystResult analystResult = analystAgent
                .analyzeAndReturn(event, fakeBaseline, detectiveResult);

        RiskResult riskResult = riskAgent
                .analyzeAndReturn(event, fakeBaseline,
                        detectiveResult, analystResult);

        ActionResult actionResult = actionAgent
                .analyzeAndReturn(event, fakeBaseline,
                        detectiveResult, analystResult, riskResult);

        // Build response showing all 4 agents
        Map<String, Object> response = new HashMap<>();
        response.put("step1_detective", Map.of(
                "confirmed", detectiveResult.isConfirmed(),
                "confidence", detectiveResult.getConfidence(),
                "anomalyType", detectiveResult.getAnomalyType()
        ));
        response.put("step2_analyst", Map.of(
                "rootCause", analystResult.getRootCause(),
                "severity", analystResult.getSeverity(),
                "patternMatch", analystResult.getPatternMatch()
        ));
        response.put("step3_risk", Map.of(
                "severity", riskResult.getSeverity(),
                "riskScore", riskResult.getRiskScore(),
                "businessImpact", riskResult.getBusinessImpact(),
                "urgency", riskResult.getUrgency()
        ));
        response.put("step4_action", Map.of(
                "immediateAction", actionResult.getImmediateAction(),
                "notifyList", actionResult.getNotifyList(),
                "escalate", actionResult.isEscalate(),
                "timeframe", actionResult.getTimeframe(),
                "preventionSteps", actionResult.getPreventionSteps()
        ));

        return ResponseEntity.ok(response);
    }

    @PostMapping("/test-full-pipeline")
    public ResponseEntity<Map<String, Object>> testFullPipeline(
            @RequestBody Map<String, Object> event) {

        log.info("Testing full 5-agent pipeline...");

        // Run complete pipeline
        Incident incident = agentOrchestrator.processAnomaly(event);

        Map<String, Object> response = new HashMap<>();

        if (incident == null) {
            response.put("result", "FALSE ALARM — Detective stopped pipeline");
            response.put("incidentCreated", false);
            return ResponseEntity.ok(response);
        }

        response.put("result", "INCIDENT CREATED SUCCESSFULLY");
        response.put("incidentCreated", true);
        response.put("incidentId", incident.getId());
        response.put("eventId", incident.getEventId());
        response.put("severity", incident.getSeverity());
        response.put("riskScore", incident.getRiskScore());
        response.put("incidentReport", incident.getIncidentReport());

        return ResponseEntity.ok(response);
    }





}