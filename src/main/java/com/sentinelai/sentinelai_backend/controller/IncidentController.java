package com.sentinelai.sentinelai_backend.controller;

import com.sentinelai.sentinelai_backend.model.Incident;
import com.sentinelai.sentinelai_backend.repository.IncidentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/incidents")
@CrossOrigin(origins = "*")
public class IncidentController {

    @Autowired
    private IncidentRepository incidentRepository;

    /**
     * GET /api/incidents
     * Returns all incidents ordered by newest first
     */
    @GetMapping
    public ResponseEntity<List<Incident>> getAllIncidents() {
        List<Incident> incidents = incidentRepository
                .findAll(org.springframework.data.domain.Sort
                        .by(org.springframework.data.domain.Sort.Direction.DESC,
                                "createdAt"));
        log.info("Returning {} incidents", incidents.size());
        return ResponseEntity.ok(incidents);
    }

    /**
     * GET /api/incidents/{id}
     * Returns one full incident with ALL agent outputs
     */
    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getIncidentById(
            @PathVariable Long id) {

        return incidentRepository.findById(id)
                .map(incident -> {
                    Map<String, Object> response = new HashMap<>();
                    response.put("id", incident.getId());
                    response.put("eventId", incident.getEventId());
                    response.put("userId", incident.getUserId());
                    response.put("eventType", incident.getEventType());
                    response.put("severity", incident.getSeverity());
                    response.put("riskScore", incident.getRiskScore());
                    response.put("resolved", incident.getResolved());
                    response.put("createdAt", incident.getCreatedAt());
                    response.put("incidentReport", incident.getIncidentReport());
                    response.put("detectiveOutput", incident.getDetectiveOutput());
                    response.put("analystOutput", incident.getAnalystOutput());
                    response.put("riskOutput", incident.getRiskOutput());
                    response.put("actionOutput", incident.getActionOutput());
                    return ResponseEntity.ok(response);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /api/incidents/recent
     * Returns last 10 incidents — for dashboard
     */
    @GetMapping("/recent")
    public ResponseEntity<List<Incident>> getRecentIncidents() {
        List<Incident> incidents = incidentRepository
                .findTop10ByOrderByCreatedAtDesc();
        return ResponseEntity.ok(incidents);
    }

    /**
     * GET /api/incidents/severity/{severity}
     * Returns incidents filtered by HIGH/MEDIUM/LOW
     */
    @GetMapping("/severity/{severity}")
    public ResponseEntity<List<Incident>> getBySeverity(
            @PathVariable String severity) {
        List<Incident> incidents = incidentRepository
                .findBySeverityOrderByCreatedAtDesc(
                        severity.toUpperCase());
        return ResponseEntity.ok(incidents);
    }

    /**
     * POST /api/incidents/{id}/resolve
     * Marks incident as resolved
     */
    @PostMapping("/{id}/resolve")
    public ResponseEntity<Map<String, Object>> resolveIncident(
            @PathVariable Long id) {

        return incidentRepository.findById(id)
                .map(incident -> {
                    incident.setResolved(true);
                    incidentRepository.save(incident);

                    Map<String, Object> response = new HashMap<>();
                    response.put("message", "Incident resolved successfully");
                    response.put("incidentId", id);
                    response.put("resolved", true);
                    return ResponseEntity.ok(response);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /api/incidents/unresolved
     * Returns all unresolved incidents
     */
    @GetMapping("/unresolved")
    public ResponseEntity<List<Incident>> getUnresolvedIncidents() {
        List<Incident> incidents = incidentRepository.findByResolvedFalse();
        return ResponseEntity.ok(incidents);
    }
}