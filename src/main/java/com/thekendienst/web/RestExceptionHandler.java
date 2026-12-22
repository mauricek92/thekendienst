package com.thekendienst.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.thekendienst.session.OpenSessionException;
import com.thekendienst.session.SessionService;

@RestControllerAdvice
public class RestExceptionHandler {

    /** 409 with the open session's summary so the frontend can prompt to close it. */
    @ExceptionHandler(OpenSessionException.class)
    public ResponseEntity<SessionService.SessionSummary> handleOpenSession(OpenSessionException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ex.getSummary());
    }
}
