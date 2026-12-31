package com.campusconnect.controller;

import com.campusconnect.dto.Forms.*;
import com.campusconnect.dto.Views.*;
import com.campusconnect.enums.Eligibility;
import com.campusconnect.exception.CampusException;
import com.campusconnect.service.*;
import com.campusconnect.service.Catalog.Kind;
import com.campusconnect.util.QrImage;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/manage/events")
public class ManagementPages {
    private final Events events;
    private final Accounts accounts;
    private final Catalog catalog;
    private final Participation participation;
    private final Bookings bookings;

    public ManagementPages(Events events, Accounts accounts, Catalog catalog, Participation participation, Bookings bookings) {
        this.events = events;
        this.accounts = accounts;
        this.catalog = catalog;
        this.participation = participation;
        this.bookings = bookings;
    }

    @GetMapping
    String list(Principal user, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("slice", events.managed(user.getName(), null, page));
        model.addAttribute("heading", "My events");
        model.addAttribute("pagePath", "/manage/events");
        return "organizer/events";
    }

    @GetMapping("/new")
    String create(Model model) {
        model.addAttribute("eventForm", new EventForm("", "", null, null, null, null, null, null, 30,
                Eligibility.ALL, false, false, ""));
        return formPage(model, null);
    }

    @GetMapping("/{id}/edit")
    String edit(Principal user, @PathVariable long id, Model model) {
        EventView event = managed(user, id);
        model.addAttribute("eventForm", new EventForm(event.title(), event.description(), event.categoryId(),
                event.departmentId(), event.venueId(), event.startsAt(), event.endsAt(), event.deadline(), event.capacity(),
                event.eligibility(), event.interCollege(), event.approvalRequired(), event.requirements()));
        return formPage(model, id);
    }

    @PostMapping({"/new", "/{id}/edit"})
    String save(Principal user, @PathVariable(required = false) Long id, @Valid @ModelAttribute("eventForm") EventForm form,
                BindingResult errors, Model model, RedirectAttributes flash) {
        if (id != null) managed(user, id);
        if (!errors.hasErrors()) {
            try {
                EventView result = events.save(user.getName(), id, form);
                return Actions.success(flash, id == null ? "Event draft created." : "Event updated.", path(result.id(), ""));
            } catch (CampusException ex) {
                if (ex.status().is4xxClientError() && ex.status().value() == 403) throw ex;
                errors.reject("event", ex.getMessage());
            }
        }
        return formPage(model, id);
    }

    private String formPage(Model model, Long id) {
        model.addAttribute("eventId", id);
        model.addAttribute("departments", catalog.list(Kind.DEPARTMENTS, true));
        model.addAttribute("categories", catalog.list(Kind.CATEGORIES, true));
        model.addAttribute("venues", catalog.list(Kind.VENUES, true));
        return "organizer/event-form";
    }

    @GetMapping({"/{id}", "/{id}/{section:participants|attendance|certificates|bookings|results|feedback}"})
    String workspace(Principal user, @PathVariable long id, @PathVariable(required = false) String section, Model model) {
        EventView event = managed(user, id);
        String active = section == null ? "overview" : section;
        model.addAttribute("event", event);
        model.addAttribute("section", active);
        switch (active) {
            case "participants", "attendance", "certificates" -> {
                model.addAttribute("participants", participation.participants(user.getName(), id));
                model.addAttribute("metrics", participation.metrics(user.getName(), id));
            }
            case "bookings" -> {
                model.addAttribute("bookings", bookings.forEvent(user.getName(), id));
                model.addAttribute("venues", catalog.list(Kind.VENUES, true));
                model.addAttribute("resources", catalog.list(Kind.RESOURCES, true));
            }
            case "results" -> model.addAttribute("results", participation.results(user.getName(), id));
            case "feedback" -> {
                model.addAttribute("feedback", participation.feedback(user.getName(), id));
                model.addAttribute("metrics", participation.metrics(user.getName(), id));
            }
            default -> { }
        }
        return "organizer/workspace";
    }

