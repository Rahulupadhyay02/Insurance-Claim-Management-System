package com.rahul.insurance.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * An error with a specific HTTP status, e.g. 401, 403, 423 or 429.
 */
@Getter
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }
}
