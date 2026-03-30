package com.sentinelai.sentinelai_backend.repository;

import com.sentinelai.sentinelai_backend.model.Event;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface EventRepository extends JpaRepository<Event, Long> {
    Event findByEventId(String eventId);

    List<Event> findTop10ByUserIdOrderByCreatedAtDesc(String userId);
}