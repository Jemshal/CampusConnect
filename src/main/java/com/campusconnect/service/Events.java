package com.campusconnect.service;

import com.campusconnect.config.CampusClock;
import com.campusconnect.dto.Forms.*;
import com.campusconnect.dto.Views.*;
import com.campusconnect.entity.*;
import com.campusconnect.enums.*;
import com.campusconnect.repository.*;
import com.campusconnect.util.BannerImages;
import static com.campusconnect.enums.EventStatus.*;
import static com.campusconnect.exception.CampusException.*;
import jakarta.persistence.EntityManager;
import java.util.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional(readOnly = true)
public class Events {
    public static final List<EventStatus> PUBLISHED = List.of(APPROVED, ONGOING, COMPLETED);
    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final BookingRepository bookings;
    private final DepartmentRepository departments;
    private final CategoryRepository categories;
    private final VenueRepository venues;
    private final EventBannerRepository banners;
    private final Accounts accounts;
    private final Journal journal;
    private final ReadModels views;
    private final CampusClock clock;
    private final EntityManager entityManager;

    public Events(EventRepository events, RegistrationRepository registrations, BookingRepository bookings,
                  DepartmentRepository departments, CategoryRepository categories, VenueRepository venues,
                  EventBannerRepository banners, Accounts accounts, Journal journal, ReadModels views, CampusClock clock, EntityManager entityManager) {
        this.events = events;
        this.registrations = registrations;
        this.bookings = bookings;
        this.departments = departments;
        this.categories = categories;
        this.venues = venues;
        this.banners = banners;
        this.accounts = accounts;
        this.journal = journal;
        this.views = views;
        this.clock = clock;
        this.entityManager = entityManager;
    }

    public Slice<EventView> browse(String query, Long category, Long department, Boolean interCollege,
                                  EventStatus status, int page) {
        List<EventStatus> statuses = status == null ? PUBLISHED
                : PUBLISHED.stream().filter(s -> s == status).toList();
        if (statuses.isEmpty()) return new Slice<>(List.of(), 0, 0, 0);
        Pageable order = PageRequest.of(ReadModels.page(page).getPageNumber(), 12, Sort.by("startsAt", "id"));
        return Slice.from(events.browse(statuses, query == null ? "" : query.strip(), category, department,
                interCollege, order).map(e -> views.event(e, false)));
    }

    public Slice<EventView> managed(String email, EventStatus status, int page) {
        Account actor = accounts.require(email, Role.ORGANIZER, Role.ADMIN);
        Pageable order = PageRequest.of(ReadModels.page(page).getPageNumber(), 12,
                Sort.by(Sort.Direction.DESC, "updatedAt", "id"));
        Page<Event> selected = actor.role == Role.ORGANIZER
                ? events.findByOrganizerId(actor.id, order)
                : events.browse(status == null ? List.of(EventStatus.values()) : List.of(status), "", null, null, null, order);
        return Slice.from(selected.map(e -> views.event(e, true)));
    }

    public Event get(long id) { return events.findById(id).orElseThrow(() -> missing("Event")); }

    public Event lock(long id) { return events.lock(id).orElseThrow(() -> missing("Event")); }

    public Event visible(long id, String email) {
        Event event = get(id);
        if (PUBLISHED.contains(event.status)) return event;
        if (email != null) {
            Account actor = accounts.require(email);
            if (actor.role == Role.ADMIN || event.organizer.id.equals(actor.id)) return event;
            if (event.status == CANCELLED && registrations.findByStudentIdAndEventId(actor.id, id).isPresent()) return event;
        }
        throw missing("Event");
    }

    public EventView detail(long id, String email) {
        Event event = visible(id, email);
        Account actor = email == null ? null : accounts.require(email);
        return views.event(event, actor != null && (actor.role == Role.ADMIN || event.organizer.id.equals(actor.id)));
    }

    public EventBanner banner(long id, String email) {
        Event event = visible(id, email);
        if (event.bannerId == null) throw missing("Banner");
        return banners.findById(event.bannerId).orElseThrow(() -> missing("Banner"));
    }

