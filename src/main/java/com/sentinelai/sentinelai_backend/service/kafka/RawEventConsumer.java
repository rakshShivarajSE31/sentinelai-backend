package com.sentinelai.sentinelai_backend.service.kafka;

import com.sentinelai.sentinelai_backend.model.BaselinePattern;
import com.sentinelai.sentinelai_backend.model.EventDocument;
import com.sentinelai.sentinelai_backend.service.AnomalyScorer;
import com.sentinelai.sentinelai_backend.service.KafkaProducerService;
import com.sentinelai.sentinelai_backend.service.RedisBaselineService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

import com.sentinelai.sentinelai_backend.service.WebSocketService;

import com.sentinelai.sentinelai_backend.repository.EventRepository;
import com.sentinelai.sentinelai_backend.model.Event;
import org.springframework.beans.factory.annotation.Autowired;

@Slf4j
@Service
@RequiredArgsConstructor
public class RawEventConsumer {

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private WebSocketService webSocketService;

    private final RedisBaselineService redisBaselineService;
    private final AnomalyScorer anomalyScorer;
    private final KafkaProducerService kafkaProducerService;

    @KafkaListener(
        topics = "raw-events",
        groupId = "stream-processor-group"
    )
    public void consumeRawEvent(@Payload EventDocument event) {
        log.info("Received event from raw-events topic: {}", event.getEventId());

        // Step 1 — Get baseline for this user
        BaselinePattern baseline = redisBaselineService.getBaseline(event.getUserId());

        // Step 2 — Calculate anomaly score
        int score = anomalyScorer.calculateScore(event, baseline);
        String status = anomalyScorer.getStatus(score);

        log.info("Event {} scored: {}/100 → {}", event.getEventId(), score, status);

        // Step 3 — Route based on score
        if (score <= AnomalyScorer.NORMAL_THRESHOLD) {
            // Normal — update baseline
            String amountStr = event.getData() != null ?
                (String) event.getData().get("amount") : null;
            String location = event.getData() != null ?
                (String) event.getData().get("location") : null;
            Double amount = amountStr != null ? 
                Double.parseDouble(amountStr) : null;
            redisBaselineService.updateBaseline(
                event.getUserId(), amount, location, null);
            log.info("Normal event — baseline updated for {}", event.getUserId());

            // Update PostgreSQL with real score and status
            updateEventInPostgres(event.getEventId(), score, "NORMAL");
            webSocketService.pushLiveEvent(event, score, "NORMAL");

        } else if (score <= AnomalyScorer.WARNING_THRESHOLD) {
            // Warning — log but don't update baseline
            log.warn("WARNING event detected: {} score={}", 
                event.getEventId(), score);
                updateEventInPostgres(event.getEventId(), score, "WARNING");
                webSocketService.pushLiveEvent(event, score, "NORMAL");

        } else {
            // Anomaly — publish to flagged-events topic!
            log.warn("ANOMALY detected! Publishing to flagged-events: {} score={}",
                event.getEventId(), score);
            kafkaProducerService.sendToFlaggedEvents(event);
            updateEventInPostgres(event.getEventId(), score, "ANOMALY");
            webSocketService.pushLiveEvent(event, score, "ANOMALY");
        }
    }

    /**
     * Updates event in PostgreSQL with real anomaly score and status
     * after scoring is complete
     */
    private void updateEventInPostgres(
            String eventId, int score, String status) {
        try {
            Event event = eventRepository.findByEventId(eventId);
            if (event != null) {
                event.setAnomalyScore(score);
                event.setStatus(status);
                eventRepository.save(event);
            }
        } catch (Exception e) {
            log.warn("Could not update PostgreSQL for event {}: {}",
                    eventId, e.getMessage());
        }
    }
}