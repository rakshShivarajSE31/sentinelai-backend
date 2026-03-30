package com.sentinelai.sentinelai_backend.service.kafka;

import com.sentinelai.sentinelai_backend.model.EventDocument;
import com.sentinelai.sentinelai_backend.model.Incident;
import com.sentinelai.sentinelai_backend.repository.IncidentRepository;
import com.sentinelai.sentinelai_backend.service.WebSocketService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class ProcessedEventConsumer {

    @Autowired
    private WebSocketService webSocketService;

    @Autowired
    private IncidentRepository incidentRepository;

    /**
     * Listens to processed-events topic
     * Pushes completed incidents to React dashboard via WebSocket
     *
     * 🍼 The delivery driver who takes the finished
     *    investigation report and delivers it live
     *    to everyone watching the dashboard
     */
    @KafkaListener(
        topics = "processed-events",
        groupId = "websocket-publisher-group"
    )
    public void consumeProcessedEvent(@Payload EventDocument event) {
        log.info("ProcessedEventConsumer received: {}",
                event.getEventId());

        try {
            // Find the incident for this event
            Incident incident = incidentRepository
                    .findByEventId(event.getEventId());

            if (incident != null) {
                // Push incident to React dashboard via WebSocket!
                webSocketService.pushIncident(incident);
                log.info("Pushed incident {} to React dashboard",
                        incident.getId());
            } else {
                log.warn("No incident found for event: {}",
                        event.getEventId());
            }
        } catch (Exception e) {
            log.error("ProcessedEventConsumer error: {}",
                    e.getMessage());
        }
    }
}