package com.campusconnect.repository;

import com.campusconnect.entity.Resource;
import org.springframework.data.jpa.repository.*;
import java.util.*;
import jakarta.persistence.LockModeType;

public interface ResourceRepository extends JpaRepository<Resource, Long> {
    List<Resource> findAllByOrderByName();
    Optional<Resource> findByName(String name);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from Resource item where item.id = :id")
    Optional<Resource> lock(Long id);
}
