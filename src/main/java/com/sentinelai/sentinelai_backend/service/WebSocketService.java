package com.sentinelai.sentinelai_backend.service;

import com.sentinelai.sentinelai_backend.model.Incident;
import com.sentinelai.sentinelai_backend.model.EventDocument;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
public class WebSocketService {

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    /**
     * Push a new incident to all connected React clients
     * React listens on /topic/incidents
     *
     * 🍼 Like a TV broadcast — everyone watching
     *    the same channel gets the same message instantly
     */
    public void pushIncident(Incident incident) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("type", "NEW_INCIDENT");
            payload.put("id", incident.getId());
            payload.put("eventId", incident.getEventId());
            payload.put("userId", incident.getUserId());
            payload.put("severity", incident.getSeverity());
            payload.put("riskScore", incident.getRiskScore());
            payload.put("resolved", incident.getResolved());
            payload.put("createdAt", incident.getCreatedAt().toString());
            payload.put("incidentReport", incident.getIncidentReport());

            messagingTemplate.convertAndSend("/topic/incidents", payload);
            log.info("Pushed incident {} to WebSocket /topic/incidents",
                    incident.getId());
        } catch (Exception e) {
            log.error("Failed to push incident to WebSocket: {}",
                    e.getMessage());
        }
    }

    /**
     * Push a live event to all connected React clients
     * React listens on /topic/events
     * Used for the Live Monitor tab
     */
    public void pushLiveEvent(EventDocument event, int score, String status) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("type", "LIVE_EVENT");
            payload.put("eventId", event.getEventId());
            payload.put("userId", event.getUserId());
            payload.put("eventType", event.getEventType());
            payload.put("source", event.getSource());
            payload.put("anomalyScore", score);
            payload.put("status", status);
            payload.put("timestamp", System.currentTimeMillis());

            messagingTemplate.convertAndSend("/topic/events", payload);
        } catch (Exception e) {
            log.error("Failed to push live event to WebSocket: {}",
                    e.getMessage());
        }
    }

    /**
     * Push system stats to all connected React clients
     * React listens on /topic/stats
     * Used for Live Monitor counters
     */
    public void pushStats(long totalEvents, long totalIncidents,
            long anomaliesCount) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("type", "STATS_UPDATE");
            payload.put("totalEvents", totalEvents);
            payload.put("totalIncidents", totalIncidents);
            payload.put("anomaliesCount", anomaliesCount);
            payload.put("timestamp", System.currentTimeMillis());

            messagingTemplate.convertAndSend("/topic/stats", payload);
        } catch (Exception e) {
            log.error("Failed to push stats to WebSocket: {}",
                    e.getMessage());
        }
    }
}