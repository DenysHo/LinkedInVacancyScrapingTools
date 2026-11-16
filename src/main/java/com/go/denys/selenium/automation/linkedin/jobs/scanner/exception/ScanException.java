package com.go.denys.selenium.automation.linkedin.jobs.scanner.exception;

/**
 * Scanning failed (login, opening the search page, reading the job list ...).
 * Mapped to HTTP 502 by {@link GlobalExceptionHandler}, so the client can tell a failed scan from "no new ads".
 */
public class ScanException extends RuntimeException {

    public ScanException(String message) {
        super(message);
    }

    public ScanException(String message, Throwable cause) {
        super(message, cause);
    }
}
