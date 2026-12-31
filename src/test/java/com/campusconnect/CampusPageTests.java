package com.campusconnect;

import com.campusconnect.config.CampusClock;
import com.campusconnect.controller.*;
import com.campusconnect.dto.Views.*;
import com.campusconnect.entity.Account;
import com.campusconnect.enums.*;
import com.campusconnect.repository.AccountRepository;
import com.campusconnect.security.SecurityConfig;
import com.campusconnect.service.*;
import com.campusconnect.service.Catalog.Kind;
import com.campusconnect.util.CertificatePdf;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({CampusPages.class, ManagementPages.class, AdminPages.class})
@Import(SecurityConfig.class)
class CampusPageTests {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 30, 9, 0);
    private static final String EMAIL = "student@example.test";
    @Autowired MockMvc mvc;
    @MockitoBean AccountRepository repository;
    @MockitoBean Accounts accounts;
    @MockitoBean Events events;
    @MockitoBean Participation participation;
    @MockitoBean Catalog catalog;
    @MockitoBean Bookings bookings;
    @MockitoBean Dashboards dashboards;
    @MockitoBean Journal journal;
    @MockitoBean CertificatePdf pdf;
    @MockitoBean CampusClock clock;

    @BeforeEach
    void fixture() {
        var event = new EventView(1L, "Java Workshop", "Learn Spring MVC", 1L, "Workshops", 1L, "Computer Science",
                null, "To be announced", "Organizer", NOW.plusDays(3), NOW.plusDays(3).plusHours(1), NOW.plusDays(2),
                20, 0, 20, Eligibility.ALL, true, false, "", EventStatus.APPROVED, null, Instant.EPOCH, Instant.EPOCH, "");
        var account = new Account();
        account.id = 1L;
        account.enabled = true;
        when(repository.findByEmail(EMAIL)).thenReturn(Optional.of(account));
        when(accounts.profile(EMAIL)).thenReturn(
                new AccountView(1L, "Maya", EMAIL, Role.STUDENT, 1L, "Computer Science", "", true));
        when(events.browse(anyString(), nullable(Long.class), nullable(Long.class), nullable(Boolean.class),
                nullable(EventStatus.class), anyInt())).thenReturn(new Slice<>(List.of(event), 0, 2, 14));
        when(events.detail(eq(1L), nullable(String.class))).thenReturn(event);
        when(catalog.list(Kind.DEPARTMENTS, true)).thenReturn(List.of(new Item(1L, "Computer Science", "", null, true)));
        when(catalog.list(Kind.CATEGORIES, true)).thenReturn(List.of(new Item(1L, "Workshops", "", null, true)));
        when(clock.now()).thenReturn(NOW);
        staff("organizer@example.test", Role.ORGANIZER);
        staff("admin@example.test", Role.ADMIN);
        when(events.managed(anyString(), nullable(EventStatus.class), anyInt()))
                .thenReturn(new Slice<>(List.of(event), 0, 1, 1));
        when(participation.metrics(anyString(), eq(1L))).thenReturn(new EventMetrics(0, 0, 0, 0, null));
        when(bookings.all(anyString(), anyInt())).thenReturn(new Slice<>(List.of(), 0, 0, 0));
        when(accounts.list(anyString(), any(Role.class), anyInt())).thenReturn(new Slice<>(List.of(), 0, 0, 0));
        when(journal.auditLog(anyInt())).thenReturn(new Slice<>(List.of(), 0, 0, 0));
        when(dashboards.get("admin@example.test")).thenReturn(new Dashboards.Dashboard(List.of(), List.of(), List.of(), List.of(), null));
    }

    @Test
    void publicPagesRenderEventsAndNavigation() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(content().string(containsString("Java Workshop")));
        mvc.perform(get("/events").param("q", "Java")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Apply filters"))).andExpect(content().string(containsString("Page 1 of 2")));
        mvc.perform(get("/events/1")).andExpect(status().isOk()).andExpect(content().string(containsString("Sign in to register")));
        mvc.perform(get("/register")).andExpect(status().isOk()).andExpect(content().string(containsString("Computer Science")));
        mvc.perform(get("/login")).andExpect(status().isOk()).andExpect(content().string(containsString("Sign in")));
        mvc.perform(get("/certificates/verify")).andExpect(status().isOk());
    }

    @Test
    void studentPagesRenderIdentityAndRegistrationAction() throws Exception {
        var student = user(EMAIL).roles("STUDENT");
        mvc.perform(get("/events/1").with(student)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Register for event")))
                .andExpect(content().string(containsString("My registrations")));
        mvc.perform(get("/profile").with(student)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Save profile")));
        mvc.perform(get("/student/registrations").with(student)).andExpect(status().isOk())
                .andExpect(content().string(containsString("You have not registered")));
        mvc.perform(get("/student/certificates").with(student)).andExpect(status().isOk());
    }

    @Test
    void organizerAndAdminWorkspacesRender() throws Exception {
        var organizer = user("organizer@example.test").roles("ORGANIZER");
        var admin = user("admin@example.test").roles("ADMIN");
        for (String path : List.of("/manage/events", "/manage/events/new", "/manage/events/1/edit", "/manage/events/1",
                "/manage/events/1/participants", "/manage/events/1/attendance", "/manage/events/1/bookings",
                "/manage/events/1/certificates", "/manage/events/1/results", "/manage/events/1/feedback")) {
            mvc.perform(get(path).with(organizer)).andExpect(status().isOk());
        }
        for (String path : List.of("/admin/approvals", "/admin/events", "/admin/users", "/admin/organizers",
                "/admin/organizers/new", "/admin/catalog/departments", "/admin/catalog/categories", "/admin/catalog/venues",
                "/admin/catalog/resources", "/admin/bookings", "/admin/reports", "/admin/audit")) {
            mvc.perform(get(path).with(admin)).andExpect(status().isOk());
        }
        mvc.perform(get("/admin/approvals").with(organizer)).andExpect(status().isForbidden());
    }

    private void staff(String email, Role role) {
        var account = new Account();
        account.id = 2L;
        account.enabled = true;
        when(repository.findByEmail(email)).thenReturn(Optional.of(account));
        when(accounts.profile(email)).thenReturn(new AccountView(
                2L, role.name(), email, role, 1L, "Computer Science", "", true));
    }
}
