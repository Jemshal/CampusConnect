package com.campusconnect.controller;

import com.campusconnect.config.CampusClock;
import com.campusconnect.dto.Forms.*;
import com.campusconnect.entity.EventBanner;
import com.campusconnect.enums.*;
import com.campusconnect.exception.CampusException;
import com.campusconnect.service.*;
import com.campusconnect.service.Catalog.Kind;
import com.campusconnect.util.CertificatePdf;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class CampusPages {
    private final Accounts accounts;
    private final Events events;
    private final Participation participation;
    private final Catalog catalog;
    private final Dashboards dashboards;
    private final Journal journal;
    private final CertificatePdf pdf;
    private final CampusClock clock;

    public CampusPages(Accounts accounts, Events events, Participation participation, Catalog catalog,
                       Dashboards dashboards, Journal journal, CertificatePdf pdf, CampusClock clock) {
        this.accounts = accounts;
        this.events = events;
        this.participation = participation;
        this.catalog = catalog;
        this.dashboards = dashboards;
        this.journal = journal;
        this.pdf = pdf;
        this.clock = clock;
    }

    @GetMapping("/")
    String home(Model model) {
        model.addAttribute("featured", events.browse("", null, null, null, EventStatus.APPROVED, 0)
                .items().stream().filter(event -> event.startsAt().isAfter(clock.now())).limit(3).toList());
        return "index";
    }

    @GetMapping("/login")
    String login() { return "auth/login"; }

    @GetMapping("/register")
    String signup(Model model) {
        model.addAttribute("signup", new Signup("", "", "", "", null));
        return signupPage(model);
    }

    @PostMapping("/register")
    String signup(@Valid @ModelAttribute("signup") Signup form, BindingResult errors, Model model, RedirectAttributes flash) {
        if (!errors.hasErrors()) {
            try {
                accounts.signup(form);
                return Actions.success(flash, "Account created. You can now sign in.", "/login");
            } catch (CampusException ex) {
                errors.reject("registration", ex.getMessage());
            } catch (org.springframework.dao.DataIntegrityViolationException ex) {
                errors.reject("registration", "An account already uses that email address.");
            }
        }
        return signupPage(model);
    }

    private String signupPage(Model model) {
        model.addAttribute("departments", catalog.list(Kind.DEPARTMENTS, true));
        return "auth/register";
    }

    @GetMapping("/events")
    String browse(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) Long category,
                  @RequestParam(required = false) Long department, @RequestParam(required = false) Boolean interCollege,
                  @RequestParam(required = false) EventStatus status, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("slice", events.browse(q, category, department, interCollege, status, page));
        model.addAttribute("categories", catalog.list(Kind.CATEGORIES, true));
        model.addAttribute("departments", catalog.list(Kind.DEPARTMENTS, true));
        model.addAttribute("statuses", Events.PUBLISHED);
        model.addAttribute("q", q);
        model.addAttribute("category", category);
        model.addAttribute("department", department);
        model.addAttribute("interCollege", interCollege);
        model.addAttribute("status", status);
        return "events/list";
    }

    @GetMapping("/events/{id}")
    String detail(Principal user, @PathVariable long id, Model model) {
        String email = user == null ? null : user.getName();
        var event = events.detail(id, email);
        model.addAttribute("event", event);
        model.addAttribute("results", participation.results(email, id));
        model.addAttribute("open", event.status() == EventStatus.APPROVED && clock.now().isBefore(event.deadline()));
        if (email != null) {
            var account = accounts.profile(email);
            if (account.role() == Role.STUDENT) model.addAttribute("registration", participation.forStudent(email, id));
        }
        return "events/detail";
    }

    @GetMapping("/events/{id}/banner")
    ResponseEntity<byte[]> banner(Principal user, @PathVariable long id) {
        EventBanner banner = events.banner(id, user == null ? null : user.getName());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.parseMediaType(banner.mediaType))
                .body(banner.contents);
    }

    @GetMapping("/dashboard")
    String dashboard(Principal user, Model model) {
        model.addAttribute("dashboard", dashboards.get(user.getName()));
        return "dashboard";
    }

    @GetMapping("/profile")
    String profile(Principal user, Model model) {
        var account = accounts.profile(user.getName());
        model.addAttribute("profile", new Profile(account.name(), account.departmentId(), account.interests()));
        return profilePage(model);
    }

    @PostMapping("/profile")
    String profile(Principal user, @Valid @ModelAttribute("profile") Profile form, BindingResult errors,
                   Model model, RedirectAttributes flash) {
        if (!errors.hasErrors()) {
            try {
                accounts.update(user.getName(), form);
                return Actions.success(flash, "Profile updated.", "/profile");
            } catch (CampusException ex) {
                errors.reject("profile", ex.getMessage());
            }
        }
        return profilePage(model);
    }

    private String profilePage(Model model) {
        model.addAttribute("departments", catalog.list(Kind.DEPARTMENTS, true));
        return "profile";
    }

    @GetMapping("/notifications")
    String notifications(Principal user, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("slice", journal.inbox(accounts.require(user.getName()).id, page));
        return "notifications";
    }

    @PostMapping("/notifications/{id}/read")
    String read(Principal user, @PathVariable long id, RedirectAttributes flash) {
        return Actions.run(flash, "Notification marked as read.", "/notifications",
                () -> journal.read(accounts.require(user.getName()).id, id));
    }

    @PostMapping("/notifications/read-all")
    String allRead(Principal user, RedirectAttributes flash) {
        journal.readAll(accounts.require(user.getName()).id);
        return Actions.success(flash, "All notifications marked as read.", "/notifications");
    }

    @GetMapping("/student/registrations")
    String registrations(Principal user, Model model) {
        model.addAttribute("registrations", participation.mine(user.getName()));
        model.addAttribute("now", clock.now());
        return "student/registrations";
    }

    @PostMapping("/student/events/{event}/register")
    String register(Principal user, @PathVariable long event, RedirectAttributes flash) {
        return Actions.run(flash, "Registration submitted. View its status here.", "/events/" + event,
                () -> participation.register(user.getName(), event));
    }

    @PostMapping("/student/registrations/{id}/cancel")
    String cancel(Principal user, @PathVariable long id, RedirectAttributes flash) {
        return Actions.run(flash, "Registration cancelled.", "/student/registrations",
                () -> participation.cancel(user.getName(), id));
    }

    @GetMapping("/student/attendance")
    String attendance(Principal user, Model model) {
        model.addAttribute("records", participation.mine(user.getName()).stream().filter(r -> r.attended() != null
                || r.eventStatus() == EventStatus.COMPLETED && r.status() == RegistrationStatus.CONFIRMED).toList());
        return "student/attendance";
    }

    @GetMapping("/check-in/{event}")
    String checkIn(Principal user, @PathVariable long event, @RequestParam(defaultValue = "") String token, Model model) {
        model.addAttribute("event", events.detail(event, user.getName()));
        model.addAttribute("token", token.length() <= 64 ? token : "");
        return "student/check-in";
    }

    @PostMapping("/check-in/{event}")
    String checkIn(Principal user, @PathVariable long event, @Valid @ModelAttribute CheckIn form, BindingResult errors,
                   RedirectAttributes flash) {
        return Actions.run(flash, "Your attendance was recorded.", "/student/attendance", () -> {
            Actions.requireValid(errors);
            participation.checkIn(user.getName(), event, form.token());
        });
    }

    @GetMapping("/student/certificates")
    String certificates(Principal user, Model model) {
        model.addAttribute("certificates", participation.certificates(user.getName()));
        return "student/certificates";
    }

    @GetMapping("/student/certificates/{code}/download")
    ResponseEntity<byte[]> download(Principal user, @PathVariable String code) {
        return pdf.download(participation.download(user.getName(), code));
    }

    @GetMapping({"/certificates/verify", "/certificates/verify/{code}"})
    String verify(@PathVariable(required = false) String code, @RequestParam(name = "code", required = false) String search, Model model) {
        String key = code == null ? search : code;
        if (key != null && !key.isBlank()) model.addAttribute("certificate", participation.verify(key.strip()));
        return "events/verify";
    }

    @PostMapping("/student/events/{event}/feedback")
    String feedback(Principal user, @PathVariable long event, @Valid @ModelAttribute FeedbackForm form, BindingResult errors,
                    RedirectAttributes flash) {
        return Actions.run(flash, "Feedback submitted.", "/events/" + event, () -> {
            Actions.requireValid(errors);
            participation.submitFeedback(user.getName(), event, form);
        });
    }
}
