package com.campusconnect.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "feedback", uniqueConstraints = {@UniqueConstraint(columnNames = {"registration_id"})})
public class Feedback extends TrackedEntity {
    @OneToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(nullable = false)
    public Registration registration;

    @Column(nullable = false)
    public int rating;

    @Column(nullable = false, length = 1500)
    public String comments;
}
