package com.campusconnect.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "notifications", uniqueConstraints = {@UniqueConstraint(columnNames = {"dedupe_key"})}, indexes = {@Index(columnList = "recipient_id, created_at")})
public class Notification extends TrackedEntity {
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(nullable = false)
    public Account recipient;

    @Column(nullable = false, length = 400)
    public String message;

    @Column(nullable = false, length = 180)
    public String link;

    public boolean readFlag;

    @Column(length = 140)
    public String dedupeKey;
}
