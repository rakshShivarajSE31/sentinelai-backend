package com.sentinelai.sentinelai_backend.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalystResult {

    // WHY did this anomaly happen?
    private String rootCause;

    // Has this user done anything like this before?
    private String historicalContext;

    // Does this match any known attack/fraud pattern?
    private String patternMatch;

    // What factors contributed to this anomaly?
    private List<String> contributingFactors;

    // How serious does the Analyst think this is?
    private String severity;

    // Which event was analyzed
    private String eventId;

    // Always "ANALYST"
    private String agent;
}