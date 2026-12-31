package com.campusconnect.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "event_results", uniqueConstraints = {@UniqueConstraint(columnNames = {"event_id", "position"})})
public class EventResult extends TrackedEntity {
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(nullable = false)
    public Event event;

    @Column(nullable = false, length = 120)
    public String winner;

    @Column(nullable = false)
    public int position;

    @Column(nullable = false, length = 600)
    public String achievement;
}
