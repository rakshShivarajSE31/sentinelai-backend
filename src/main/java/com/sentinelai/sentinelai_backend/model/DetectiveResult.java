package com.sentinelai.sentinelai_backend.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DetectiveResult {

    // Did the Detective confirm this is a real anomaly?
    private boolean confirmed;

    // How confident is the Detective? 0.0 to 1.0
    // 0.95 = 95% sure it's suspicious
    private double confidence;

    // What TYPE of anomaly is it?
    // Examples: UNUSUAL_AMOUNT, SUSPICIOUS_LOCATION, OFF_HOURS_ACTIVITY
    private String anomalyType;

    // WHY does the Detective think this is suspicious?
    private String reasoning;

    // Which event was analyzed
    private String eventId;

    // Always "DETECTIVE" — for tracking which agent produced this
    private String agent;
}