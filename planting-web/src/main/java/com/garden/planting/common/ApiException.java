package com.garden.planting.common;

import java.util.List;
import org.springframework.http.HttpStatus;

/**
 * Base for every error the API reports on purpose. The message is written for
 * garden staff and is shown in the UI as is.
 */
public abstract class ApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient List<String> details;

    protected ApiException(String message, List<String> details) {
        super(message);
        this.details = List.copyOf(details);
    }

    public abstract HttpStatus status();

    /** Short machine-readable kind so the UI can react (e.g. offer a reload). */
    public abstract String kind();

    public List<String> details() {
        return details;
    }
}
