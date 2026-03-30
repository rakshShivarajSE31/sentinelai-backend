package com.sentinelai.sentinelai_backend.controller;

import com.sentinelai.sentinelai_backend.model.Incident;
import com.sentinelai.sentinelai_backend.repository.IncidentRepository;
import com.sentinelai.sentinelai_backend.repository.EventDocumentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/analytics")
@CrossOrigin(origins = "*")
public class AnalyticsController {

    @Autowired
    private IncidentRepository incidentRepository;

    @Autowired
    private EventDocumentRepository eventDocumentRepository;

    /**
     * GET /api/analytics/summary
     * Returns dashboard statistics
     *
     * 🍼 Like a daily newspaper headline —
     *    gives you the most important numbers at a glance
     */
    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> getSummary() {
        Map<String, Object> summary = new HashMap<>();

        // Incident counts
        long totalIncidents = incidentRepository.count();
        long unresolvedIncidents = incidentRepository
                .findByResolvedFalse().size();
        long resolvedIncidents = totalIncidents - unresolvedIncidents;

        // By severity
        long highSeverity = incidentRepository
                .findBySeverityOrderByCreatedAtDesc("HIGH").size();
        long mediumSeverity = incidentRepository
                .findBySeverityOrderByCreatedAtDesc("MEDIUM").size();
        long lowSeverity = incidentRepository
                .findBySeverityOrderByCreatedAtDesc("LOW").size();

        // Event counts from MongoDB
        long totalEvents = eventDocumentRepository.count();

        // Build summary
        summary.put("totalIncidents", totalIncidents);
        summary.put("unresolvedIncidents", unresolvedIncidents);
        summary.put("resolvedIncidents", resolvedIncidents);
        summary.put("totalEvents", totalEvents);

        // Severity breakdown
        Map<String, Long> severityBreakdown = new HashMap<>();
        severityBreakdown.put("HIGH", highSeverity);
        severityBreakdown.put("MEDIUM", mediumSeverity);
        severityBreakdown.put("LOW", lowSeverity);
        summary.put("severityBreakdown", severityBreakdown);

        // Recent 5 incidents for quick view
        List<Incident> recentIncidents = incidentRepository
                .findTop10ByOrderByCreatedAtDesc();
        summary.put("recentIncidents", recentIncidents
                .stream()
                .limit(5)
                .map(i -> {
                    Map<String, Object> inc = new HashMap<>();
                    inc.put("id", i.getId());
                    inc.put("eventId", i.getEventId());
                    inc.put("severity", i.getSeverity());
                    inc.put("riskScore", i.getRiskScore());
                    inc.put("resolved", i.getResolved());
                    inc.put("createdAt", i.getCreatedAt());
                    return inc;
                })
                .toList());

        // Resolution rate
        double resolutionRate = totalIncidents > 0 ?
                (double) resolvedIncidents / totalIncidents * 100 : 0;
        summary.put("resolutionRate",
                Math.round(resolutionRate * 10.0) / 10.0);

        log.info("Analytics summary: total={}, unresolved={}, high={}",
                totalIncidents, unresolvedIncidents, highSeverity);

        return ResponseEntity.ok(summary);
    }

    /**
     * GET /api/analytics/trends
     * Returns incident trends
     */
    @GetMapping("/trends")
    public ResponseEntity<Map<String, Object>> getTrends() {
        Map<String, Object> trends = new HashMap<>();

        // Get all incidents for trend analysis
        List<Incident> allIncidents = incidentRepository
                .findAll(org.springframework.data.domain.Sort
                        .by(org.springframework.data.domain.Sort.Direction.DESC,
                                "createdAt"));

        // Count by severity for trend
        Map<String, Long> severityTrend = new HashMap<>();
        severityTrend.put("HIGH", allIncidents.stream()
                .filter(i -> "HIGH".equals(i.getSeverity())).count());
        severityTrend.put("MEDIUM", allIncidents.stream()
                .filter(i -> "MEDIUM".equals(i.getSeverity())).count());
        severityTrend.put("LOW", allIncidents.stream()
                .filter(i -> "LOW".equals(i.getSeverity())).count());

        // Average risk score
        double avgRiskScore = allIncidents.stream()
                .mapToInt(i -> i.getRiskScore() != null ?
                        i.getRiskScore() : 0)
                .average()
                .orElse(0.0);

        // Top users with most incidents
        Map<String, Long> userIncidentCount = new HashMap<>();
        for (Incident incident : allIncidents) {
            String userId = incident.getUserId();
            userIncidentCount.merge(userId, 1L, Long::sum);
        }

        trends.put("totalIncidents", allIncidents.size());
        trends.put("severityTrend", severityTrend);
        trends.put("averageRiskScore",
                Math.round(avgRiskScore * 10.0) / 10.0);
        trends.put("topAnomalousUsers", userIncidentCount);
        trends.put("unresolvedCount",
                allIncidents.stream()
                        .filter(i -> !Boolean.TRUE.equals(i.getResolved()))
                        .count());

        return ResponseEntity.ok(trends);
    }
}