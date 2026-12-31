package com.campusconnect.config;

import com.campusconnect.entity.*;
import com.campusconnect.enums.*;
import com.campusconnect.repository.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("dev")
public class DemoData implements ApplicationRunner {
    private final DepartmentRepository departments;
    private final CategoryRepository categories;
    private final VenueRepository venues;
    private final ResourceRepository resources;
    private final AccountRepository users;
    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final AttendanceRepository attendance;
    private final PasswordEncoder encoder;
    private final CampusClock clock;
    private final String adminPassword;
    private final String demoPassword;

    public DemoData(DepartmentRepository departments, CategoryRepository categories, VenueRepository venues,
                    ResourceRepository resources, AccountRepository users, EventRepository events,
                    RegistrationRepository registrations, AttendanceRepository attendance, PasswordEncoder encoder, CampusClock clock,
                    @Value("${campus.admin-password}") String adminPassword, @Value("${campus.demo-password}") String demoPassword) {
        this.departments = departments;
        this.categories = categories;
        this.venues = venues;
        this.resources = resources;
        this.users = users;
        this.events = events;
        this.registrations = registrations;
        this.attendance = attendance;
        this.encoder = encoder;
        this.clock = clock;
        this.adminPassword = adminPassword;
        this.demoPassword = demoPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Department cs = department("Computer Science");
        Department commerce = department("Commerce");
        Department english = department("English");
        for (String name : List.of("Hackathons", "Workshops", "Seminars", "Technical competitions", "Cultural events",
                "Sports", "Career development", "Other events")) category(name);
        Venue lab = venue("Innovation Lab", "Science Block · Level 2", 60);
        Venue hall = venue("College Auditorium", "Main Block · Ground floor", 250);
        if (resources.findByName("Portable projector").isEmpty()) {
            Resource projector = new Resource();
            projector.name = "Portable projector";
            projector.description = "HDMI projector with carrying case";
            resources.save(projector);
        }
        if (!adminPassword.isBlank()) account("Campus Administrator", "admin@campusconnect.test", Role.ADMIN, cs, adminPassword);
        if (demoPassword.isBlank()) return;
        Account a = account("Anjali Thomas", "organizer1@campusconnect.test", Role.ORGANIZER, cs, demoPassword);
        Account b = account("Nikhil Varghese", "organizer2@campusconnect.test", Role.ORGANIZER, commerce, demoPassword);
        Account student = account("Maya Joseph", "student1@campusconnect.test", Role.STUDENT, cs, demoPassword);
        Account second = account("Arun Mathew", "student2@campusconnect.test", Role.STUDENT, commerce, demoPassword);
        account("Sara Nair", "student3@campusconnect.test", Role.STUDENT, english, demoPassword);
        LocalDateTime date = clock.now().toLocalDate().atTime(10, 0);
        Event hackathon = event("Inter-College Hackathon", "Build a working prototype with a team and present it to faculty reviewers.",
                "Hackathons", cs, a, null, date.plusDays(5), 100, true, true, EventStatus.APPROVED);
        Event workshop = event("Java Full Stack Workshop", "Build a form backed by Spring MVC, Thymeleaf, and MySQL.",
                "Workshops", cs, a, null, date.plusDays(2), 40, false, false, EventStatus.APPROVED);
        event("AI and Machine Learning Seminar", "An introductory seminar with a student-led discussion.",
                "Seminars", cs, a, null, date.plusDays(8), 80, false, false, EventStatus.APPROVED);
        Event competition = event("Coding Competition", "Solve programming problems individually in a timed round.", "Technical competitions",
                cs, a, lab, date.minusDays(5), 45, true, false, EventStatus.COMPLETED);
        event("Cultural Fest", "Performances from participating departments.", "Cultural events", english, b, hall,
                date.plusDays(12), 200, true, false, EventStatus.PENDING_APPROVAL);
        event("Career Guidance Programme", "A faculty session on internships, resumes and interview preparation.",
                "Career development", commerce, b, hall, date.minusDays(8), 80, false, false, EventStatus.COMPLETED);
        Registration past = register(competition, student, RegistrationStatus.CONFIRMED);
        if (past.status == RegistrationStatus.CONFIRMED && attendance.findByRegistrationId(past.id).isEmpty()) {
            Attendance record = new Attendance();
            record.registration = past;
            record.present = true;
            record.markedBy = a;
            record.markedAt = java.time.Instant.now();
            attendance.save(record);
        }
        if (workshop.deadline.isAfter(clock.now())) register(workshop, student, RegistrationStatus.CONFIRMED);
        if (hackathon.deadline.isAfter(clock.now())) register(hackathon, second, RegistrationStatus.PENDING);
    }

    private Department department(String name) {
        return departments.findByName(name).orElseGet(() -> {
            Department department = new Department();
            department.name = name;
            return departments.save(department);
        });
    }

    private Category category(String name) {
        return categories.findByName(name).orElseGet(() -> {
            Category category = new Category();
            category.name = name;
            return categories.save(category);
        });
    }

    private Venue venue(String name, String location, int capacity) {
        return venues.findByName(name).orElseGet(() -> {
            Venue venue = new Venue();
            venue.name = name;
            venue.location = location;
            venue.capacity = capacity;
            return venues.save(venue);
        });
    }

    private Account account(String name, String email, Role role, Department department, String password) {
        if (password.length() < 10 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Development passwords must contain at least 10 characters and at most 72 UTF-8 bytes.");
        }
        return users.findByEmail(email).orElseGet(() -> {
            Account account = new Account();
            account.name = name;
            account.email = email;
            account.role = role;
            account.department = department;
            account.interests = "";
            account.passwordHash = encoder.encode(password);
            return users.save(account);
        });
    }

    private Event event(String title, String description, String category, Department department, Account organizer,
                        Venue venue, LocalDateTime start, int capacity, boolean interCollege, boolean approval, EventStatus status) {
        return events.findByTitle(title).orElseGet(() -> {
            Event event = new Event();
            event.title = title;
            event.description = description;
            event.category = category(category);
            event.department = department;
            event.organizer = organizer;
            event.venue = venue;
            event.startsAt = start;
            event.endsAt = start.plusHours(3);
            event.deadline = start.minusHours(12);
            event.capacity = capacity;
            event.interCollege = interCollege;
            event.approvalRequired = approval;
            event.status = status;
            event.eligibility = Eligibility.ALL;
            event.requirements = "Bring your college ID.";
            event.reviewNote = "";
            return events.save(event);
        });
    }

    private Registration register(Event event, Account student, RegistrationStatus status) {
        var existing = registrations.findByStudentIdAndEventId(student.id, event.id);
        if (existing.isPresent()) return existing.get();
        Registration registration = new Registration();
        registration.event = event;
        registration.student = student;
        registration.status = status;
        return registrations.save(registration);
    }
}