    @PostMapping("/{id}/status")
    String status(Principal user, @PathVariable long id, @Valid @ModelAttribute EventDecision form, BindingResult errors,
                  RedirectAttributes flash) {
        return Actions.run(flash, "Event status updated.", path(id, ""), () -> {
            Actions.requireValid(errors);
            events.transition(user.getName(), id, form);
        });
    }

    @PostMapping("/{id}/banner")
    String banner(Principal user, @PathVariable long id, @RequestParam MultipartFile file, RedirectAttributes flash) {
        return Actions.run(flash, "Banner updated.", path(id, ""), () -> events.updateBanner(user.getName(), id, file));
    }

    @PostMapping("/{id}/participants/{registration}")
    String registration(Principal user, @PathVariable long id, @PathVariable long registration,
                        @Valid @ModelAttribute RegistrationDecision form, BindingResult errors, RedirectAttributes flash) {
        return Actions.run(flash, "Registration status updated.", path(id, "/participants"), () -> {
            Actions.requireValid(errors);
            participation.decide(user.getName(), id, registration, form.status());
        });
    }

    @PostMapping("/{id}/attendance/{registration}")
    String attend(Principal user, @PathVariable long id, @PathVariable long registration, @Valid @ModelAttribute AttendanceForm form,
                  BindingResult errors, RedirectAttributes flash) {
        return Actions.run(flash, "Attendance saved.", path(id, "/attendance"), () -> {
            Actions.requireValid(errors);
            participation.manualAttendance(user.getName(), id, registration, form.present());
        });
    }

    @PostMapping("/{id}/attendance-window")
    String attendanceWindow(Principal user, @PathVariable long id, @Valid @ModelAttribute Window form, BindingResult errors,
                            RedirectAttributes flash) {
        return Actions.run(flash, "QR check-in is open.", path(id, "/attendance"), () -> {
            Actions.requireValid(errors);
            var window = participation.openWindow(user.getName(), id, form.minutes());
            flash.addFlashAttribute("window", window);
            flash.addFlashAttribute("qr", QrImage.dataUrl(window.url()));
        });
    }

    @PostMapping("/{id}/certificates/{registration}")
    String issue(Principal user, @PathVariable long id, @PathVariable long registration, RedirectAttributes flash) {
        return Actions.run(flash, "Certificate issued.", path(id, "/certificates"),
                () -> participation.issue(user.getName(), id, registration));
    }

    @PostMapping("/{id}/bookings")
    String book(Principal user, @PathVariable long id, @Valid @ModelAttribute BookingForm form,
                BindingResult errors, RedirectAttributes flash) {
        return Actions.run(flash, "Booking request submitted.", path(id, "/bookings"), () -> {
            Actions.requireValid(errors);
            bookings.request(user.getName(), id, form);
        });
    }

    @PostMapping("/{id}/bookings/{booking}")
    String booking(Principal user, @PathVariable long id, @PathVariable long booking,
                   @Valid @ModelAttribute BookingDecision form, BindingResult errors, RedirectAttributes flash) {
        return Actions.run(flash, "Booking updated.", path(id, "/bookings"), () -> {
            Actions.requireValid(errors);
            bookings.decide(user.getName(), booking, form.status());
        });
    }

    @PostMapping("/{id}/results")
    String results(Principal user, @PathVariable long id, @Valid @ModelAttribute ResultForm form,
                   BindingResult errors, RedirectAttributes flash) {
        return Actions.run(flash, "Result published.", path(id, "/results"), () -> {
            Actions.requireValid(errors);
            participation.publish(user.getName(), id, form);
        });
    }

    private EventView managed(Principal user, long id) {
        var actor = accounts.require(user.getName());
        events.requireManager(actor, events.get(id));
        return events.detail(id, user.getName());
    }

    private String path(long event, String section) { return "/manage/events/" + event + section; }
}
