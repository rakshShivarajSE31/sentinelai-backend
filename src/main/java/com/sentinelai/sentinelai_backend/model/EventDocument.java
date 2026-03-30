package com.sentinelai.sentinelai_backend.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.LocalDateTime;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "raw_events")

public class EventDocument {

    @Id
    private String id;

    private String eventId;
    private String eventType;
    private String source;
    private String userId;
    private Map<String, Object> data;
    private LocalDateTime createdAt;
    
}
