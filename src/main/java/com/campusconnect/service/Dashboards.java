package com.campusconnect.service;

import com.campusconnect.config.CampusClock;
import com.campusconnect.dto.Views.*;
import com.campusconnect.entity.*;
import com.campusconnect.enums.*;
import com.campusconnect.repository.*;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class Dashboards {
    public record Dashboard(List<Metric> metrics, List<EventView> events, List<Metric> departments,
                            List<Metric> monthly, Double averageRating) {}

    private final Accounts accounts;
    private final AccountRepository users;
    private final Events events;
    private final EventRepository eventRepository;
    private final RegistrationRepository registrations;
    private final AttendanceRepository attendance;
    private final CertificateRepository certificates;
    private final FeedbackRepository feedback;
    private final Participation participation;
    private final ReadModels views;
    private final CampusClock clock;

    public Dashboards(Accounts accounts, AccountRepository users, Events events, EventRepository eventRepository,
                      RegistrationRepository registrations, AttendanceRepository attendance, CertificateRepository certificates,
                      FeedbackRepository feedback, Participation participation, ReadModels views, CampusClock clock) {
        this.accounts = accounts;
        this.users = users;
        this.events = events;
        this.eventRepository = eventRepository;
        this.registrations = registrations;
        this.attendance = attendance;
        this.certificates = certificates;
        this.feedback = feedback;
        this.participation = participation;
        this.views = views;
        this.clock = clock;
    }

    public Dashboard get(String email) {
        Account actor = accounts.require(email);
        return switch (actor.role) {
            case STUDENT -> student(actor);
            case ORGANIZER -> organizer(actor);
            case ADMIN -> admin();
        };
    }

    private Dashboard student(Account student) {
        var mine = participation.mine(student.email);
        Long department = student.department == null ? null : student.department.id;
        var suggested = events.browse("", null, department, null, EventStatus.APPROVED, 0).items();
        if (suggested.isEmpty()) suggested = events.browse("", null, null, null, EventStatus.APPROVED, 0).items();
        var metrics = List.of(
                new Metric("Upcoming campus events", eventRepository.countByStatusAndStartsAtAfter(EventStatus.APPROVED, clock.now())),
                new Metric("My registrations", mine.stream().filter(r -> ReadModels.OCCUPIED.contains(r.status())).count()),
                new Metric("Completed events", mine.stream().filter(r -> r.eventStatus() == EventStatus.COMPLETED
                        && Boolean.TRUE.equals(r.attended())).count()),
                new Metric("Certificates", certificates.findByRegistrationStudentIdOrderByCreatedAtDesc(student.id).size()));
        return new Dashboard(metrics, suggested.stream().filter(e -> e.startsAt().isAfter(clock.now())).limit(6).toList(),
                List.of(), List.of(), null);
    }

    private Dashboard organizer(Account actor) {
        var own = eventRepository.findByOrganizerId(actor.id);
        long occupied = own.stream().mapToLong(views::occupied).sum();
        long confirmed = own.stream().mapToLong(e ->
                registrations.countByEventIdAndStatusIn(e.id, List.of(RegistrationStatus.CONFIRMED))).sum();
        long present = own.stream().mapToLong(e -> attendance.countByRegistrationEventIdAndPresentTrue(e.id)).sum();
        var ratings = own.stream().flatMap(e -> feedback.findByRegistrationEventIdOrderByCreatedAtDesc(e.id).stream())
                .mapToInt(f -> f.rating).average();
        var metrics = List.of(new Metric("Total events", own.size()),
                new Metric("Upcoming events", own.stream().filter(e -> e.status == EventStatus.APPROVED && e.startsAt.isAfter(clock.now())).count()),
                new Metric("Registrations", occupied),
                new Metric("Available seats", own.stream().filter(e -> e.status == EventStatus.APPROVED && e.deadline.isAfter(clock.now()))
                        .mapToLong(e -> e.capacity - views.occupied(e)).sum()),
                new Metric("Attendance rate (%)", confirmed == 0 ? 0 : Math.round(100.0 * present / confirmed)));
        var recent = own.stream().sorted(Comparator.comparing((Event e) -> e.updatedAt).reversed()).limit(6)
                .map(e -> views.event(e, true)).toList();
        return new Dashboard(metrics, recent, List.of(), List.of(), ratings.isPresent() ? ratings.getAsDouble() : null);
    }

    private Dashboard admin() {
        var metrics = List.of(new Metric("Students", users.countByRole(Role.STUDENT)),
                new Metric("Organizers", users.countByRole(Role.ORGANIZER)), new Metric("Total events", eventRepository.count()),
                new Metric("Active events", eventRepository.countByStatusAndEndsAtAfter(EventStatus.APPROVED, clock.now())
                        + eventRepository.countByStatusAndEndsAtAfter(EventStatus.ONGOING, clock.now())),
                new Metric("Pending approvals", eventRepository.countByStatus(EventStatus.PENDING_APPROVAL)),
                new Metric("Registrations", registrations.count()), new Metric("Recorded attendances", attendance.countByPresentTrue()));
        var departments = registrations.countByDepartment(RegistrationStatus.CONFIRMED).stream()
                .map(row -> new Metric((String) row[0], ((Number) row[1]).longValue())).toList();
        YearMonth month = YearMonth.from(clock.now());
        var counts = eventRepository.findByStartsAtGreaterThanEqualAndStartsAtLessThan(
                month.minusMonths(5).atDay(1).atStartOfDay(), month.plusMonths(1).atDay(1).atStartOfDay())
                .stream().collect(Collectors.groupingBy(e -> YearMonth.from(e.startsAt), Collectors.counting()));
        List<Metric> monthly = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            YearMonth key = month.minusMonths(i);
            monthly.add(new Metric(key.toString(), counts.getOrDefault(key, 0L)));
        }
        return new Dashboard(metrics, List.of(), departments, monthly, null);
    }
}
