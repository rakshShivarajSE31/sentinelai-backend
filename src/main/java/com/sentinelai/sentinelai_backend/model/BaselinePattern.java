package com.sentinelai.sentinelai_backend.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BaselinePattern implements Serializable {

    private String entityId;

    // Amount patterns
    private Double avgAmount;
    private Double maxAmount;
    private Double minAmount;
    private Double normalDeviation;

    // Time patterns
    private Integer activeHourStart;
    private Integer activeHourEnd;

    // Location patterns
    private List<String> knownLocations;

    // Frequency patterns
    private Double dailyFrequency;

    // Metadata
    private Integer eventCount;
    private LocalDateTime lastSeen;
    private LocalDateTime createdAt;
}