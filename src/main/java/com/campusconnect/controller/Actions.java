package com.campusconnect.controller;

import com.campusconnect.exception.CampusException;
import static com.campusconnect.exception.CampusException.invalid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.validation.BindingResult;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

final class Actions {
    private Actions() {}

    static void requireValid(BindingResult errors) {
        if (errors.hasFieldErrors()) {
            var first = errors.getFieldError();
            throw invalid("Check " + first.getField() + ": " + first.getDefaultMessage());
        }
        if (errors.hasErrors()) throw invalid("Correct the form and try again.");
    }

    static String run(RedirectAttributes flash, String message, String destination, Runnable action) {
        try {
            action.run();
            return success(flash, message, destination);
        } catch (CampusException exception) {
            if (exception.status().value() == 403 || exception.status().value() == 404) throw exception;
            flash.addFlashAttribute("failure", exception.getMessage());
        } catch (DataIntegrityViolationException exception) {
            flash.addFlashAttribute("failure", "This change conflicts with an existing record.");
        }
        return "redirect:" + destination;
    }

    static String success(RedirectAttributes flash, String message, String destination) {
        flash.addFlashAttribute("success", message);
        return "redirect:" + destination;
    }
}
