package com.campusconnect.service;

import com.campusconnect.config.CampusClock;
import com.campusconnect.dto.Forms.BookingForm;
import com.campusconnect.dto.Views.*;
import com.campusconnect.entity.*;
import com.campusconnect.enums.*;
import com.campusconnect.repository.*;
import static com.campusconnect.enums.BookingStatus.*;
import static com.campusconnect.exception.CampusException.*;
import java.util.List;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class Bookings {
    private final BookingRepository bookings;
    private final VenueRepository venues;
    private final ResourceRepository resources;
    private final Events events;
    private final Accounts accounts;
    private final Journal journal;
    private final CampusClock clock;
    private final EntityManager entityManager;

    public Bookings(BookingRepository bookings, VenueRepository venues, ResourceRepository resources,
                    Events events, Accounts accounts, Journal journal, CampusClock clock, EntityManager entityManager) {
        this.bookings = bookings;
        this.venues = venues;
        this.resources = resources;
        this.events = events;
        this.accounts = accounts;
        this.journal = journal;
        this.clock = clock;
        this.entityManager = entityManager;
    }

    public Slice<BookingView> all(String email, int page) {
        accounts.require(email, Role.ADMIN);
        return Slice.from(bookings.findAllByOrderByCreatedAtDesc(ReadModels.page(page)).map(ReadModels::booking));
    }

    public List<BookingView> forEvent(String email, long eventId) {
        events.requireManager(accounts.require(email, Role.ADMIN, Role.ORGANIZER), events.get(eventId));
        return bookings.findByEventIdOrderByStartsAt(eventId).stream().map(ReadModels::booking).toList();
    }

    @Transactional
    public BookingView request(String email, long eventId, BookingForm form) {
        Account actor = accounts.require(email, Role.ADMIN, Role.ORGANIZER);
        Event event = events.lock(eventId);
        events.requireManager(actor, event);
        if ((form.venueId() == null) == (form.resourceId() == null)) throw invalid("Choose exactly one venue or resource.");
        if (!form.endsAt().isAfter(form.startsAt()) || form.startsAt().isBefore(clock.now())
                || form.startsAt().isAfter(event.startsAt) || form.endsAt().isBefore(event.endsAt)) {
            throw invalid("Choose a future booking interval that covers the event.");
        }
        if (List.of(EventStatus.CANCELLED, EventStatus.COMPLETED).contains(event.status)) {
            throw conflict("Bookings are closed for this event.");
        }
        Booking booking = new Booking();
        booking.event = event;
        booking.startsAt = form.startsAt();
        booking.endsAt = form.endsAt();
        booking.status = PENDING;
        if (form.venueId() != null) {
            booking.venue = venues.findById(form.venueId()).orElseThrow(() -> missing("Venue"));
            if (!booking.venue.active || booking.venue.capacity < event.capacity) throw conflict("The venue is unavailable or too small.");
        } else {
            booking.resource = resources.findById(form.resourceId()).orElseThrow(() -> missing("Resource"));
            if (!booking.resource.active) throw conflict("This resource is unavailable.");
        }
        bookings.save(booking);
        journal.audit(actor, "BOOKING_REQUESTED", "Booking #" + booking.id);
        return ReadModels.booking(booking);
    }

    @Transactional
    public BookingView decide(String email, long id, BookingStatus target) {
        Account actor = accounts.require(email, Role.ADMIN, Role.ORGANIZER);
        Booking initial = bookings.findById(id).orElseThrow(() -> missing("Booking"));
        Event event = events.lock(initial.event.id);
        entityManager.refresh(event);
        entityManager.refresh(initial);
        Booking booking = initial;
        events.requireManager(actor, event);
        if (target == CANCELLED && List.of(PENDING, CONFIRMED).contains(booking.status)) {
            if (booking.status == CONFIRMED && booking.venue != null && event.venue != null
                    && booking.venue.id.equals(event.venue.id) && Events.PUBLISHED.contains(event.status)) {
                throw conflict("The published event needs its confirmed venue reservation.");
            }
        } else if (actor.role == Role.ADMIN && booking.status == PENDING && List.of(CONFIRMED, REJECTED).contains(target)) {
            if (target == CONFIRMED) confirm(booking);
        } else {
            throw conflict("That booking decision is unavailable.");
        }
        booking.status = target;
        journal.audit(actor, "BOOKING_" + target, "Booking #" + id);
        journal.notify(event.organizer, "Booking " + target.name().toLowerCase(java.util.Locale.ROOT) + " for " + event.title + ".",
                "/manage/events/" + event.id + "/bookings");
        return ReadModels.booking(booking);
    }

    private void confirm(Booking b) {
        if (b.startsAt.isBefore(clock.now())) throw conflict("The booking has already started.");
        if (b.venue != null) {
            Venue venue = venues.lock(b.venue.id).orElseThrow(() -> missing("Venue"));
            entityManager.refresh(venue);
            if (!venue.active || venue.capacity < b.event.capacity || bookings
                    .existsByVenueIdAndStatusAndStartsAtLessThanAndEndsAtGreaterThan(venue.id, CONFIRMED, b.endsAt, b.startsAt)) {
                throw conflict("The venue is unavailable during this booking.");
            }
        } else {
            Resource resource = resources.lock(b.resource.id).orElseThrow(() -> missing("Resource"));
            entityManager.refresh(resource);
            if (!resource.active || bookings.existsByResourceIdAndStatusAndStartsAtLessThanAndEndsAtGreaterThan(
                    resource.id, CONFIRMED, b.endsAt, b.startsAt)) {
                throw conflict("The resource is unavailable during this booking.");
            }
        }
    }
}
