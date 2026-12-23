package com.thekendienst.session;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.thekendienst.user.UserSummary;

@RestController
@RequestMapping("/api")
public class SessionController {

    public record StartSessionRequest(Long userId, BigDecimal startCash) {
    }

    public record SaleLineRequest(Long productId, Integer quantity) {
    }

    private final SessionService sessionService;

    public SessionController(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @GetMapping("/users")
    public List<UserSummary> searchUsers(@RequestParam(required = false) String query) {
        return sessionService.searchUsers(query);
    }

    @PostMapping("/sessions")
    public SessionService.SessionSummary startSession(@RequestBody StartSessionRequest request) {
        try {
            return sessionService.startSession(request.userId(), request.startCash());
        } catch (RuntimeException error) {
            if (!isSingleOpenSessionConstraintViolation(error)) {
                throw error;
            }
            SessionService.SessionSummary open = sessionService.getOpenSession();
            if (open == null) {
                throw error;
            }
            throw new OpenSessionException(open);
        }
    }

    private boolean isSingleOpenSessionConstraintViolation(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (current instanceof SQLException sqlException
                    && "23505".equals(sqlException.getSQLState())
                    && sqlException.getMessage() != null
                    && sqlException.getMessage().contains("sales_session_one_open_idx")) {
                return true;
            }
        }
        return false;
    }

    @GetMapping("/sessions/open")
    public SessionService.SessionSummary openSession() {
        return sessionService.getOpenSession();
    }

    @GetMapping("/sessions/{id}/summary")
    public SessionService.SessionSummary summary(@PathVariable Long id) {
        return sessionService.getSummary(id);
    }

    @PostMapping("/sessions/{id}/lines")
    public SessionService.SessionSummary addLine(@PathVariable Long id, @RequestBody SaleLineRequest request) {
        return sessionService.addLine(id, request.productId(), request.quantity());
    }

    @PostMapping("/sessions/{id}/close")
    public SessionService.SessionSummary close(@PathVariable Long id) {
        return sessionService.closeSession(id);
    }

    @DeleteMapping("/sessions/{id}/lines/last")
    public SessionService.SessionSummary revertLastLine(@PathVariable Long id) {
        return sessionService.revertLastLine(id);
    }

    /** Admin-only session history (protected by the admin token interceptor). */
    @GetMapping("/admin/sessions")
    public List<SessionService.SessionSummary> adminSessions(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return sessionService.listSessions(date);
    }
}
