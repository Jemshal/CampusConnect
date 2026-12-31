package com.campusconnect.controller;

import com.campusconnect.service.*;
import com.campusconnect.config.CampusClock;
import java.security.Principal;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@ControllerAdvice(assignableTypes = {CampusPages.class, ManagementPages.class, AdminPages.class})
public class PageContext {
    private final Accounts accounts;
    private final Journal journal;
    private final CampusClock clock;

    public PageContext(Accounts accounts, Journal journal, CampusClock clock) {
        this.accounts = accounts;
        this.journal = journal;
        this.clock = clock;
    }

    @ModelAttribute
    void viewer(Principal user, Model model) {
        model.addAttribute("campusNow", clock.now());
        if (user != null) {
            var viewer = accounts.profile(user.getName());
            model.addAttribute("viewer", viewer);
            model.addAttribute("unread", journal.unread(viewer.id()));
        }
    }
}