    public void requireManager(Account actor, Event event) {
        if (actor.role == Role.ADMIN) return;
        if (actor.role != Role.ORGANIZER || !actor.id.equals(event.organizer.id)) throw forbidden();
    }

    @Transactional
    public EventView save(String email, Long id, EventForm form) {
        Account actor = accounts.require(email, Role.ORGANIZER, Role.ADMIN);
        Event event;
        if (id == null) {
            if (actor.role != Role.ORGANIZER) throw forbidden();
            event = new Event();
            event.organizer = actor;
            event.status = DRAFT;
            event.reviewNote = "";
        } else {
            event = lock(id);
            requireManager(actor, event);
            if (!List.of(DRAFT, REJECTED, APPROVED).contains(event.status)) {
                throw conflict("This event cannot be edited in its current status.");
            }
        }
        if (!form.endsAt().isAfter(form.startsAt()) || !form.deadline().isBefore(form.startsAt())) {
            throw invalid("The deadline must precede the start, and the end must follow the start.");
        }
        if (!form.startsAt().isAfter(clock.now()) || !form.deadline().isAfter(clock.now()) && event.status != APPROVED) {
            throw invalid("Choose a future start and registration deadline.");
        }
        if (event.id != null) {
            long occupied = views.occupied(event);
            if (form.capacity() < occupied) throw conflict("Capacity cannot be below the number of held seats.");
            if (occupied > 0 && (form.eligibility() != event.eligibility
                    || !form.departmentId().equals(event.department.id)
                    || !Objects.equals(form.venueId(), event.venue == null ? null : event.venue.id)
                    || !form.startsAt().equals(event.startsAt) || !form.endsAt().equals(event.endsAt))) {
                throw conflict("Dates, venue and eligibility are locked once students hold seats.");
            }
            boolean scheduleChanged = !form.startsAt().equals(event.startsAt) || !form.endsAt().equals(event.endsAt)
                    || !Objects.equals(form.venueId(), event.venue == null ? null : event.venue.id);
            if (scheduleChanged && (event.status == APPROVED || bookings.findByEventIdOrderByStartsAt(id).stream()
                            .anyMatch(b -> b.status == BookingStatus.CONFIRMED || b.status == BookingStatus.PENDING))) {
                throw conflict("The schedule and venue are locked after approval or while there are active bookings.");
            }
        }
        Department department = departments.findById(form.departmentId()).orElseThrow(() -> missing("Department"));
        Category category = categories.findById(form.categoryId()).orElseThrow(() -> missing("Category"));
        if (!department.active || !category.active) throw invalid("Choose an active department and category.");
        Venue venue = form.venueId() == null ? null : venues.findById(form.venueId()).orElseThrow(() -> missing("Venue"));
        if (venue != null && (!venue.active || venue.capacity < form.capacity())) {
            throw invalid("Choose an available venue with enough capacity.");
        }
        event.title = form.title().strip();
        event.description = form.description().strip();
        event.category = category;
        event.department = department;
        event.venue = venue;
        event.startsAt = form.startsAt();
        event.endsAt = form.endsAt();
        event.deadline = form.deadline();
        event.capacity = form.capacity();
        event.eligibility = form.eligibility();
        event.interCollege = Boolean.TRUE.equals(form.interCollege());
        event.approvalRequired = Boolean.TRUE.equals(form.approvalRequired());
        event.requirements = form.requirements() == null ? "" : form.requirements().strip();
        events.saveAndFlush(event);
        journal.audit(actor, id == null ? "EVENT_CREATED" : "EVENT_UPDATED", "Event #" + event.id);
        return views.event(event, true);
    }

    @Transactional
    public void updateBanner(String email, long id, MultipartFile file) {
        Account actor = accounts.require(email, Role.ORGANIZER, Role.ADMIN);
        Event event = lock(id);
        requireManager(actor, event);
        if (List.of(COMPLETED, CANCELLED, PENDING_APPROVAL).contains(event.status)) {
            throw conflict("A banner cannot be updated in this event status.");
        }
        EventBanner banner = banners.save(BannerImages.decode(file));
        String previous = event.bannerId;
        event.bannerId = banner.id;
        if (previous != null) banners.deleteById(previous);
        journal.audit(actor, "EVENT_BANNER_UPDATED", "Event #" + id);
    }

