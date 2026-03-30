package com.sentinelai.sentinelai_backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class GitHubEventService {

    private final EventService eventService;
    private final RestTemplate restTemplate;

    // Pull GitHub events every 60 seconds
    @Scheduled(fixedRate = 60000)
    public void fetchGitHubEvents() {
        try {
            String url = "https://api.github.com/events";
            List<Map> events = restTemplate.getForObject(url, List.class);

            if (events == null) return;

            log.info("Fetched {} GitHub events", events.size());

            // Process first 5 events only to avoid spam
            int limit = Math.min(5, events.size());
            for (int i = 0; i < limit; i++) {
                processGitHubEvent(events.get(i));
            }

        } catch (Exception e) {
            log.error("Error fetching GitHub events: {}", e.getMessage());
        }
    }

    private void processGitHubEvent(Map githubEvent) {
        String type = (String) githubEvent.get("type");
        Map actor = (Map) githubEvent.get("actor");
        String login = actor != null ? (String) actor.get("login") : "unknown";

        // Check if it's a push event with many commits
        boolean isAnomaly = false;
        int commitCount = 0;

        if ("PushEvent".equals(type)) {
            Map payload = (Map) githubEvent.get("payload");
            if (payload != null) {
                List commits = (List) payload.get("commits");
                commitCount = commits != null ? commits.size() : 0;
                // More than 10 commits at once = anomaly
                isAnomaly = commitCount > 10;
            }
        }

        Map<String, Object> event = new HashMap<>();
        event.put("eventType", "GITHUB_EVENT");
        event.put("source", "github");
        event.put("userId", "github_" + login);
        event.put("amount", String.valueOf(commitCount));
        event.put("location", isAnomaly ? "Unknown" : "GitHub");
        event.put("githubEventType", type);
        event.put("actor", login);

        if (isAnomaly) {
            log.warn("GitHub anomaly: {} pushed {} commits!", login, commitCount);
        }

        eventService.ingestEvent(event);
    }
}