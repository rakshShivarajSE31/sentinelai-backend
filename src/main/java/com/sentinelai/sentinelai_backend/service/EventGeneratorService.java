package com.sentinelai.sentinelai_backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import java.util.*;

@Slf4j
@Service
@EnableScheduling
@RequiredArgsConstructor
public class EventGeneratorService {

    private final EventService eventService;

    private boolean isRunning = false;
    private int eventCount = 0;
    private int anomalyFrequency = 20;

    private static final String[] USERS = {
        "user_01", "user_02", "user_03", "user_04", "user_05"
    };

    private static final String[] LOCATIONS = {
        "Chicago", "New York", "Los Angeles", "Houston", "Phoenix"
    };

    private static final Random random = new Random();

    // Runs every 500ms automatically
    @Scheduled(fixedRate = 500)
    public void generateEvent() {
        if (!isRunning) return;

        eventCount++;
        Map<String, Object> event;

        // Every Nth event is an anomaly
        if (eventCount % anomalyFrequency == 0) {
            event = generateAnomalyEvent();
            log.info("🚨 Injecting anomaly event #{}", eventCount);
        } else {
            event = generateNormalEvent();
        }

        eventService.ingestEvent(event);
    }

    // Generate normal banking event
    private Map<String, Object> generateNormalEvent() {
        String userId = USERS[random.nextInt(USERS.length)];
        String location = LOCATIONS[random.nextInt(LOCATIONS.length)];
        double amount = 50 + random.nextDouble() * 450; // $50-$500

        Map<String, Object> event = new HashMap<>();
        event.put("eventType", "TRANSACTION");
        event.put("source", "generator");
        event.put("userId", userId);
        event.put("amount", String.valueOf(Math.round(amount)));
        event.put("location", location);
        event.put("time", getCurrentHour());
        return event;
    }

    // Generate suspicious anomaly event
    private Map<String, Object> generateAnomalyEvent() {
        String userId = USERS[random.nextInt(USERS.length)];

        Map<String, Object> event = new HashMap<>();
        event.put("eventType", "TRANSACTION");
        event.put("source", "generator");
        event.put("userId", userId);
        event.put("amount", "99999");
        event.put("location", "Unknown");
        event.put("time", "3am");
        return event;
    }

    // Get current hour as string
    private String getCurrentHour() {
        return String.valueOf(java.time.LocalDateTime.now().getHour());
    }

    // Start generator
    public void start(int anomalyFreq) {
        this.anomalyFrequency = anomalyFreq;
        this.isRunning = true;
        this.eventCount = 0;
        log.info("Event generator started! Anomaly every {} events", anomalyFreq);
    }

    // Stop generator
    public void stop() {
        this.isRunning = false;
        log.info("Event generator stopped. Total events: {}", eventCount);
    }

    // Manually inject one anomaly
    public void injectAnomaly() {
        Map<String, Object> event = generateAnomalyEvent();
        eventService.ingestEvent(event);
        log.info("Manual anomaly injected!");
    }

    public boolean isRunning() { return isRunning; }
    public int getEventCount() { return eventCount; }
}