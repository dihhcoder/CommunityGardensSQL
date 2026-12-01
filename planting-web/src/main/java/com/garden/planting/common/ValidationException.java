package com.garden.planting.common;

import java.util.List;
import org.springframework.http.HttpStatus;

/** Input or business-rule failure. Nothing was saved. */
public class ValidationException extends ApiException {

    private static final long serialVersionUID = 1L;

    public ValidationException(String message) {
        super(message, List.of());
    }

    public ValidationException(String message, List<String> details) {
        super(message, details);
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.UNPROCESSABLE_CONTENT;
    }

    @Override
    public String kind() {
        return "validation";
    }
}
