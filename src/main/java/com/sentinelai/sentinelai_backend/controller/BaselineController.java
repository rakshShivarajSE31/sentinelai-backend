package com.sentinelai.sentinelai_backend.controller;

import com.sentinelai.sentinelai_backend.model.BaselinePattern;
import com.sentinelai.sentinelai_backend.service.RedisBaselineService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/baselines")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class BaselineController {

    private final RedisBaselineService redisBaselineService;

    @GetMapping("/{entityId}")
    public ResponseEntity<BaselinePattern> getBaseline(
            @PathVariable String entityId) {
        BaselinePattern baseline = redisBaselineService.getBaseline(entityId);
        return ResponseEntity.ok(baseline);
    }

    @DeleteMapping("/{entityId}")
    public ResponseEntity<Map<String, Object>> deleteBaseline(
            @PathVariable String entityId) {
        redisBaselineService.deleteBaseline(entityId);
        return ResponseEntity.ok(Map.of(
            "message", "Baseline deleted for " + entityId,
            "entityId", entityId
        ));
    }
}