package com.campusconnect.repository;

import com.campusconnect.entity.Attendance;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {
    Optional<Attendance> findByRegistrationId(Long registration);
    long countByPresentTrue();
    long countByRegistrationEventIdAndPresentTrue(Long event);
}
