package com.sentinelai.sentinelai_backend.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "incidents")
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Which event triggered this incident
    @Column(unique = true)
    private String eventId;

    private String userId;
    private String eventType;
    private String source;

    // Detective Agent output
    @Column(columnDefinition = "TEXT")
    private String detectiveOutput;

    // Analyst Agent output
    @Column(columnDefinition = "TEXT")
    private String analystOutput;

    // Risk Agent output
    @Column(columnDefinition = "TEXT")
    private String riskOutput;

    // Action Agent output
    @Column(columnDefinition = "TEXT")
    private String actionOutput;

    // Reporter Agent output — full incident report
    @Column(columnDefinition = "TEXT")
    private String incidentReport;

    // Overall severity from Risk Agent
    private String severity;

    // Risk score 0-100
    private Integer riskScore;

    // Is this incident resolved?
    private Boolean resolved;

    // When was this incident created
    private LocalDateTime createdAt;
}