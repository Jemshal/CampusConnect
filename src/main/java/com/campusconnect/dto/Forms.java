package com.campusconnect.dto;

import com.campusconnect.enums.*;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;

public final class Forms {
    private Forms() {}

    public record Signup(@NotBlank @Size(max = 120) String name,
                         @NotBlank @Email @Size(max = 180) String email,
                         @NotBlank @Size(min = 10, max = 72) String password,
                         @NotBlank @Size(max = 72) String confirmPassword,
                         @NotNull @Positive Long departmentId) {}

    public record Profile(@NotBlank @Size(max = 120) String name,
                          @NotNull @Positive Long departmentId,
                          @Size(max = 240) String interests) {}

    public record EventForm(@NotBlank @Size(max = 160) String title,
                            @NotBlank @Size(max = 6000) String description,
                            @NotNull @Positive Long categoryId, @NotNull @Positive Long departmentId,
                            @Positive Long venueId,
                            @NotNull @Future @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startsAt,
                            @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endsAt,
                            @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime deadline,
                            @NotNull @Min(1) @Max(100000) Integer capacity, @NotNull Eligibility eligibility,
                            Boolean interCollege, Boolean approvalRequired, @Size(max = 1500) String requirements) {}

    public record EventDecision(@NotNull EventStatus status, @Size(max = 500) String note) {}
    public record RegistrationDecision(@NotNull RegistrationStatus status) {}
    public record BookingDecision(@NotNull BookingStatus status) {}
    public record AttendanceForm(@NotNull Boolean present) {}
    public record CheckIn(@NotBlank @Size(max = 64) String token) {}
    public record Window(@NotNull @Min(1) @Max(60) Integer minutes) {}
    public record FeedbackForm(@NotNull @Min(1) @Max(5) Integer rating, @Size(max = 1500) String comments) {}
    public record ResultForm(@NotBlank @Size(max = 120) String winner, @NotNull @Min(1) @Max(1000) Integer position,
                             @NotBlank @Size(max = 600) String achievement) {}
    public record BookingForm(@Positive Long venueId, @Positive Long resourceId,
                              @NotNull @Future @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startsAt,
                              @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endsAt) {}
    public record CatalogForm(@NotBlank @Size(max = 100) String name, @Size(max = 300) String description,
                              @Min(1) @Max(100000) Integer capacity, @NotNull Boolean active) {}
    public record AccountState(@NotNull Boolean enabled) {}
}