    @Transactional
    public EventView transition(String email, long id, EventDecision decision) {
        Account actor = accounts.require(email, Role.ORGANIZER, Role.ADMIN);
        Event event = lock(id);
        requireManager(actor, event);
        EventStatus target = decision.status();
        boolean valid = switch (event.status) {
            case DRAFT, REJECTED -> target == PENDING_APPROVAL || target == CANCELLED;
            case PENDING_APPROVAL -> target == CANCELLED || (actor.role == Role.ADMIN && (target == APPROVED || target == REJECTED));
            case APPROVED -> target == CANCELLED || (target == ONGOING && !clock.now().isBefore(event.startsAt)
                    && clock.now().isBefore(event.endsAt)) || (target == COMPLETED && !clock.now().isBefore(event.endsAt));
            case ONGOING -> target == CANCELLED || (target == COMPLETED && !clock.now().isBefore(event.endsAt));
            case COMPLETED, CANCELLED -> false;
        };
        if (!valid) throw conflict("That status change is unavailable. Check the event schedule and your permissions.");
        if (List.of(PENDING_APPROVAL, APPROVED).contains(target) && !clock.now().isBefore(event.deadline)) {
            throw conflict("The registration deadline has passed.");
        }
        if (target == APPROVED && event.venue != null) {
            Venue venue = venues.lock(event.venue.id).orElseThrow(() -> missing("Venue"));
            entityManager.refresh(venue);
            if (!venue.active || venue.capacity < event.capacity) throw conflict("The selected venue is unavailable or too small.");
            List<Booking> reservations = bookings.findByEventIdOrderByStartsAt(id);
            if (reservations.stream().noneMatch(b -> b.status == BookingStatus.CONFIRMED && b.venue != null
                    && b.venue.id.equals(venue.id) && !b.startsAt.isAfter(event.startsAt) && !b.endsAt.isBefore(event.endsAt))) {
                reserveVenue(event, venue);
            }
        }
        event.status = target;
        String link = "/events/" + id;
        if (target == APPROVED || target == REJECTED) {
            event.reviewNote = decision.note() == null ? "" : decision.note().strip();
            journal.notify(event.organizer, event.title + (target == APPROVED ? " was approved." : " was rejected.")
                    + (event.reviewNote.isEmpty() ? "" : " See the event for the review note."), link);
        }
        if (target == CANCELLED || target == COMPLETED) {
            event.checkInToken = null;
            event.checkInUntil = null;
            for (Registration registration : registrations.findByEventIdOrderByCreatedAt(id)) {
                if (ReadModels.OCCUPIED.contains(registration.status) && target == CANCELLED) {
                    registration.status = RegistrationStatus.CANCELLED;
                    journal.notify(registration.student, event.title + " was cancelled.", link);
                } else if (registration.status == RegistrationStatus.PENDING) {
                    registration.status = RegistrationStatus.REJECTED;
                    journal.notify(registration.student, "Your pending registration closed for " + event.title + ".", link);
                }
            }
        }
        if (target == CANCELLED) {
            bookings.findByEventIdOrderByStartsAt(id).stream()
                    .filter(b -> b.status == BookingStatus.PENDING || b.status == BookingStatus.CONFIRMED)
                    .forEach(b -> b.status = BookingStatus.CANCELLED);
        }
        events.flush();
        journal.audit(actor, "EVENT_" + target, "Event #" + id);
        return views.event(event, true);
    }

    private void reserveVenue(Event event, Venue venue) {
        if (bookings.existsByVenueIdAndStatusAndStartsAtLessThanAndEndsAtGreaterThan(
                venue.id, BookingStatus.CONFIRMED, event.endsAt, event.startsAt)) {
            throw conflict("The venue is already booked during this event.");
        }
        Booking booking = new Booking();
        booking.event = event;
        booking.venue = venue;
        booking.startsAt = event.startsAt;
        booking.endsAt = event.endsAt;
        booking.status = BookingStatus.CONFIRMED;
        bookings.save(booking);
    }
}
