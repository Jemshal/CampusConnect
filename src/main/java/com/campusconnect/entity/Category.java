package com.campusconnect.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "event_categories", uniqueConstraints = {@UniqueConstraint(columnNames = {"name"})})
public class Category extends TrackedEntity {
    @Column(nullable = false, length = 100)
    public String name;

    public boolean active = true;
}
