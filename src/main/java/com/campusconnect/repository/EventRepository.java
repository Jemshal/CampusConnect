package com.campusconnect.repository;

import com.campusconnect.entity.Event;
import org.springframework.data.jpa.repository.*;
import com.campusconnect.enums.*;
import java.time.*;
import org.springframework.data.domain.*;
import java.util.*;
import jakarta.persistence.LockModeType;

public interface EventRepository extends JpaRepository<Event, Long> {
    @Query("""
    select e from Event e where e.status in :statuses
    and (:search = '' or lower(e.title) like lower(concat('%', :search, '%')))
    and (:category is null or e.category.id = :category)
    and (:department is null or e.department.id = :department)
    and (:interCollege is null or e.interCollege = :interCollege)
    """)
    Page<Event> browse(Collection<EventStatus> statuses, String search, Long category, Long department,
                       Boolean interCollege, Pageable page);
    Page<Event> findByOrganizerId(Long organizer, Pageable page);
    List<Event> findByOrganizerId(Long organizer);
    long countByStatus(EventStatus status);
    long countByStatusAndStartsAtAfter(EventStatus status, LocalDateTime now);
    long countByStatusAndEndsAtAfter(EventStatus status, LocalDateTime now);
    List<Event> findByStartsAtGreaterThanEqualAndStartsAtLessThan(LocalDateTime first, LocalDateTime last);
    List<Event> findByStatusAndStartsAtBetween(EventStatus status, LocalDateTime first, LocalDateTime last);
    List<Event> findByStatusAndDeadlineBetween(EventStatus status, LocalDateTime first, LocalDateTime last);
    Optional<Event> findByTitle(String title);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from Event item where item.id = :id")
    Optional<Event> lock(Long id);
}
