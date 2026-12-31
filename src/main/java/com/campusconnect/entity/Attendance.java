package com.campusconnect.entity;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "attendance", uniqueConstraints = {@UniqueConstraint(columnNames = {"registration_id"})})
public class Attendance extends TrackedEntity {
    @OneToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(nullable = false)
    public Registration registration;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(nullable = false)
    public Account markedBy;

    public boolean present;

    @Column(nullable = false)
    public Instant markedAt;
}
