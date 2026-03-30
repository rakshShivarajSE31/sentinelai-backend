package com.sentinelai.sentinelai_backend.repository;

import com.sentinelai.sentinelai_backend.model.EventDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface EventDocumentRepository extends MongoRepository<EventDocument, String> {
    EventDocument findByEventId(String eventId);
}