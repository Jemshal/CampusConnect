package com.campusconnect.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "departments", uniqueConstraints = {@UniqueConstraint(columnNames = {"name"})})
public class Department extends TrackedEntity {
    @Column(nullable = false, length = 100)
    public String name;

    public boolean active = true;
}
