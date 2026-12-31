package com.campusconnect.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "venues", uniqueConstraints = {@UniqueConstraint(columnNames = {"name"})})
public class Venue extends TrackedEntity {
    @Column(nullable = false, length = 120)
    public String name;

    @Column(nullable = false, length = 180)
    public String location;

    @Column(nullable = false)
    public int capacity;

    public boolean active = true;
}
