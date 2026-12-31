package com.campusconnect.repository;

import com.campusconnect.entity.Booking;
import org.springframework.data.jpa.repository.*;
import com.campusconnect.enums.*;
import java.time.*;
import org.springframework.data.domain.*;
import java.util.*;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    List<Booking> findByEventIdOrderByStartsAt(Long event);
    Page<Booking> findAllByOrderByCreatedAtDesc(Pageable page);
    boolean existsByVenueIdAndStatusAndStartsAtLessThanAndEndsAtGreaterThan(Long venue, BookingStatus status,
                                                                            LocalDateTime end, LocalDateTime start);
    boolean existsByResourceIdAndStatusAndStartsAtLessThanAndEndsAtGreaterThan(Long resource, BookingStatus status,
                                                                               LocalDateTime end, LocalDateTime start);
}
