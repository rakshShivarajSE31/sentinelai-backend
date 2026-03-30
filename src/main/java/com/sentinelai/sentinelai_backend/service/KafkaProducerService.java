package com.sentinelai.sentinelai_backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class KafkaProducerService {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public void sendToRawEvents(Object event) {
        kafkaTemplate.send("raw-events", event);
        log.info("Event sent to raw-events topic");
    }

    public void sendToFlaggedEvents(Object event) {
        kafkaTemplate.send("flagged-events", event);
        log.info("Event sent to flagged-events topic");
    }

    public void sendToProcessedEvents(Object event) {
        kafkaTemplate.send("processed-events", event);
        log.info("Event sent to processed-events topic");
    }
}