package com.campusconnect.repository;

import com.campusconnect.entity.Account;
import org.springframework.data.jpa.repository.*;
import com.campusconnect.enums.*;
import org.springframework.data.domain.*;
import java.util.*;
import jakarta.persistence.LockModeType;

public interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByEmail(String email);
    boolean existsByEmail(String email);
    long countByRole(Role role);
    Page<Account> findByRoleOrderByName(Role role, Pageable page);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from Account item where item.id = :id")
    Optional<Account> lock(Long id);
}
