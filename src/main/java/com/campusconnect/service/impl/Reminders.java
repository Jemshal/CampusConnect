package com.campusconnect.service.impl;

import com.campusconnect.config.CampusClock;
import com.campusconnect.entity.Event;
import com.campusconnect.enums.*;
import com.campusconnect.repository.*;
import com.campusconnect.service.Journal;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Reminders {
    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final Journal journal;
    private final CampusClock clock;

    public Reminders(EventRepository events, RegistrationRepository registrations, Journal journal, CampusClock clock) {
        this.events = events;
        this.registrations = registrations;
        this.journal = journal;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${campus.reminders.interval-ms:300000}", initialDelay = 30_000)
    @Transactional
    public void send() {
        var now = clock.now();
        for (Event event : events.findByStatusAndStartsAtBetween(EventStatus.APPROVED, now, now.plusDays(1))) {
            Event locked = events.lock(event.id).orElseThrow();
            if (locked.status != EventStatus.APPROVED || locked.startsAt.isBefore(now) || locked.startsAt.isAfter(now.plusDays(1))) continue;
            registrations.findByEventIdOrderByCreatedAt(event.id).stream()
                    .filter(r -> r.status == RegistrationStatus.CONFIRMED)
                    .forEach(r -> journal.notifyOnce(r.student, r.event.title + " starts within 24 hours.",
                            "/events/" + r.event.id, "upcoming-" + r.id));
        }
        for (Event event : events.findByStatusAndDeadlineBetween(EventStatus.APPROVED, now, now.plusDays(1))) {
            Event locked = events.lock(event.id).orElseThrow();
            if (locked.status != EventStatus.APPROVED || locked.deadline.isBefore(now) || locked.deadline.isAfter(now.plusDays(1))) continue;
            registrations.findByEventIdOrderByCreatedAt(event.id).stream()
                    .filter(r -> r.status == RegistrationStatus.PENDING || r.status == RegistrationStatus.CANCELLED)
                    .forEach(r -> journal.notifyOnce(r.student, "Registration for " + r.event.title + " closes within 24 hours.",
                            "/events/" + r.event.id, "deadline-" + r.id));
        }
    }
}
