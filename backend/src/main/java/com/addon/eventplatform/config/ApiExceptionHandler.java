package com.addon.eventplatform.config;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/**
 * Turns common validation and authentication failures into consistent JSON responses.
 * The frontend reads the `error` field to show useful messages beside forms.
 */
@RestControllerAdvice
public class ApiExceptionHandler {
    /** Returns field-specific messages when request DTO validation fails. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> invalidRequest(MethodArgumentNotValidException exception) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : exception.getBindingResult().getFieldErrors()) {
            errors.put(error.getField(), error.getDefaultMessage());
        }
        return errors;
    }

    /** Hides whether an email address exists when login credentials are incorrect. */
    @ExceptionHandler(BadCredentialsException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public Map<String, String> invalidCredentials() {
        return error("Invalid email or password");
    }

    /** Preserves service-selected HTTP status codes while returning a consistent error body. */
    @ExceptionHandler(ResponseStatusException.class)
    public org.springframework.http.ResponseEntity<Map<String, String>> statusError(
        ResponseStatusException exception) {
        return org.springframework.http.ResponseEntity.status(exception.getStatus())
            .body(error(exception.getReason() == null ? "Request failed" : exception.getReason()));
    }

    /** Creates the shared one-field error response used by this handler. */
    private Map<String, String> error(String message) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("error", message);
        return body;
    }
}
