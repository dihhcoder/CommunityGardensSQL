package com.garden.planting.common;

import java.util.List;
import org.springframework.http.HttpStatus;

/**
 * The save needs the user to review something first (like the console's "Continue? [y/N]" prompts).
 * Nothing was saved; the page shows the details and can resend with the matching confirmation.
 */
public class ReviewRequiredException extends ApiException {

    private static final long serialVersionUID = 1L;

    private final String confirm;

    public ReviewRequiredException(String message, String confirm, List<String> details) {
        super(message, details);
        this.confirm = confirm;
    }

    /** Name of the request flag that confirms this review. */
    public String confirm() {
        return confirm;
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.CONFLICT;
    }

    @Override
    public String kind() {
        return "review";
    }
}
