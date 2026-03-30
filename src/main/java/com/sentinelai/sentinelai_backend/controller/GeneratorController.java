package com.sentinelai.sentinelai_backend.controller;

import com.sentinelai.sentinelai_backend.service.EventGeneratorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/generator")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class GeneratorController {

    private final EventGeneratorService generatorService;

    @PostMapping("/start")
    public ResponseEntity<Map<String, Object>> startGenerator(
            @RequestBody(required = false) Map<String, Object> body) {

        int anomalyFreq = 20; // default every 20 events
        if (body != null && body.containsKey("anomalyFrequency")) {
            anomalyFreq = (int) body.get("anomalyFrequency");
        }

        generatorService.start(anomalyFreq);
        return ResponseEntity.ok(Map.of(
            "status", "started",
            "anomalyFrequency", anomalyFreq,
            "message", "Event generator started!"
        ));
    }

    @PostMapping("/stop")
    public ResponseEntity<Map<String, Object>> stopGenerator() {
        generatorService.stop();
        return ResponseEntity.ok(Map.of(
            "status", "stopped",
            "totalEvents", generatorService.getEventCount(),
            "message", "Event generator stopped!"
        ));
    }

    @PostMapping("/inject-anomaly")
    public ResponseEntity<Map<String, Object>> injectAnomaly() {
        generatorService.injectAnomaly();
        return ResponseEntity.ok(Map.of(
            "status", "injected",
            "message", "Manual anomaly injected!"
        ));
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus() {
        return ResponseEntity.ok(Map.of(
            "isRunning", generatorService.isRunning(),
            "totalEvents", generatorService.getEventCount()
        ));
    }
}