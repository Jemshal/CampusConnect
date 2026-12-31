package com.campusconnect.repository;

import com.campusconnect.entity.Category;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findAllByOrderByName();
    Optional<Category> findByName(String name);
}
