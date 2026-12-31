package com.campusconnect.dto;

import com.campusconnect.enums.*;
import java.time.*;
import java.util.List;
import org.springframework.data.domain.Page;

public final class Views {
    private Views() {}

    public record Item(Long id, String name, String description, Integer capacity, boolean active) {}
    public record AccountView(Long id, String name, String email, Role role, Long departmentId,
                              String department, String interests, boolean enabled) {}
    public record EventView(Long id, String title, String description, Long categoryId, String category, Long departmentId,
                            String department, Long venueId, String venue, String organizer, LocalDateTime startsAt,
                            LocalDateTime endsAt, LocalDateTime deadline, int capacity, long registered, long seats,
                            Eligibility eligibility, boolean interCollege, boolean approvalRequired, String requirements,
                            EventStatus status, String banner, Instant createdAt, Instant updatedAt, String reviewNote) {}
    public record RegistrationView(Long id, Long eventId, String title, String student, RegistrationStatus status,
                                   EventStatus eventStatus, LocalDateTime startsAt, LocalDateTime deadline,
                                   Boolean attended, String certificate, boolean feedbackSubmitted) {}
    public record CertificateView(String code, String recipient, String event, LocalDate eventDate, String department,
                                  String issuer, Instant issuedAt) {}
    public record BookingView(Long id, Long eventId, String event, String item, LocalDateTime startsAt,
                              LocalDateTime endsAt, BookingStatus status) {}
    public record ResultView(Long id, String winner, int position, String achievement) {}
    public record FeedbackView(int rating, String comments, Instant createdAt) {}
    public record Notice(Long id, String message, String link, boolean read, Instant createdAt) {}
    public record Audit(Long id, String actor, String action, String details, Instant createdAt) {}
    public record CheckInWindow(Long eventId, String token, LocalDateTime until, String url) {}
    public record Metric(String label, long value) {}
    public record EventMetrics(long confirmed, long attended, long absent, long attendanceRate, Double averageRating) {}
    public record Slice<T>(List<T> items, int page, int totalPages, long total) {
        public static <T> Slice<T> from(Page<T> page) {
            return new Slice<>(page.getContent(), page.getNumber(), page.getTotalPages(), page.getTotalElements());
        }
    }
}
