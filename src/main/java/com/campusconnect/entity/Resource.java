package com.campusconnect.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "resources", uniqueConstraints = {@UniqueConstraint(columnNames = {"name"})})
public class Resource extends TrackedEntity {
    @Column(nullable = false, length = 120)
    public String name;

    @Column(nullable = false, length = 300)
    public String description;

    public boolean active = true;
}
