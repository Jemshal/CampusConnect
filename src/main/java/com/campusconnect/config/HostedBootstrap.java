package com.campusconnect.config;

import com.campusconnect.entity.Account;
import com.campusconnect.entity.Category;
import com.campusconnect.entity.Department;
import com.campusconnect.enums.Role;
import com.campusconnect.repository.AccountRepository;
import com.campusconnect.repository.CategoryRepository;
import com.campusconnect.repository.DepartmentRepository;
import com.campusconnect.service.Accounts;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("hosted")
public class HostedBootstrap implements ApplicationRunner {
    private final DepartmentRepository departments;
    private final CategoryRepository categories;
    private final AccountRepository users;
    private final PasswordEncoder encoder;
    private final Validator validator;
    private final String adminEmail;
    private final String adminPassword;

    public HostedBootstrap(DepartmentRepository departments, CategoryRepository categories, AccountRepository users,
                           PasswordEncoder encoder, Validator validator,
                           @Value("${campus.hosted-admin-email}") String adminEmail,
                           @Value("${campus.hosted-admin-password}") String adminPassword) {
        this.departments = departments;
        this.categories = categories;
        this.users = users;
        this.encoder = encoder;
        this.validator = validator;
        this.adminEmail = Accounts.normalize(adminEmail);
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Department department = departments.findByName("Computer Science").orElseGet(() -> {
            Department entry = new Department();
            entry.name = "Computer Science";
            return departments.save(entry);
        });
        for (String name : List.of("Hackathons", "Workshops", "Seminars", "Technical competitions", "Cultural events",
                "Sports", "Career development", "Other events")) {
            if (categories.findByName(name).isEmpty()) {
                Category entry = new Category();
                entry.name = name;
                categories.save(entry);
            }
        }
        if (adminEmail.isBlank() && adminPassword.isBlank()) return;
        if (adminEmail.isBlank() || adminEmail.length() > 180 || !validator.validate(new AdminEmail(adminEmail)).isEmpty()
                || adminPassword.length() < 16 || adminPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Configure a valid CAMPUS_ADMIN_EMAIL and a CAMPUS_ADMIN_PASSWORD of at least 16 characters and at most 72 UTF-8 bytes.");
        }
        var existing = users.findByEmail(adminEmail);
        if (existing.isPresent()) {
            if (existing.get().role != Role.ADMIN) {
                throw new IllegalStateException("The configured administrator email belongs to an existing non-administrator account.");
            }
            return;
        }
        Account admin = new Account();
        admin.name = "Campus Administrator";
        admin.email = adminEmail;
        admin.passwordHash = encoder.encode(adminPassword);
        admin.role = Role.ADMIN;
        admin.department = department;
        admin.interests = "";
        users.save(admin);
    }

    private record AdminEmail(@Email String value) {}
}
