package com.campusconnect.controller.api;

import com.campusconnect.dto.Forms.*;
import com.campusconnect.dto.Views.*;
import com.campusconnect.enums.*;
import com.campusconnect.service.*;
import com.campusconnect.service.Catalog.Kind;
import com.campusconnect.util.CertificatePdf;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class ApiController {
    private final Accounts accounts;
    private final Events events;
    private final Participation participation;
    private final Catalog catalog;
    private final Bookings bookings;
    private final Journal journal;
    private final Dashboards dashboards;
    private final CertificatePdf pdf;

    public ApiController(Accounts accounts, Events events, Participation participation, Catalog catalog,
                         Bookings bookings, Journal journal, Dashboards dashboards, CertificatePdf pdf) {
        this.accounts = accounts;
        this.events = events;
        this.participation = participation;
        this.catalog = catalog;
        this.bookings = bookings;
        this.journal = journal;
        this.dashboards = dashboards;
        this.pdf = pdf;
    }

    @PublicOperation
    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountView signup(@Valid @RequestBody Signup form) { return accounts.signup(form); }

    @PublicOperation
    @GetMapping("/auth/csrf")
    public Map<String, String> csrf(HttpServletRequest request) {
        CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        return Map.of("parameter", token.getParameterName(), "header", token.getHeaderName(), "token", token.getToken());
    }

    @GetMapping({"/auth", "/users/me"})
    public AccountView profile(Principal user) { return accounts.profile(user.getName()); }

    @PutMapping("/users/me")
    public AccountView profile(Principal user, @Valid @RequestBody Profile form) { return accounts.update(user.getName(), form); }

    @PublicOperation
    @GetMapping("/events")
    public Slice<EventView> browse(@RequestParam(required = false) String q, @RequestParam(required = false) Long category,
                                   @RequestParam(required = false) Long department, @RequestParam(required = false) Boolean interCollege,
                                   @RequestParam(required = false) EventStatus status, @RequestParam(defaultValue = "0") int page) {
        return events.browse(q, category, department, interCollege, status, page);
    }

    @PublicOperation
    @GetMapping("/events/{id}")
    public EventView event(Principal user, @PathVariable long id) { return events.detail(id, email(user)); }

    @GetMapping("/events/managed")
    public Slice<EventView> managed(Principal user, @RequestParam(required = false) EventStatus status,
                                    @RequestParam(defaultValue = "0") int page) {
        return events.managed(user.getName(), status, page);
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.CREATED)
    public EventView create(Principal user, @Valid @RequestBody EventForm form) { return events.save(user.getName(), null, form); }

    @PutMapping("/events/{id}")
    public EventView edit(Principal user, @PathVariable long id, @Valid @RequestBody EventForm form) {
        return events.save(user.getName(), id, form);
    }

    @PatchMapping("/events/{id}/status")
    public EventView transition(Principal user, @PathVariable long id, @Valid @RequestBody EventDecision form) {
        return events.transition(user.getName(), id, form);
    }

    @PostMapping(value = "/events/{id}/banner", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void banner(Principal user, @PathVariable long id, @RequestParam MultipartFile file) {
        events.updateBanner(user.getName(), id, file);
    }

    @GetMapping("/registrations")
    public List<RegistrationView> registrations(Principal user) { return participation.mine(user.getName()); }

    @PostMapping("/registrations/{eventId}")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationView register(Principal user, @PathVariable long eventId) {
        return participation.register(user.getName(), eventId);
    }

    @DeleteMapping("/registrations/{id}")
    public RegistrationView cancel(Principal user, @PathVariable long id) { return participation.cancel(user.getName(), id); }

    @GetMapping("/events/{id}/participants")
    public List<RegistrationView> participants(Principal user, @PathVariable long id) {
        return participation.participants(user.getName(), id);
    }

    @PatchMapping("/registrations/{eventId}/{id}")
    public RegistrationView decide(Principal user, @PathVariable long eventId, @PathVariable long id,
                                   @Valid @RequestBody RegistrationDecision form) {
        return participation.decide(user.getName(), eventId, id, form.status());
    }

    @GetMapping("/attendance")
    public List<RegistrationView> attendance(Principal user) {
        return participation.mine(user.getName()).stream().filter(r -> r.attended() != null).toList();
    }

    @PostMapping("/attendance/{event}/window")
    public CheckInWindow window(Principal user, @PathVariable long event, @Valid @RequestBody Window form) {
        return participation.openWindow(user.getName(), event, form.minutes());
    }

    @PostMapping("/attendance/{event}/check-in")
    public RegistrationView checkIn(Principal user, @PathVariable long event, @Valid @RequestBody CheckIn form) {
        return participation.checkIn(user.getName(), event, form.token());
    }

    @PutMapping("/attendance/{event}/{registration}")
    public RegistrationView mark(Principal user, @PathVariable long event, @PathVariable long registration,
                                 @Valid @RequestBody AttendanceForm form) {
        return participation.manualAttendance(user.getName(), event, registration, form.present());
    }

    @GetMapping("/events/{id}/metrics")
    public EventMetrics metrics(Principal user, @PathVariable long id) { return participation.metrics(user.getName(), id); }

    @GetMapping("/certificates")
    public List<CertificateView> certificates(Principal user) { return participation.certificates(user.getName()); }

    @PutMapping("/certificates/{event}/{registration}")
    public CertificateView issue(Principal user, @PathVariable long event, @PathVariable long registration) {
        return participation.issue(user.getName(), event, registration);
    }

    @GetMapping(value = "/certificates/{code}/download", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> download(Principal user, @PathVariable String code) {
        return pdf.download(participation.download(user.getName(), code));
    }

    @PublicOperation
    @GetMapping("/certificates/verify/{code}")
    public CertificateView verify(@PathVariable String code) { return participation.verify(code); }

    @GetMapping("/feedback/{event}")
    public List<FeedbackView> feedback(Principal user, @PathVariable long event) { return participation.feedback(user.getName(), event); }

    @PostMapping("/feedback/{event}")
    @ResponseStatus(HttpStatus.CREATED)
    public FeedbackView feedback(Principal user, @PathVariable long event, @Valid @RequestBody FeedbackForm form) {
        return participation.submitFeedback(user.getName(), event, form);
    }

    @PublicOperation
    @GetMapping("/events/{id}/results")
    public List<ResultView> results(Principal user, @PathVariable long id) { return participation.results(email(user), id); }

    @PutMapping("/results/{event}")
    public ResultView results(Principal user, @PathVariable long event, @Valid @RequestBody ResultForm form) {
        return participation.publish(user.getName(), event, form);
    }

    @GetMapping("/notifications")
    public Slice<Notice> notifications(Principal user, @RequestParam(defaultValue = "0") int page) {
        return journal.inbox(accounts.require(user.getName()).id, page);
    }

    @GetMapping("/notifications/unread")
    public Map<String, Long> unread(Principal user) { return Map.of("count", journal.unread(accounts.require(user.getName()).id)); }

    @PatchMapping("/notifications/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(Principal user, @PathVariable long id) { journal.read(accounts.require(user.getName()).id, id); }

    @PatchMapping("/notifications/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void readAll(Principal user) { journal.readAll(accounts.require(user.getName()).id); }

    @PublicOperation
    @GetMapping("/departments")
    public List<Item> departments() { return catalog.list(Kind.DEPARTMENTS, true); }

    @PublicOperation
    @GetMapping("/categories")
    public List<Item> categories() { return catalog.list(Kind.CATEGORIES, true); }

    @GetMapping("/venues")
    public List<Item> venues(Principal user) {
        accounts.require(user.getName(), Role.ORGANIZER, Role.ADMIN);
        return catalog.list(Kind.VENUES, true);
    }

    @GetMapping("/resources")
    public List<Item> resources(Principal user) {
        accounts.require(user.getName(), Role.ORGANIZER, Role.ADMIN);
        return catalog.list(Kind.RESOURCES, true);
    }

    @GetMapping("/bookings/event/{event}")
    public List<BookingView> bookings(Principal user, @PathVariable long event) { return bookings.forEvent(user.getName(), event); }

    @PostMapping("/bookings/event/{event}")
    @ResponseStatus(HttpStatus.CREATED)
    public BookingView booking(Principal user, @PathVariable long event, @Valid @RequestBody BookingForm form) {
        return bookings.request(user.getName(), event, form);
    }

    @PatchMapping("/bookings/{id}")
    public BookingView booking(Principal user, @PathVariable long id, @Valid @RequestBody BookingDecision form) {
        return bookings.decide(user.getName(), id, form.status());
    }

    @GetMapping("/admin/bookings")
    public Slice<BookingView> allBookings(Principal user, @RequestParam(defaultValue = "0") int page) {
        return bookings.all(user.getName(), page);
    }

    @GetMapping("/admin/users")
    public Slice<AccountView> accounts(Principal user, @RequestParam(defaultValue = "STUDENT") Role role,
                                      @RequestParam(defaultValue = "0") int page) { return accounts.list(user.getName(), role, page); }

    @PostMapping("/admin/organizers")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountView organizer(Principal user, @Valid @RequestBody Signup form) {
        return accounts.createOrganizer(user.getName(), form);
    }

    @PatchMapping("/admin/users/{id}")
    public AccountView state(Principal user, @PathVariable long id, @Valid @RequestBody AccountState form) {
        return accounts.setState(user.getName(), id, form.enabled());
    }

    @GetMapping("/admin/catalog/{kind}")
    public List<Item> catalog(@PathVariable Kind kind) { return catalog.list(kind, false); }

    @PostMapping("/admin/catalog/{kind}")
    @ResponseStatus(HttpStatus.CREATED)
    public Item createCatalog(Principal user, @PathVariable Kind kind, @Valid @RequestBody CatalogForm form) {
        return catalog.save(user.getName(), kind, null, form);
    }

    @PutMapping("/admin/catalog/{kind}/{id}")
    public Item updateCatalog(Principal user, @PathVariable Kind kind, @PathVariable long id, @Valid @RequestBody CatalogForm form) {
        return catalog.save(user.getName(), kind, id, form);
    }

    @GetMapping("/admin/audit")
    public Slice<Audit> audit(@RequestParam(defaultValue = "0") int page) { return journal.auditLog(page); }

    @GetMapping({"/dashboard", "/admin/reports"})
    public Dashboards.Dashboard dashboard(Principal user) { return dashboards.get(user.getName()); }

    private static String email(Principal user) { return user == null ? null : user.getName(); }
}
