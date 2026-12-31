package com.campusconnect.entity;

import jakarta.persistence.*;
import com.campusconnect.enums.*;

@Entity
@Table(name = "users", uniqueConstraints = {@UniqueConstraint(columnNames = {"email"})}, indexes = {@Index(columnList = "role")})
public class Account extends TrackedEntity {
    @Column(nullable = false, length = 120)
    public String name;

    @Column(nullable = false, length = 180)
    public String email;

    @Column(nullable = false, length = 100)
    public String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    public Role role;

    @ManyToOne(fetch = FetchType.EAGER, optional = true)
    @JoinColumn(nullable = true)
    public Department department;

    @Column(nullable = false, length = 240)
    public String interests;

    public boolean enabled = true;
}
