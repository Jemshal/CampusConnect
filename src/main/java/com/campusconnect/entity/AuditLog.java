package com.campusconnect.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "audit_logs", indexes = {@Index(columnList = "created_at")})
public class AuditLog extends TrackedEntity {
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(nullable = false)
    public Account actor;

    @Column(nullable = false, length = 100)
    public String action;

    @Column(nullable = false, length = 800)
    public String details;
}
