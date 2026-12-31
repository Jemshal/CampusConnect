package com.campusconnect.service;

import com.campusconnect.config.CampusClock;
import com.campusconnect.dto.Forms.*;
import com.campusconnect.dto.Views.*;
import com.campusconnect.entity.*;
import com.campusconnect.enums.*;
import com.campusconnect.repository.*;
import static com.campusconnect.enums.EventStatus.*;
import static com.campusconnect.enums.RegistrationStatus.*;
import static com.campusconnect.exception.CampusException.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class Participation {
    private final Events events;
    private final Accounts accounts;
    private final RegistrationRepository registrations;
    private final AttendanceRepository attendance;
    private final CertificateRepository certificates;
    private final FeedbackRepository feedback;
    private final EventResultRepository results;
    private final Journal journal;
    private final CampusClock clock;
    private final ReadModels views;
    private final String baseUrl;
    private final SecureRandom random = new SecureRandom();

    public Participation(Events events, Accounts accounts, RegistrationRepository registrations,
                         AttendanceRepository attendance, CertificateRepository certificates, FeedbackRepository feedback,
                         EventResultRepository results, Journal journal, CampusClock clock, ReadModels views,
                         @Value("${campus.base-url}") String baseUrl) {
        this.events = events;
        this.accounts = accounts;
        this.registrations = registrations;
        this.attendance = attendance;
        this.certificates = certificates;
        this.feedback = feedback;
        this.results = results;
        this.journal = journal;
        this.clock = clock;
        this.views = views;
        this.baseUrl = baseUrl.replaceFirst("/+$", "");
    }

    @Transactional
    public RegistrationView register(String email, long eventId) {
        Account student = accounts.require(email, Role.STUDENT);
        Event event = events.lock(eventId);
        if (event.status != APPROVED || !clock.now().isBefore(event.deadline)) {
            throw conflict("Registration is closed for this event.");
        }
        if (event.eligibility == Eligibility.SAME_DEPARTMENT
                && (student.department == null || !student.department.id.equals(event.department.id))) {
            throw forbidden();
        }
        Registration r = registrations.findByStudentIdAndEventId(student.id, eventId).orElse(null);
        if (r != null && r.status != RegistrationStatus.CANCELLED) {
            throw conflict("You already have a registration record for this event.");
        }
        if (views.occupied(event) >= event.capacity) throw conflict("This event is full.");
        if (r == null) {
            r = new Registration();
            r.student = student;
            r.event = event;
        }
        r.status = event.approvalRequired ? PENDING : CONFIRMED;
        registrations.save(r);
        if (r.status == CONFIRMED) journal.notify(student, "Registration confirmed for " + event.title + ".", "/events/" + eventId);
        return views.registration(r);
    }

    @Transactional
    public RegistrationView cancel(String email, long registrationId) {
        Account student = accounts.require(email, Role.STUDENT);
        long eventId = registrations.findOwnedEventId(registrationId, student.id)
                .orElseThrow(() -> missing("Registration"));
        Event event = events.lock(eventId);
        Registration r = registration(registrationId);
        if (!ReadModels.OCCUPIED.contains(r.status) || event.status != APPROVED || !clock.now().isBefore(event.deadline)) {
            throw conflict("This registration can no longer be cancelled.");
        }
        r.status = RegistrationStatus.CANCELLED;
        return views.registration(r);
    }

    @Transactional
    public RegistrationView decide(String email, long eventId, long id, RegistrationStatus status) {
        Account actor = accounts.require(email, Role.ORGANIZER, Role.ADMIN);
        Event event = events.lock(eventId);
        events.requireManager(actor, event);
        Registration r = forEvent(event, id);
        if (r.status != PENDING || event.status != APPROVED || !clock.now().isBefore(event.startsAt)
                || !List.of(CONFIRMED, RegistrationStatus.REJECTED).contains(status)) {
            throw conflict("Only pending registrations can be decided before the event starts.");
        }
        r.status = status;
        journal.notify(r.student, "Registration " + status.name().toLowerCase(Locale.ROOT) + " for " + event.title + ".",
                "/events/" + eventId);
        journal.audit(actor, "REGISTRATION_" + status, "Registration #" + id);
        return views.registration(r);
    }

    public List<RegistrationView> mine(String email) {
        Account student = accounts.require(email, Role.STUDENT);
        return registrations.findByStudentIdOrderByCreatedAtDesc(student.id).stream().map(views::registration).toList();
    }

    public RegistrationView forStudent(String email, long event) {
        Account student = accounts.require(email, Role.STUDENT);
        return registrations.findByStudentIdAndEventId(student.id, event).map(views::registration).orElse(null);
    }

    public List<RegistrationView> participants(String email, long eventId) {
        Event event = managed(email, eventId);
        return registrations.findByEventIdOrderByCreatedAt(event.id).stream().map(views::registration).toList();
    }

    public EventMetrics metrics(String email, long eventId) { return views.metrics(managed(email, eventId)); }

    @Transactional
    public CheckInWindow openWindow(String email, long eventId, int minutes) {
        Account actor = accounts.require(email, Role.ORGANIZER, Role.ADMIN);
        Event event = events.lock(eventId);
        events.requireManager(actor, event);
        if (minutes < 1 || minutes > 60 || !duringEvent(event)) throw conflict("Open attendance during the scheduled event.");
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String url = baseUrl + "/check-in/" + eventId + "?token=" + token;
        if (!StandardCharsets.US_ASCII.newEncoder().canEncode(url) || url.length() > 192) {
            throw invalid("Set CAMPUS_BASE_URL to a shorter ASCII URL before generating attendance codes.");
        }
        event.checkInToken = fingerprint(token);
        var end = clock.now().plusMinutes(minutes);
        event.checkInUntil = end.isBefore(event.endsAt) ? end : event.endsAt;
        journal.audit(actor, "ATTENDANCE_WINDOW_OPENED", "Event #" + eventId + " until " + event.checkInUntil);
        return new CheckInWindow(eventId, token, event.checkInUntil, url);
    }

    @Transactional
    public RegistrationView checkIn(String email, long eventId, String token) {
        Account student = accounts.require(email, Role.STUDENT);
        Event event = events.lock(eventId);
        if (!duringEvent(event) || event.checkInUntil == null || !clock.now().isBefore(event.checkInUntil)
                || event.checkInToken == null || !MessageDigest.isEqual(event.checkInToken.getBytes(StandardCharsets.US_ASCII),
                        fingerprint(token).getBytes(StandardCharsets.US_ASCII))) {
            throw conflict("The check-in code is invalid or has expired.");
        }
        Registration r = registrations.findByStudentIdAndEventId(student.id, eventId)
                .orElseThrow(() -> missing("Confirmed registration"));
        if (r.status != CONFIRMED) throw forbidden();
        Attendance existing = attendance.findByRegistrationId(r.id).orElse(null);
        if (existing != null && !existing.present) throw conflict("Ask the event organizer to review your attendance.");
        if (existing == null) mark(r, student, true, false);
        return views.registration(r);
    }

    @Transactional
    public RegistrationView manualAttendance(String email, long eventId, long id, boolean present) {
        Account actor = accounts.require(email, Role.ORGANIZER, Role.ADMIN);
        Event event = events.lock(eventId);
        events.requireManager(actor, event);
        if (clock.now().isBefore(event.startsAt) || !List.of(APPROVED, ONGOING, COMPLETED).contains(event.status)) {
            throw conflict("Attendance can be recorded from the event start.");
        }
        Registration r = forEvent(event, id);
        if (r.status != CONFIRMED) throw conflict("Attendance requires a confirmed registration.");
        if (!present && certificates.findByRegistrationId(id).isPresent()) {
            throw conflict("Attendance cannot be removed after a certificate was issued.");
        }
        mark(r, actor, present, true);
        return views.registration(r);
    }

    private void mark(Registration r, Account actor, boolean present, boolean manual) {
        Attendance record = attendance.findByRegistrationId(r.id).orElse(null);
        if (record != null && record.present == present) return;
        String action = record == null ? "ATTENDANCE_MARKED" : "ATTENDANCE_CORRECTED";
        if (record == null) {
            record = new Attendance();
            record.registration = r;
        }
        record.present = present;
        record.markedBy = actor;
        record.markedAt = Instant.now();
        attendance.save(record);
        if (present) journal.notify(r.student, "Attendance recorded for " + r.event.title + ".", "/student/attendance");
        if (manual) journal.audit(actor, action, "Registration #" + r.id + ", present=" + present);
    }

    @Transactional
    public CertificateView issue(String email, long eventId, long id) {
        Account actor = accounts.require(email, Role.ORGANIZER, Role.ADMIN);
        Event event = events.lock(eventId);
        events.requireManager(actor, event);
        Registration r = forEvent(event, id);
        if (event.status != COMPLETED || r.status != CONFIRMED
                || attendance.findByRegistrationId(id).filter(a -> a.present).isEmpty()) {
            throw conflict("Certificates require a completed event and confirmed attendance.");
        }
        Certificate c = certificates.findByRegistrationId(id).orElse(null);
        if (c != null) return ReadModels.certificate(c);
        c = new Certificate();
        c.registration = r;
        c.issuer = actor;
        c.code = UUID.randomUUID().toString();
        c.recipientName = r.student.name;
        c.eventTitle = event.title;
        c.departmentName = event.department.name;
        c.issuerName = event.organizer.name;
        c.eventDate = event.startsAt.toLocalDate();
        certificates.save(c);
        journal.notify(r.student, "Your certificate for " + event.title + " is ready.", "/student/certificates");
        journal.audit(actor, "CERTIFICATE_ISSUED", "Certificate " + c.code);
        return ReadModels.certificate(c);
    }

    public List<CertificateView> certificates(String email) {
        Account student = accounts.require(email, Role.STUDENT);
        return certificates.findByRegistrationStudentIdOrderByCreatedAtDesc(student.id).stream()
                .map(ReadModels::certificate).toList();
    }

    public CertificateView download(String email, String code) {
        Account student = accounts.require(email, Role.STUDENT);
        Certificate c = certificate(code);
        if (!c.registration.student.id.equals(student.id)) throw missing("Certificate");
        return ReadModels.certificate(c);
    }

    public CertificateView verify(String code) { return ReadModels.certificate(certificate(code)); }

    @Transactional
    public FeedbackView submitFeedback(String email, long eventId, FeedbackForm form) {
        Account student = accounts.require(email, Role.STUDENT);
        Event event = events.lock(eventId);
        Registration r = registrations.findByStudentIdAndEventId(student.id, eventId)
                .orElseThrow(() -> missing("Registration"));
        if (event.status != COMPLETED || r.status != CONFIRMED
                || attendance.findByRegistrationId(r.id).filter(a -> a.present).isEmpty()) {
            throw conflict("Feedback is available after attending a completed event.");
        }
        if (feedback.findByRegistrationId(r.id).isPresent()) throw conflict("Feedback was already submitted.");
        Feedback f = new Feedback();
        f.registration = r;
        f.rating = form.rating();
        f.comments = form.comments() == null ? "" : form.comments().strip();
        return feedbackView(feedback.save(f));
    }

    public List<FeedbackView> feedback(String email, long eventId) {
        Event event = managed(email, eventId);
        return feedback.findByRegistrationEventIdOrderByCreatedAtDesc(event.id).stream()
                .map(Participation::feedbackView).toList();
    }

    @Transactional
    public ResultView publish(String email, long eventId, ResultForm form) {
        Account actor = accounts.require(email, Role.ORGANIZER, Role.ADMIN);
        Event event = events.lock(eventId);
        events.requireManager(actor, event);
        if (event.status != COMPLETED) throw conflict("Complete the event before publishing results.");
        EventResult result = results.findByEventIdAndPosition(eventId, form.position()).orElseGet(EventResult::new);
        result.event = event;
        result.position = form.position();
        result.winner = form.winner().strip();
        result.achievement = form.achievement().strip();
        results.save(result);
        journal.audit(actor, "EVENT_RESULT_PUBLISHED", "Event #" + eventId + ", position " + result.position);
        return resultView(result);
    }

    public List<ResultView> results(String email, long eventId) {
        events.visible(eventId, email);
        return results.findByEventIdOrderByPosition(eventId).stream().map(Participation::resultView).toList();
    }

    private boolean duringEvent(Event event) {
        var now = clock.now();
        return List.of(APPROVED, ONGOING).contains(event.status) && !now.isBefore(event.startsAt) && now.isBefore(event.endsAt);
    }

    private Event managed(String email, long id) {
        Account actor = accounts.require(email, Role.ORGANIZER, Role.ADMIN);
        Event event = events.get(id);
        events.requireManager(actor, event);
        return event;
    }

    private Registration registration(long id) { return registrations.findById(id).orElseThrow(() -> missing("Registration")); }

    private Registration forEvent(Event event, long id) {
        Registration r = registration(id);
        if (!r.event.id.equals(event.id)) throw missing("Registration");
        return r;
    }

    private Certificate certificate(String code) { return certificates.findByCode(code).orElseThrow(() -> missing("Certificate")); }

    private static FeedbackView feedbackView(Feedback f) { return new FeedbackView(f.rating, f.comments, f.createdAt); }
    private static ResultView resultView(EventResult r) { return new ResultView(r.id, r.winner, r.position, r.achievement); }

    private static String fingerprint(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 provider unavailable", exception);
        }
    }
}
