package com.sentinelai.sentinelai_backend.controller;

import com.sentinelai.sentinelai_backend.model.EventDocument;
import com.sentinelai.sentinelai_backend.repository.EventDocumentRepository;
import com.sentinelai.sentinelai_backend.service.EventService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

import com.sentinelai.sentinelai_backend.repository.EventDocumentRepository;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class EventController {

    private final EventService eventService;

    private final EventDocumentRepository eventDocumentRepository;

    @PostMapping("/ingest")
    public ResponseEntity<Map<String, Object>> ingestEvent(@RequestBody Map<String, Object> payload) {
        log.info("Received event: {}", payload);
        EventDocument event = eventService.ingestEvent(payload);
        return ResponseEntity.ok(Map.of(
            "eventId", event.getEventId(),
            "status", "RECEIVED",
            "message", "Event received successfully"
        ));
    }

    @GetMapping
    public ResponseEntity<List<EventDocument>> getAllEvents() {
        return ResponseEntity.ok(eventDocumentRepository.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<EventDocument> getEventById(@PathVariable String id) {
        return eventDocumentRepository.findById(id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }    

    @GetMapping("/anomalies")
    public ResponseEntity<List<EventDocument>> getAnomalies() {
        List<EventDocument> all = eventDocumentRepository.findAll();
        List<EventDocument> anomalies = all.stream()
            .filter(e -> e.getData() != null && 
                    "Unknown".equals(e.getData().get("location")))
            .collect(java.util.stream.Collectors.toList());
        return ResponseEntity.ok(anomalies);
    }


}