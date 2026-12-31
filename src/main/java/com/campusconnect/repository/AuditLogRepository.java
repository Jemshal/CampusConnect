package com.campusconnect.repository;

import com.campusconnect.entity.AuditLog;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    Page<AuditLog> findAllByOrderByCreatedAtDesc(Pageable page);
}
