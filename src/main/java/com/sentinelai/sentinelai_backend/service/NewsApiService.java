package com.sentinelai.sentinelai_backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class NewsApiService {

    private final EventService eventService;

    @Value("${newsapi.api.key}")
    private String apiKey;

    private final RestTemplate restTemplate;

    // Keywords that indicate a news anomaly
    private static final String[] ANOMALY_KEYWORDS = {
        "crash", "fraud", "breach", "emergency", 
        "hack", "collapse", "crisis", "attack"
    };

    // Pull news every 30 minutes
    @Scheduled(fixedRate = 1800000)
    public void fetchNews() {
        try {
            String url = "https://newsapi.org/v2/top-headlines" +
                         "?category=business" +
                         "&language=en" +
                         "&apiKey=" + apiKey;

            Map response = restTemplate.getForObject(url, Map.class);
            if (response == null) return;

            List<Map> articles = (List<Map>) response.get("articles");
            if (articles == null) return;

            log.info("Fetched {} news articles", articles.size());

            for (Map article : articles) {
                processArticle(article);
            }

        } catch (Exception e) {
            log.error("Error fetching news: {}", e.getMessage());
        }
    }

    private void processArticle(Map article) {
        String title = (String) article.get("title");
        if (title == null) return;

        boolean isAnomaly = containsAnomalyKeyword(title);

        Map<String, Object> event = new HashMap<>();
        event.put("eventType", "NEWS_EVENT");
        event.put("source", "newsapi");
        event.put("userId", "news_monitor");
        event.put("amount", "0");
        event.put("location", isAnomaly ? "Unknown" : "New York");
        event.put("headline", title);
        event.put("isBreaking", String.valueOf(isAnomaly));

        if (isAnomaly) {
            log.warn("News anomaly detected: {}", title);
        }

        eventService.ingestEvent(event);
    }

    private boolean containsAnomalyKeyword(String title) {
        String lowerTitle = title.toLowerCase();
        for (String keyword : ANOMALY_KEYWORDS) {
            if (lowerTitle.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}