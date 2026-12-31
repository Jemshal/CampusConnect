package com.campusconnect.entity;

import jakarta.persistence.*;
import com.campusconnect.enums.*;

@Entity
@Table(name = "event_registrations", uniqueConstraints = {@UniqueConstraint(columnNames = {"student_id", "event_id"})}, indexes = {@Index(columnList = "event_id, status")})
public class Registration extends TrackedEntity {
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(nullable = false)
    public Account student;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(nullable = false)
    public Event event;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    public RegistrationStatus status;
}
