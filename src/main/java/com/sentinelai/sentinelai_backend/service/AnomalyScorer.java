package com.sentinelai.sentinelai_backend.service;

import com.sentinelai.sentinelai_backend.model.BaselinePattern;
import com.sentinelai.sentinelai_backend.model.EventDocument;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
public class AnomalyScorer {

    // Score thresholds
    public static final int NORMAL_THRESHOLD = 30;
    public static final int WARNING_THRESHOLD = 55;

    public int calculateScore(EventDocument event, BaselinePattern baseline) {

        int amountScore = scoreAmount(event, baseline);
        int timeScore = scoreTime(event, baseline);
        int locationScore = scoreLocation(event, baseline);
        int frequencyScore = scoreFrequency(baseline);

        // Weighted final score
        int finalScore = (int) (
            (amountScore * 0.40) +
            (timeScore * 0.20) +
            (locationScore * 0.20) +
            (frequencyScore * 0.20)
        );

        log.info("Anomaly scores for {}: amount={}, time={}, location={}, frequency={}, FINAL={}",
            event.getUserId(), amountScore, timeScore, 
            locationScore, frequencyScore, finalScore);

        return finalScore;
    }

    // Score amount vs baseline average (0-100)
    private int scoreAmount(EventDocument event, BaselinePattern baseline) {
    if (event.getData() == null) return 0;

    Object amountObj = event.getData().get("amount");
    if (amountObj == null) return 0;

    try {
        double amount = Double.parseDouble(amountObj.toString());
        double avgAmount = 100.0; // default

        // Only use baseline avg if we have enough data
        if (baseline.getAvgAmount() != null && 
            baseline.getEventCount() != null && 
            baseline.getEventCount() >= 3) {
            avgAmount = baseline.getAvgAmount();
        }

        double ratio = amount / avgAmount;
        log.info("Amount check: {} vs avg {} = ratio {}", amount, avgAmount, ratio);

        if (ratio <= 2.0) return 0;
        else if (ratio <= 5.0) return 50;
        else return 100;

    } catch (NumberFormatException e) {
        return 0;
    }
}


    // Score time of day vs active hours (0-100)
    private int scoreTime(EventDocument event, BaselinePattern baseline) {
        int currentHour = LocalDateTime.now().getHour();
        int activeStart = baseline.getActiveHourStart() != null ? 
                          baseline.getActiveHourStart() : 9;
        int activeEnd = baseline.getActiveHourEnd() != null ? 
                        baseline.getActiveHourEnd() : 18;

        if (currentHour >= activeStart && currentHour <= activeEnd) {
            return 0;   // Normal hours
        } else if (Math.abs(currentHour - activeStart) <= 2 || 
                   Math.abs(currentHour - activeEnd) <= 2) {
            return 40;  // Slightly outside hours
        } else {
            return 100; // Way outside normal hours
        }
    }

    // Score location vs known locations (0-100)
    private int scoreLocation(EventDocument event, BaselinePattern baseline) {
        if (event.getData() == null) return 0;

        Object locationObj = event.getData().get("location");
        if (locationObj == null) return 0;

        String location = locationObj.toString();
        log.info("Location check: {}", location);

        // Unknown location is always highly suspicious
        if (location.equalsIgnoreCase("Unknown") || 
            location.equalsIgnoreCase("Foreign") ||
            location.isEmpty()) {
            return 100;
        }

        List<String> knownLocations = baseline.getKnownLocations();
        if (knownLocations == null || knownLocations.isEmpty()) {
            return 40; // New user, new location — slightly suspicious
        }

        if (knownLocations.contains(location)) {
            return 0;  // Known location
        } else {
            return 60; // New but named location
        }
    }

    // Score frequency vs normal daily frequency (0-100)
    private int scoreFrequency(BaselinePattern baseline) {
        int eventCount = baseline.getEventCount() != null ? 
                         baseline.getEventCount() : 0;
        double normalFreq = baseline.getDailyFrequency() != null ? 
                            baseline.getDailyFrequency() : 3.0;

        if (eventCount <= normalFreq * 2) return 0;
        else if (eventCount <= normalFreq * 5) return 50;
        else return 100;
    }

    // Determine status from score
    public String getStatus(int score) {
        if (score <= NORMAL_THRESHOLD) return "NORMAL";
        else if (score <= WARNING_THRESHOLD) return "WARNING";
        else return "ANOMALY";
    }
}