package com.sentinelai.sentinelai_backend.service;

import com.sentinelai.sentinelai_backend.model.EventDocument;
import com.sentinelai.sentinelai_backend.repository.EventDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import com.sentinelai.sentinelai_backend.repository.EventRepository;
import com.sentinelai.sentinelai_backend.model.Event;

@Slf4j
@Service
@RequiredArgsConstructor
public class EventService {

    @Autowired
    private EventRepository eventRepository;

    private final EventDocumentRepository eventDocumentRepository;
    private final KafkaProducerService kafkaProducerService;

    public EventDocument ingestEvent(Map<String, Object> payload) {

        // Step 1 — Generate unique eventId
        String eventId = "evt-" + UUID.randomUUID().toString().substring(0, 8);
        String eventType = (String) payload.getOrDefault("eventType", "UNKNOWN");
        String source = (String) payload.getOrDefault("source", "manual");
        String userId = (String) payload.getOrDefault("userId", "anonymous");

        // Step 2 — Save raw event to MongoDB
        EventDocument doc = new EventDocument();
        doc.setEventId(eventId);
        doc.setEventType(eventType);
        doc.setSource(source);
        doc.setUserId(userId);
        doc.setData(payload);
        doc.setCreatedAt(LocalDateTime.now());
        eventDocumentRepository.save(doc);
        // Also save to PostgreSQL for historical queries
        try {
            Event pgEvent = new Event();
            pgEvent.setEventId(eventId);
            pgEvent.setEventType(eventType);
            pgEvent.setSource(source);
            pgEvent.setUserId(userId);
            pgEvent.setStatus("PENDING");
            pgEvent.setAnomalyScore(0);
            pgEvent.setCreatedAt(java.time.LocalDateTime.now());
            eventRepository.save(pgEvent);
        } catch (Exception e) {
            log.warn("Could not save to PostgreSQL: {}", e.getMessage());
        }
        log.info("Event saved to MongoDB: {}", eventId);

        // Step 3 — Push to Kafka raw-events topic
        kafkaProducerService.sendToRawEvents(doc);
        log.info("Event pushed to Kafka: {}", eventId);

        return doc;
    }
}