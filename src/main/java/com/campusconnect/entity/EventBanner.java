package com.campusconnect.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "event_banners")
public class EventBanner {
    @Id
    @Column(length = 100)
    public String id;
    @Column(nullable = false, length = 30)
    public String mediaType;
    @Lob
    @Column(nullable = false, length = 5_242_880)
    public byte[] contents;
}
