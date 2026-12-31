package com.campusconnect.exception;

import com.campusconnect.controller.api.ApiController;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice(assignableTypes = ApiController.class)
public class ApiErrors {
    @ExceptionHandler(CampusException.class)
    ProblemDetail campus(CampusException error) { return ProblemDetail.forStatusAndDetail(error.status(), error.getMessage()); }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validation(MethodArgumentNotValidException error) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Correct the indicated fields.");
        problem.setProperty("errors", error.getBindingResult().getFieldErrors().stream()
                .map(field -> java.util.Map.of("field", field.getField(), "message",
                        java.util.Objects.toString(field.getDefaultMessage(), "Invalid value"))).toList());
        return problem;
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MaxUploadSizeExceededException.class})
    ProblemDetail malformed() { return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "The request contains invalid data."); }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail duplicate() { return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "A record conflicts with existing data."); }
}
