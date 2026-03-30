package com.sentinelai.sentinelai_backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AlphaVantageService {

    private final EventService eventService;

    @Value("${alphavantage.api.key}")
    private String apiKey;

    private final RestTemplate restTemplate;

    // Previous prices to detect drops
    private Map<String, Double> previousPrices = new HashMap<>();

    private static final String[] SYMBOLS = {"AAPL", "TSLA", "MSFT"};

    // Pull stock prices every 60 seconds
    @Scheduled(fixedRate = 60000)
    public void fetchStockPrices() {
        for (String symbol : SYMBOLS) {
            try {
                fetchPrice(symbol);
            } catch (Exception e) {
                log.error("Error fetching stock price for {}: {}", symbol, e.getMessage());
            }
        }
    }

    private void fetchPrice(String symbol) {
        String url = "https://www.alphavantage.co/query?function=GLOBAL_QUOTE" +
                     "&symbol=" + symbol +
                     "&apikey=" + apiKey;

        Map response = restTemplate.getForObject(url, Map.class);
        if (response == null) return;

        Map globalQuote = (Map) response.get("Global Quote");
        if (globalQuote == null) return;

        String priceStr = (String) globalQuote.get("05. price");
        String changePercentStr = (String) globalQuote.get("10. change percent");

        if (priceStr == null) return;

        double price = Double.parseDouble(priceStr);
        double changePercent = 0;

        if (changePercentStr != null) {
            changePercent = Double.parseDouble(
                changePercentStr.replace("%", "").trim());
        }

        log.info("Stock {}: ${} ({}%)", symbol, price, changePercent);

        // Create event for this stock price
        Map<String, Object> event = new HashMap<>();
        event.put("eventType", "STOCK_PRICE");
        event.put("source", "alpha_vantage");
        event.put("userId", "stock_" + symbol);
        event.put("amount", String.valueOf(price));
        event.put("location", "NYSE");
        event.put("symbol", symbol);
        event.put("changePercent", String.valueOf(changePercent));

        // If price dropped more than 3% — it's an anomaly!
        if (Math.abs(changePercent) > 3.0) {
            event.put("location", "Unknown"); // triggers location anomaly score
            log.warn("Stock anomaly detected: {} dropped {}%", 
                symbol, changePercent);
        }

        eventService.ingestEvent(event);
        previousPrices.put(symbol, price);
    }
}