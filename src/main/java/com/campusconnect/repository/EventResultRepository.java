package com.campusconnect.repository;

import com.campusconnect.entity.EventResult;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface EventResultRepository extends JpaRepository<EventResult, Long> {
    List<EventResult> findByEventIdOrderByPosition(Long event);
    Optional<EventResult> findByEventIdAndPosition(Long event, int position);
}
