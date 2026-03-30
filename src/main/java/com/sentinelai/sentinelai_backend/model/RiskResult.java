package com.sentinelai.sentinelai_backend.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskResult {

    // HIGH / MEDIUM / LOW
    private String severity;

    // 0-100 risk score
    private Integer riskScore;

    // What is the business impact?
    private String businessImpact;

    // How urgent is this? IMMEDIATE / URGENT / MONITOR
    private String urgency;

    // Which event
    private String eventId;

    // Always "RISK"
    private String agent;
}