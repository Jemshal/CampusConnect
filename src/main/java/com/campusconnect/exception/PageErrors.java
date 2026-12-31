package com.campusconnect.exception;

import com.campusconnect.controller.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;

@ControllerAdvice(assignableTypes = {CampusPages.class, ManagementPages.class, AdminPages.class})
public class PageErrors {
    @ExceptionHandler(CampusException.class)
    ModelAndView campus(CampusException error) {
        return page(error.status(), error.getMessage());
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MaxUploadSizeExceededException.class})
    ModelAndView malformed() { return page(HttpStatus.BAD_REQUEST, "Check the requested address or upload size."); }

    private ModelAndView page(HttpStatus status, String detail) {
        var model = new ModelAndView("errors/problem");
        model.setStatus(status);
        model.addObject("status", status.value());
        model.addObject("heading", status.getReasonPhrase());
        model.addObject("detail", detail);
        return model;
    }
}
