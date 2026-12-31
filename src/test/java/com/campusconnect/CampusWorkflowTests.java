package com.campusconnect;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.campusconnect.config.CampusClock;
import com.campusconnect.dto.Forms.*;
import com.campusconnect.enums.*;
import com.campusconnect.exception.CampusException;
import com.campusconnect.repository.*;
import com.campusconnect.service.*;
import com.campusconnect.service.Catalog.Kind;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=update", "springdoc.api-docs.enabled=true",
        "springdoc.swagger-ui.enabled=true", "spring.task.scheduling.enabled=false"})
@EnabledIfEnvironmentVariable(named = "CAMPUS_TEST_DB_URL", matches = ".+")
class CampusWorkflowTests {
    private static final String PASSWORD = "Campus Test Password 34";
    @Autowired Accounts accounts;
    @Autowired AccountRepository accountRepository;
    @Autowired Catalog catalog;
    @Autowired DepartmentRepository departments;
    @Autowired EventRepository eventRepository;
    @Autowired Events events;
    @Autowired Participation participation;
    @Autowired Bookings bookings;
    @Autowired CampusClock clock;
    @Autowired WebApplicationContext context;
    @Autowired org.springframework.security.crypto.password.PasswordEncoder encoder;
    private MockMvc mvc;
    private String admin;
    private String organizer;
    private String competitor;
    private String student;
    private String secondStudent;
    private Long department;
    private Long category;

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        String url = System.getenv("CAMPUS_TEST_DB_URL");
        if (url == null || !url.matches("jdbc:mysql://[^/]+/campusconnect_test(?:\\?.*)?")) {
            throw new IllegalStateException("A dedicated campusconnect_test MySQL schema is required.");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> java.util.Objects.requireNonNullElse(System.getenv("CAMPUS_TEST_DB_USER"), "root"));
        registry.add("spring.datasource.password", () -> java.util.Objects.requireNonNullElse(System.getenv("CAMPUS_TEST_DB_PASSWORD"), ""));
    }

    @BeforeEach
    void fixture() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String suffix = UUID.randomUUID().toString().substring(0, 10);
        var d = new com.campusconnect.entity.Department();
        d.name = "Science " + suffix;
        department = departments.save(d).id;
        var account = new com.campusconnect.entity.Account();
        account.name = "Admin";
        account.email = "admin." + suffix + "@example.test";
        account.role = Role.ADMIN;
        account.passwordHash = encoder.encode(PASSWORD);
        account.department = d;
        account.interests = "";
        admin = accountRepository.save(account).email;
        category = catalog.save(admin, Kind.CATEGORIES, null, new CatalogForm("Workshops " + suffix, "", null, true)).id();
        organizer = organizer("organizer." + suffix);
        competitor = organizer("other." + suffix);
        student = accounts.signup(signup("student." + suffix)).email();
        secondStudent = accounts.signup(signup("student2." + suffix)).email();
    }

    @Test
    void registrationLoginRolesAndApiValidation() throws Exception {
        assertEquals(Role.STUDENT, accounts.profile(student).role());
        assertThrows(CampusException.class, () -> accounts.signup(signup(student.split("@")[0])));
        assertNotEquals(PASSWORD, accountRepository.findByEmail(student).orElseThrow().passwordHash);
        MockHttpSession session = login(student);
        mvc.perform(get("/dashboard").session(session)).andExpect(status().isOk()).andExpect(content().string(
                org.hamcrest.Matchers.containsString("Certificates")));
        mvc.perform(get("/admin/users").session(session)).andExpect(status().isForbidden());
        mvc.perform(post("/api/events").session(session).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/events").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/v3/api-docs").session(session)).andExpect(status().isOk());
        mvc.perform(get("/swagger-ui/index.html").session(session)).andExpect(status().isOk());
        mvc.perform(get("/register")).andExpect(status().isOk());
        mvc.perform(get("/")).andExpect(status().isOk());
        mvc.perform(get("/events")).andExpect(status().isOk());
        mvc.perform(get("/certificates/verify")).andExpect(status().isOk());
        accounts.setState(admin, accounts.profile(student).id(), false);
        mvc.perform(get("/api/users/me").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void studentCannotElevateRoleThroughRegistration() throws Exception {
        String email = "public." + UUID.randomUUID() + "@example.test";
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"New Student","email":"%s","password":"%s","confirmPassword":"%s",
                         "departmentId":%d,"role":"ADMIN","enabled":true}
                        """.formatted(email, PASSWORD, PASSWORD, department)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void reviewCapacityDuplicateAndDeadline() {
        long event = event(1, false, null);
        assertThrows(CampusException.class, () -> events.transition(competitor, event,
                new EventDecision(EventStatus.PENDING_APPROVAL, "")));
        publish(event);
        var registration = participation.register(student, event);
        assertEquals(RegistrationStatus.CONFIRMED, registration.status());
        assertThrows(CampusException.class, () -> participation.register(student, event));
        assertThrows(CampusException.class, () -> participation.register(secondStudent, event));
        participation.cancel(student, registration.id());
        var editable = eventRepository.findById(event).orElseThrow();
        editable.deadline = clock.now().minusMinutes(1);
        eventRepository.save(editable);
        assertThrows(CampusException.class, () -> participation.register(secondStudent, event));
    }

    @Test
    void concurrentRegistrationCannotOverbookLastSeat() throws Exception {
        long event = event(1, false, null);
        publish(event);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        try {
            Future<Boolean> first = pool.submit(() -> tryRegister(student, event, ready, go));
            Future<Boolean> second = pool.submit(() -> tryRegister(secondStudent, event, ready, go));
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            go.countDown();
            assertNotEquals(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
            assertEquals(1, events.detail(event, null).registered());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void attendanceCertificationResultsAndFeedback() throws Exception {
        long event = event(5, true, null);
        publish(event);
        var registration = participation.register(student, event);
        assertEquals(RegistrationStatus.PENDING, registration.status());
        participation.decide(organizer, event, registration.id(), RegistrationStatus.CONFIRMED);
        moveEvent(event, false);
        assertThrows(CampusException.class, () -> participation.openWindow(competitor, event, 15));
        var window = participation.openWindow(organizer, event, 15);
        assertThrows(CampusException.class, () -> participation.checkIn(secondStudent, event, window.token()));
        assertThrows(CampusException.class, () -> participation.checkIn(student, event, "invalid"));
        assertTrue(participation.checkIn(student, event, window.token()).attended());
        assertTrue(participation.checkIn(student, event, window.token()).attended());
        assertThrows(CampusException.class, () -> participation.issue(organizer, event, registration.id()));
        moveEvent(event, true);
        events.transition(organizer, event, new EventDecision(EventStatus.COMPLETED, ""));
        var certificate = participation.issue(organizer, event, registration.id());
        assertEquals(certificate.code(), participation.issue(organizer, event, registration.id()).code());
        assertThrows(CampusException.class, () -> participation.download(secondStudent, certificate.code()));
        assertThrows(CampusException.class, () -> participation.manualAttendance(organizer, event, registration.id(), false));
        assertEquals(5, participation.submitFeedback(student, event, new FeedbackForm(5, "Useful")).rating());
        assertThrows(CampusException.class, () -> participation.submitFeedback(student, event, new FeedbackForm(5, "")));
        participation.publish(organizer, event, new ResultForm("Maya", 1, "Best project"));
        assertEquals("Maya", participation.results(null, event).get(0).winner());

        MockHttpSession signedIn = login(student);
        mvc.perform(get("/student/certificates/" + certificate.code() + "/download").session(signedIn))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF));
        mvc.perform(get("/certificates/verify/" + certificate.code())).andExpect(status().isOk());
        mvc.perform(get("/events/" + event).session(signedIn)).andExpect(status().isOk());
        MockHttpSession manager = login(organizer);
        for (String section : new String[]{"", "/participants", "/attendance", "/certificates", "/bookings", "/results", "/feedback"}) {
            mvc.perform(get("/manage/events/" + event + section).session(manager)).andExpect(status().isOk());
        }
    }

    @Test
    void overlappingVenueAndExclusiveResourceBookingsConflict() {
        String suffix = UUID.randomUUID().toString().substring(0, 10);
        Long venue = catalog.save(admin, Kind.VENUES, null, new CatalogForm("Lab " + suffix, "Block A", 50, true)).id();
        Long resource = catalog.save(admin, Kind.RESOURCES, null, new CatalogForm("Projector " + suffix, "", null, true)).id();
        long first = event(10, false, venue);
        long second = event(10, false, venue);
        publish(first);
        events.transition(organizer, second, new EventDecision(EventStatus.PENDING_APPROVAL, ""));
        assertThrows(CampusException.class, () -> events.transition(admin, second, new EventDecision(EventStatus.APPROVED, "")));
        var e = events.detail(first, organizer);
        BookingForm form = new BookingForm(null, resource, e.startsAt().minusMinutes(30), e.endsAt().plusMinutes(30));
        var one = bookings.request(organizer, first, form);
        var two = bookings.request(organizer, second, form);
        bookings.decide(admin, one.id(), BookingStatus.CONFIRMED);
        assertThrows(CampusException.class, () -> bookings.decide(admin, two.id(), BookingStatus.CONFIRMED));
    }

    private MockHttpSession login(String email) throws Exception {
        return (MockHttpSession) mvc.perform(post("/login").with(csrf()).param("email", email).param("password", PASSWORD))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/dashboard"))
                .andReturn().getRequest().getSession(false);
    }

    private Signup signup(String localPart) {
        return new Signup(localPart, localPart + "@example.test", PASSWORD, PASSWORD, department);
    }

    private String organizer(String localPart) {
        var account = accounts.createOrganizer(admin, signup(localPart));
        assertFalse(account.enabled());
        accounts.setState(admin, account.id(), true);
        return account.email();
    }

    private long event(int capacity, boolean approval, Long venue) {
        LocalDateTime start = clock.now().toLocalDate().plusDays(4).atTime(10, 0);
        return events.save(organizer, null, new EventForm("Workshop " + UUID.randomUUID(), "Introductory workshop",
                category, department, venue, start, start.plusHours(2), start.minusDays(1), capacity,
                Eligibility.ALL, true, approval, "")).id();
    }

    private void publish(long id) {
        events.transition(organizer, id, new EventDecision(EventStatus.PENDING_APPROVAL, ""));
        events.transition(admin, id, new EventDecision(EventStatus.APPROVED, "Ready"));
    }

    private void moveEvent(long id, boolean ended) {
        var event = eventRepository.findById(id).orElseThrow();
        event.startsAt = clock.now().minusHours(2);
        event.endsAt = ended ? clock.now().minusMinutes(1) : clock.now().plusMinutes(30);
        event.deadline = event.startsAt.minusDays(1);
        eventRepository.save(event);
    }

    private boolean tryRegister(String email, long id, CountDownLatch ready, CountDownLatch go) throws InterruptedException {
        ready.countDown();
        assertTrue(go.await(10, TimeUnit.SECONDS));
        try {
            participation.register(email, id);
            return true;
        } catch (CampusException exception) {
            assertEquals(HttpStatus.CONFLICT, exception.status());
            return false;
        }
    }
}
