package com.campusconnect.entity;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "certificates", uniqueConstraints = {@UniqueConstraint(columnNames = {"registration_id"}), @UniqueConstraint(columnNames = {"code"})})
public class Certificate extends TrackedEntity {
    @OneToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(nullable = false)
    public Registration registration;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(nullable = false)
    public Account issuer;

    @Column(nullable = false, length = 36)
    public String code;

    @Column(nullable = false, length = 120)
    public String recipientName;

    @Column(nullable = false, length = 160)
    public String eventTitle;

    @Column(nullable = false, length = 100)
    public String departmentName;

    @Column(nullable = false, length = 120)
    public String issuerName;

    @Column(nullable = false)
    public LocalDate eventDate;
}
