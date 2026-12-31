package com.campusconnect.repository;

import com.campusconnect.entity.Department;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface DepartmentRepository extends JpaRepository<Department, Long> {
    List<Department> findAllByOrderByName();
    Optional<Department> findByName(String name);
}
