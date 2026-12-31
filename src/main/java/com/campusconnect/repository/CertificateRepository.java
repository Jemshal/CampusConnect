package com.campusconnect.repository;

import com.campusconnect.entity.Certificate;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface CertificateRepository extends JpaRepository<Certificate, Long> {
    Optional<Certificate> findByRegistrationId(Long registration);
    Optional<Certificate> findByCode(String code);
    List<Certificate> findByRegistrationStudentIdOrderByCreatedAtDesc(Long student);
}
