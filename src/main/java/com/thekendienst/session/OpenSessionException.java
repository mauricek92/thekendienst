package com.thekendienst.session;

/** Thrown when a login is attempted while another session is still open. */
public class OpenSessionException extends RuntimeException {

    private final SessionService.SessionSummary summary;

    public OpenSessionException(SessionService.SessionSummary summary) {
        super("another session is still open");
        this.summary = summary;
    }

    public SessionService.SessionSummary getSummary() {
        return summary;
    }
}
