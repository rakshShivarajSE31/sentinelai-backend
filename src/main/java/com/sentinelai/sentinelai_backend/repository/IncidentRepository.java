package com.sentinelai.sentinelai_backend.repository;

import com.sentinelai.sentinelai_backend.model.Incident;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IncidentRepository extends JpaRepository<Incident, Long> {

    // Find incident by event ID
    Incident findByEventId(String eventId);

    // Find all unresolved incidents
    List<Incident> findByResolvedFalse();

    // Find incidents by severity
    List<Incident> findBySeverityOrderByCreatedAtDesc(String severity);

    // Find last 10 incidents — for dashboard
    List<Incident> findTop10ByOrderByCreatedAtDesc();

    // Find incidents by userId
    List<Incident> findByUserIdOrderByCreatedAtDesc(String userId);
}