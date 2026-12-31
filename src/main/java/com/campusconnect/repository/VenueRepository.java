package com.campusconnect.repository;

import com.campusconnect.entity.Venue;
import org.springframework.data.jpa.repository.*;
import java.util.*;
import jakarta.persistence.LockModeType;

public interface VenueRepository extends JpaRepository<Venue, Long> {
    List<Venue> findAllByOrderByName();
    Optional<Venue> findByName(String name);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from Venue item where item.id = :id")
    Optional<Venue> lock(Long id);
}
