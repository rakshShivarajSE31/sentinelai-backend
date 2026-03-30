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
public class ActionResult {

    // What should be done RIGHT NOW?
    private String immediateAction;

    // Who should be notified?
    private List<String> notifyList;

    // Should this be escalated to management?
    private boolean escalate;

    // How long to resolve this?
    private String timeframe;

    // How to prevent this in future?
    private List<String> preventionSteps;

    // Which event
    private String eventId;

    // Always "ACTION"
    private String agent;
}