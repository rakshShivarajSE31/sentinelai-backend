package com.sentinelai.sentinelai_backend.service.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinelai.sentinelai_backend.model.EventDocument;
import com.sentinelai.sentinelai_backend.model.Incident;
import com.sentinelai.sentinelai_backend.service.KafkaProducerService;
import com.sentinelai.sentinelai_backend.service.agents.AgentOrchestrator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class FlaggedEventConsumer {

    private final AgentOrchestrator agentOrchestrator;
    private final KafkaProducerService kafkaProducerService;
    private final ObjectMapper objectMapper;

    /**
     * LISTENS to flagged-events topic 24/7
     * The moment an anomaly is flagged — this fires automatically
     *
     * 🍼 Like a smoke detector — always watching,
     *    triggers immediately when it detects something
     */
    @KafkaListener(
        topics = "flagged-events",
        groupId = "agent-orchestrator-group"
    )
    public void consumeFlaggedEvent(@Payload EventDocument event) {
        log.info("FlaggedEventConsumer received anomaly: {}",
                event.getEventId());

        try {
            // Step 1 — Convert EventDocument to Map for AgentOrchestrator
            Map<String, Object> eventMap = convertToMap(event);

            // Step 2 — Run all 5 agents automatically!
            log.info("Starting agent pipeline for: {}", event.getEventId());
            Incident incident = agentOrchestrator.processAnomaly(eventMap);

            // Step 3 — If incident created, publish to processed-events
            if (incident != null) {
                log.info("Incident created: {} — publishing to processed-events",
                        incident.getId());
                kafkaProducerService.sendToProcessedEvents(event);
                log.info("Published to processed-events topic");
            } else {
                log.info("False alarm for event: {} — pipeline stopped",
                        event.getEventId());
            }

        } catch (Exception e) {
            log.error("FlaggedEventConsumer error for event {}: {}",
                    event.getEventId(), e.getMessage());
        }
    }

    /**
     * Converts EventDocument to Map for AgentOrchestrator
     * AgentOrchestrator expects a Map<String, Object>
     */
    private Map<String, Object> convertToMap(EventDocument event) {
        Map<String, Object> map = new HashMap<>();
        map.put("eventId", event.getEventId());
        map.put("userId", event.getUserId());
        map.put("eventType", event.getEventType());
        map.put("source", event.getSource());

        // Add all data fields from the event
        if (event.getData() != null) {
            map.putAll(event.getData());
        }

        return map;
    }
}