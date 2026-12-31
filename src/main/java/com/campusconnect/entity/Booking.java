package com.campusconnect.entity;

import jakarta.persistence.*;
import java.time.*;
import com.campusconnect.enums.*;

@Entity
@Table(name = "resource_bookings", indexes = {@Index(columnList = "venue_id, status, starts_at"), @Index(columnList = "resource_id, status, starts_at"), @Index(columnList = "event_id")})
public class Booking extends TrackedEntity {
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(nullable = false)
    public Event event;

    @ManyToOne(fetch = FetchType.EAGER, optional = true)
    @JoinColumn(nullable = true)
    public Venue venue;

    @ManyToOne(fetch = FetchType.EAGER, optional = true)
    @JoinColumn(nullable = true)
    public Resource resource;

    @Column(nullable = false)
    public LocalDateTime startsAt;

    @Column(nullable = false)
    public LocalDateTime endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    public BookingStatus status;
}
