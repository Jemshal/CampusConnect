package com.campusconnect.entity;

import jakarta.persistence.*;
import java.time.*;
import com.campusconnect.enums.*;

@Entity
@Table(name = "events", indexes = {@Index(columnList = "status, starts_at")})
public class Event extends TrackedEntity {
    @Column(nullable = false, length = 160)
    public String title;

    @Column(nullable = false, length = 6000)
    public String description;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(nullable = false)
    public Category category;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(nullable = false)
    public Department department;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(nullable = false)
    public Account organizer;

    @ManyToOne(fetch = FetchType.EAGER, optional = true)
    @JoinColumn(nullable = true)
    public Venue venue;

    @Column(nullable = false)
    public LocalDateTime startsAt;

    @Column(nullable = false)
    public LocalDateTime endsAt;

    @Column(nullable = false)
    public LocalDateTime deadline;

    @Column(nullable = false)
    public int capacity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    public Eligibility eligibility;

    public boolean interCollege;

    public boolean approvalRequired;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    public EventStatus status;

    @Column(nullable = false, length = 1500)
    public String requirements;

    @Column(length = 100)
    public String bannerId;

    @Column(length = 64)
    public String checkInToken;

    public LocalDateTime checkInUntil;

    @Column(nullable = false, length = 500)
    public String reviewNote;
}
