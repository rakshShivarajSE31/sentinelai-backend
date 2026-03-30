package com.sentinelai.sentinelai_backend.service;

import com.sentinelai.sentinelai_backend.model.BaselinePattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class RedisBaselineService {

    private final RedisTemplate<String, BaselinePattern> redisTemplate;
    private static final String KEY_PREFIX = "baseline:";
    private static final long TTL_DAYS = 30;

    // Get baseline for entity — create default if not exists
    public BaselinePattern getBaseline(String entityId) {
        String key = KEY_PREFIX + entityId;
        BaselinePattern baseline = redisTemplate.opsForValue().get(key);
        if (baseline == null) {
            baseline = createDefaultBaseline(entityId);
            saveBaseline(entityId, baseline);
            log.info("Created new baseline for entity: {}", entityId);
        }
        return baseline;
    }

    // Save baseline to Redis with 30 day TTL
    public void saveBaseline(String entityId, BaselinePattern baseline) {
        String key = KEY_PREFIX + entityId;
        redisTemplate.opsForValue().set(key, baseline, TTL_DAYS, TimeUnit.DAYS);
    }

    // Update baseline after normal event
    public void updateBaseline(String entityId, Double amount, 
                                String location, Integer hour) {
        BaselinePattern baseline = getBaseline(entityId);

        // Update amount patterns
        if (amount != null && amount > 0) {
            double currentAvg = baseline.getAvgAmount() != null ? 
                                baseline.getAvgAmount() : amount;
            int count = baseline.getEventCount() != null ? 
                        baseline.getEventCount() : 1;
            baseline.setAvgAmount((currentAvg * count + amount) / (count + 1));
            baseline.setMaxAmount(Math.max(
                baseline.getMaxAmount() != null ? baseline.getMaxAmount() : 0, 
                amount));
            baseline.setMinAmount(Math.min(
                baseline.getMinAmount() != null ? 
                baseline.getMinAmount() : amount, amount));
        }

        // Update location patterns
        if (location != null && !location.isEmpty()) {
            List<String> locations = baseline.getKnownLocations();
            if (locations == null) locations = new ArrayList<>();
            if (!locations.contains(location) && locations.size() < 10) {
                locations.add(location);
                baseline.setKnownLocations(locations);
            }
        }

        // Update metadata
        baseline.setEventCount(
            baseline.getEventCount() != null ? 
            baseline.getEventCount() + 1 : 1);
        baseline.setLastSeen(LocalDateTime.now());

        saveBaseline(entityId, baseline);
        log.info("Updated baseline for entity: {}", entityId);
    }

    // Delete baseline
    public void deleteBaseline(String entityId) {
        redisTemplate.delete(KEY_PREFIX + entityId);
        log.info("Deleted baseline for entity: {}", entityId);
    }

    // Create default baseline for new entity
    private BaselinePattern createDefaultBaseline(String entityId) {
        BaselinePattern baseline = new BaselinePattern();
        baseline.setEntityId(entityId);
        baseline.setAvgAmount(100.0);
        baseline.setMaxAmount(500.0);
        baseline.setMinAmount(1.0);
        baseline.setNormalDeviation(50.0);
        baseline.setActiveHourStart(9);
        baseline.setActiveHourEnd(18);
        baseline.setKnownLocations(new ArrayList<>());
        baseline.setDailyFrequency(3.0);
        baseline.setEventCount(0);
        baseline.setCreatedAt(LocalDateTime.now());
        baseline.setLastSeen(LocalDateTime.now());
        return baseline;
    }
}