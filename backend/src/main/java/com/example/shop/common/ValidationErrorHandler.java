package com.example.shop.common;

import java.util.LinkedHashMap;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Tells the form which field is wrong, in plain words. */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ValidationErrorHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail invalid(MethodArgumentNotValidException ex) {
        var errors = new LinkedHashMap<String, String>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fe.getField(), message(fe));
        }
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Please check the highlighted fields");
        problem.setProperty("errors", errors);
        return problem;
    }

    private static String message(FieldError fe) {
        String field = fe.getField();
        return switch (fe.getCode() == null ? "" : fe.getCode()) {
            case "NotBlank", "NotNull" -> "Required";
            case "Email" -> "Enter a valid email address";
            case "AssertTrue" -> "Please accept to continue";
            case "Pattern" -> field.endsWith("phone") ? "Enter a 10 digit mobile number"
                    : field.endsWith("pinCode") ? "Enter a 6 digit PIN code" : "Invalid value";
            case "Size" -> "Too long or too short";
            default -> "Invalid value";
        };
    }
}
