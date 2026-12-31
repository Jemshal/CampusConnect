package com.campusconnect.repository;

import com.campusconnect.entity.Feedback;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface FeedbackRepository extends JpaRepository<Feedback, Long> {
    Optional<Feedback> findByRegistrationId(Long registration);
    List<Feedback> findByRegistrationEventIdOrderByCreatedAtDesc(Long event);
    @Query("select avg(f.rating) from Feedback f where f.registration.event.id = :event")
    Double averageForEvent(Long event);
}
