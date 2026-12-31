package com.campusconnect.service;

import com.campusconnect.dto.Views.*;
import com.campusconnect.entity.*;
import com.campusconnect.enums.RegistrationStatus;
import com.campusconnect.repository.*;
import java.util.List;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Component;

@Component
public class ReadModels {
    public static final List<RegistrationStatus> OCCUPIED = List.of(RegistrationStatus.PENDING, RegistrationStatus.CONFIRMED);
    private final RegistrationRepository registrations;
    private final AttendanceRepository attendance;
    private final CertificateRepository certificates;
    private final FeedbackRepository feedback;

    public ReadModels(RegistrationRepository registrations, AttendanceRepository attendance,
                      CertificateRepository certificates, FeedbackRepository feedback) {
        this.registrations = registrations;
        this.attendance = attendance;
        this.certificates = certificates;
        this.feedback = feedback;
    }

    public static Pageable page(int index) { return PageRequest.of(Math.max(0, Math.min(index, 10_000)), 12); }

    public long occupied(Event e) { return registrations.countByEventIdAndStatusIn(e.id, OCCUPIED); }

    public EventView event(Event e, boolean internal) {
        long occupied = occupied(e);
        return new EventView(e.id, e.title, e.description, e.category.id, e.category.name, e.department.id,
                e.department.name, e.venue == null ? null : e.venue.id, e.venue == null ? "To be announced" : e.venue.name,
                e.organizer.name, e.startsAt, e.endsAt, e.deadline, e.capacity, occupied, e.capacity - occupied,
                e.eligibility, e.interCollege, e.approvalRequired, e.requirements, e.status,
                e.bannerId == null ? null : "/events/" + e.id + "/banner", e.createdAt, e.updatedAt,
                internal ? e.reviewNote : "");
    }

    public RegistrationView registration(Registration r) {
        return new RegistrationView(r.id, r.event.id, r.event.title, r.student.name, r.status, r.event.status,
                r.event.startsAt, r.event.deadline, attendance.findByRegistrationId(r.id).map(a -> a.present).orElse(null),
                certificates.findByRegistrationId(r.id).map(c -> c.code).orElse(null),
                feedback.findByRegistrationId(r.id).isPresent());
    }

    public EventMetrics metrics(Event e) {
        long confirmed = registrations.countByEventIdAndStatusIn(e.id, List.of(RegistrationStatus.CONFIRMED));
        long attended = attendance.countByRegistrationEventIdAndPresentTrue(e.id);
        return new EventMetrics(confirmed, attended, confirmed - attended,
                confirmed == 0 ? 0 : Math.round(100.0 * attended / confirmed), feedback.averageForEvent(e.id));
    }

    public static CertificateView certificate(Certificate c) {
        return new CertificateView(c.code, c.recipientName, c.eventTitle, c.eventDate, c.departmentName,
                c.issuerName, c.createdAt);
    }

    public static BookingView booking(Booking b) {
        return new BookingView(b.id, b.event.id, b.event.title, b.venue == null ? b.resource.name : b.venue.name,
                b.startsAt, b.endsAt, b.status);
    }
}
