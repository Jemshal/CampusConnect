package com.campusconnect.service;

import com.campusconnect.dto.Forms.*;
import com.campusconnect.dto.Views.*;
import com.campusconnect.entity.*;
import com.campusconnect.enums.Role;
import com.campusconnect.repository.*;
import static com.campusconnect.exception.CampusException.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class Accounts {
    private final AccountRepository users;
    private final DepartmentRepository departments;
    private final Journal journal;
    private final PasswordEncoder encoder;

    public Accounts(AccountRepository users, DepartmentRepository departments, Journal journal, PasswordEncoder encoder) {
        this.users = users;
        this.departments = departments;
        this.journal = journal;
        this.encoder = encoder;
    }

    public Account require(String email, Role... roles) {
        Account account = users.findByEmail(normalize(email)).orElseThrow(() -> forbidden());
        if (!account.enabled || (roles.length > 0 && !java.util.List.of(roles).contains(account.role))) {
            throw forbidden();
        }
        return account;
    }

    public AccountView profile(String email) { return view(require(email)); }

    @Transactional
    public AccountView signup(Signup form) { return view(create(form, Role.STUDENT, true)); }

    @Transactional
    public AccountView createOrganizer(String actor, Signup form) {
        Account admin = require(actor, Role.ADMIN);
        Account account = create(form, Role.ORGANIZER, false);
        journal.audit(admin, "ORGANIZER_CREATED", "Account #" + account.id);
        return view(account);
    }

    private Account create(Signup form, Role role, boolean enabled) {
        String email = normalize(form.email());
        if (users.existsByEmail(email)) throw conflict("An account already uses that email address.");
        if (!form.password().equals(form.confirmPassword())) throw invalid("The two passwords must match.");
        if (form.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw invalid("Password exceeds BCrypt's 72-byte limit.");
        }
        Account account = new Account();
        account.name = form.name().strip();
        account.email = email;
        account.passwordHash = encoder.encode(form.password());
        account.department = activeDepartment(form.departmentId());
        account.role = role;
        account.enabled = enabled;
        account.interests = "";
        return users.save(account);
    }

    @Transactional
    public AccountView update(String email, Profile form) {
        Account account = require(email);
        account.name = form.name().strip();
        account.department = activeDepartment(form.departmentId());
        account.interests = form.interests() == null ? "" : form.interests().strip();
        return view(account);
    }

    @Transactional
    public AccountView setState(String email, long id, boolean enabled) {
        Account admin = require(email, Role.ADMIN);
        Account target = users.lock(id).orElseThrow(() -> missing("Account"));
        if (target.role == Role.ADMIN) throw forbidden();
        target.enabled = enabled;
        journal.audit(admin, enabled ? "ACCOUNT_ENABLED" : "ACCOUNT_DISABLED", "Account #" + id);
        return view(target);
    }

    public Slice<AccountView> list(String email, Role role, int page) {
        require(email, Role.ADMIN);
        if (role == Role.ADMIN) throw forbidden();
        return Slice.from(users.findByRoleOrderByName(role, ReadModels.page(page)).map(Accounts::view));
    }

    private Department activeDepartment(Long id) {
        Department department = departments.findById(id).orElseThrow(() -> missing("Department"));
        if (!department.active) throw invalid("Choose an active department.");
        return department;
    }

    public static String normalize(String value) { return value == null ? "" : value.strip().toLowerCase(Locale.ROOT); }

    private static AccountView view(Account account) {
        Department d = account.department;
        return new AccountView(account.id, account.name, account.email, account.role, d == null ? null : d.id,
                d == null ? "" : d.name, account.interests, account.enabled);
    }
}
