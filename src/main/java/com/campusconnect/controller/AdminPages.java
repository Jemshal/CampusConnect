package com.campusconnect.controller;

import com.campusconnect.dto.Forms.*;
import com.campusconnect.enums.*;
import com.campusconnect.exception.CampusException;
import com.campusconnect.service.*;
import com.campusconnect.service.Catalog.Kind;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.Locale;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class AdminPages {
    private final Accounts accounts;
    private final Events events;
    private final Catalog catalog;
    private final Bookings bookings;
    private final Journal journal;
    private final Dashboards dashboards;

    public AdminPages(Accounts accounts, Events events, Catalog catalog, Bookings bookings, Journal journal, Dashboards dashboards) {
        this.accounts = accounts;
        this.events = events;
        this.catalog = catalog;
        this.bookings = bookings;
        this.journal = journal;
        this.dashboards = dashboards;
    }

    @GetMapping({"/users", "/organizers"})
    String users(Principal user, jakarta.servlet.http.HttpServletRequest request,
                 @RequestParam(defaultValue = "0") int page, Model model) {
        boolean organizers = request.getRequestURI().endsWith("/organizers");
        model.addAttribute("organizers", organizers);
        model.addAttribute("slice", accounts.list(user.getName(), organizers ? Role.ORGANIZER : Role.STUDENT, page));
        model.addAttribute("pagePath", organizers ? "/admin/organizers" : "/admin/users");
        return "admin/users";
    }

    @GetMapping("/organizers/new")
    String organizerForm(Model model) {
        model.addAttribute("signup", new Signup("", "", "", "", null));
        return organizerFormPage(model);
    }

    @PostMapping("/organizers/new")
    String organizer(Principal user, @Valid @ModelAttribute("signup") Signup form, BindingResult errors, Model model,
                     RedirectAttributes flash) {
        if (!errors.hasErrors()) {
            try {
                accounts.createOrganizer(user.getName(), form);
                return Actions.success(flash, "Organizer created. Enable the account when approved.", "/admin/organizers");
            } catch (CampusException ex) {
                errors.reject("organizer", ex.getMessage());
            } catch (org.springframework.dao.DataIntegrityViolationException ex) {
                errors.reject("organizer", "An account already uses that email address.");
            }
        }
        return organizerFormPage(model);
    }

    private String organizerFormPage(Model model) {
        model.addAttribute("organizerForm", true);
        model.addAttribute("departments", catalog.list(Kind.DEPARTMENTS, true));
        return "auth/register";
    }

    @PostMapping("/users/{id}/state")
    String state(Principal user, @PathVariable long id, @Valid @ModelAttribute AccountState form, BindingResult errors,
                 @RequestParam(defaultValue = "STUDENT") Role role, RedirectAttributes flash) {
        return Actions.run(flash, "Account updated.", role == Role.ORGANIZER ? "/admin/organizers" : "/admin/users", () -> {
            Actions.requireValid(errors);
            accounts.setState(user.getName(), id, form.enabled());
        });
    }

    @GetMapping({"/events", "/approvals"})
    String events(Principal user, jakarta.servlet.http.HttpServletRequest request,
                  @RequestParam(defaultValue = "0") int page, Model model) {
        boolean pending = request.getRequestURI().endsWith("/approvals");
        model.addAttribute("slice", events.managed(user.getName(), pending ? EventStatus.PENDING_APPROVAL : null, page));
        model.addAttribute("heading", pending ? "Pending approvals" : "All events");
        model.addAttribute("pagePath", pending ? "/admin/approvals" : "/admin/events");
        return "organizer/events";
    }

    @GetMapping("/catalog/{kind}")
    String catalog(@PathVariable String kind, @RequestParam(required = false) Long edit, Model model) {
        Kind type = kind(kind);
        var items = catalog.list(type, false);
        model.addAttribute("kind", type);
        model.addAttribute("slug", kind);
        model.addAttribute("items", items);
        model.addAttribute("item", edit == null ? null : items.stream().filter(row -> row.id().equals(edit)).findFirst()
                .orElseThrow(() -> CampusException.missing("Catalog item")));
        return "admin/catalog";
    }

    @PostMapping("/catalog/{kind}")
    String catalog(Principal user, @PathVariable String kind, @RequestParam(required = false) Long id,
                   @Valid @ModelAttribute CatalogForm form, BindingResult errors, RedirectAttributes flash) {
        Kind type = kind(kind);
        return Actions.run(flash, "Catalog entry saved.", "/admin/catalog/" + type.name().toLowerCase(Locale.ROOT), () -> {
            Actions.requireValid(errors);
            catalog.save(user.getName(), type, id, form);
        });
    }

    @GetMapping("/bookings")
    String bookings(Principal user, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("slice", bookings.all(user.getName(), page));
        return "admin/bookings";
    }

    @PostMapping("/bookings/{id}")
    String booking(Principal user, @PathVariable long id, @Valid @ModelAttribute BookingDecision form, BindingResult errors,
                   RedirectAttributes flash) {
        return Actions.run(flash, "Booking updated.", "/admin/bookings", () -> {
            Actions.requireValid(errors);
            bookings.decide(user.getName(), id, form.status());
        });
    }

    @GetMapping("/reports")
    String reports(Principal user, Model model) {
        model.addAttribute("dashboard", dashboards.get(user.getName()));
        return "admin/reports";
    }

    @GetMapping("/audit")
    String audit(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("slice", journal.auditLog(page));
        return "admin/audit";
    }

    private Kind kind(String name) {
        try {
            return Kind.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw CampusException.missing("Catalog");
        }
    }
}
