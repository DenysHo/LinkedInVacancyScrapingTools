package com.go.denys.selenium.automation.linkedin.jobs.scanner.exception;

/**
 * A scan is already running. Only one scan at a time: every scan opens its own Chrome and logs in to LinkedIn,
 * and two Chromes cannot share one saved profile. Mapped to HTTP 409 by {@link GlobalExceptionHandler}.
 */
public class ScanInProgressException extends RuntimeException {

    public ScanInProgressException() {
        super("A scan is already running, try again when it is finished");
    }
}
