package com.campusconnect.repository;

import com.campusconnect.entity.Registration;
import org.springframework.data.jpa.repository.*;
import com.campusconnect.enums.*;
import java.util.*;

public interface RegistrationRepository extends JpaRepository<Registration, Long> {
    @Query("select r.event.id from Registration r where r.id = :id and r.student.id = :student")
    Optional<Long> findOwnedEventId(long id, long student);

    Optional<Registration> findByStudentIdAndEventId(Long student, Long event);
    List<Registration> findByStudentIdOrderByCreatedAtDesc(Long student);
    List<Registration> findByEventIdOrderByCreatedAt(Long event);
    long countByEventIdAndStatusIn(Long event, Collection<RegistrationStatus> statuses);
    @Query("select r.event.department.name, count(r) from Registration r where r.status = :status group by r.event.department.name order by r.event.department.name")
    List<Object[]> countByDepartment(RegistrationStatus status);
}
