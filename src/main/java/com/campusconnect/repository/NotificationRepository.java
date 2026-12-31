package com.campusconnect.repository;

import com.campusconnect.entity.Notification;
import org.springframework.data.jpa.repository.*;
import java.time.*;
import org.springframework.data.domain.*;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    Page<Notification> findByRecipientIdOrderByCreatedAtDesc(Long recipient, Pageable page);
    long countByRecipientIdAndReadFlagFalse(Long recipient);
    boolean existsByDedupeKey(String dedupeKey);
    @Modifying
    @Query("update Notification n set n.readFlag = true, n.updatedAt = :time where n.recipient.id = :recipient and n.readFlag = false")
    int markAll(Long recipient, Instant time);
}
