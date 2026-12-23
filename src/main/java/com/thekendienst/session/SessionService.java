package com.thekendienst.session;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.thekendienst.product.Product;
import com.thekendienst.product.ProductRepository;
import com.thekendienst.user.AppUser;
import com.thekendienst.user.AppUserRepository;
import com.thekendienst.user.Role;
import com.thekendienst.user.UserSummary;

@Service
public class SessionService {

    public record LineSummary(Long productId, String productName, int quantity, BigDecimal net) {
    }

    public record SessionSummary(Long id, String userName, BigDecimal startCash, LocalDateTime startedAt,
            LocalDateTime endedAt, boolean open, List<LineSummary> lines, int totalQuantity, BigDecimal net) {
    }

    private final AppUserRepository userRepository;
    private final ProductRepository productRepository;
    private final SalesSessionRepository sessionRepository;
    private final SaleLineRepository saleLineRepository;

    public SessionService(AppUserRepository userRepository, ProductRepository productRepository,
            SalesSessionRepository sessionRepository, SaleLineRepository saleLineRepository) {
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.sessionRepository = sessionRepository;
        this.saleLineRepository = saleLineRepository;
    }

    @Transactional(readOnly = true)
    public List<UserSummary> searchUsers(String query) {
        List<AppUser> users = (query == null || query.isBlank())
                ? userRepository.findAll(Sort.by("name"))
                : userRepository.findByNameContainingIgnoreCaseOrderByNameAsc(query.trim());
        // only USER-role users are selectable at the login page
        return users.stream()
                .filter(u -> u.getRole() == Role.USER)
                .map(u -> new UserSummary(u.getId(), u.getName(), u.getRole()))
                .toList();
    }

    @Transactional
    public SessionSummary startSession(Long userId, BigDecimal startCash) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "user not found"));
        if (user.getRole() == Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "admin users cannot start a session");
        }
        if (startCash == null || startCash.signum() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid start cash");
        }
        sessionRepository.findFirstByEndedAtIsNull()
                .ifPresent(open -> {
                    throw new OpenSessionException(toSummary(open));
                });
        return toSummary(sessionRepository.saveAndFlush(new SalesSession(user, startCash)));
    }

    /** Admin lookup: all sessions, optionally filtered to a single day, newest first. */
    @Transactional(readOnly = true)
    public List<SessionSummary> listSessions(LocalDate date) {
        return sessionRepository.findAll(Sort.by(Sort.Direction.DESC, "startedAt")).stream()
                .filter(s -> date == null || s.getStartedAt().toLocalDate().equals(date))
                .map(this::toSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public SessionSummary getOpenSession() {
        return sessionRepository.findFirstByEndedAtIsNull().map(this::toSummary).orElse(null);
    }

    @Transactional(readOnly = true)
    public SessionSummary getSummary(Long sessionId) {
        return toSummary(findSession(sessionId));
    }

    @Transactional
    public SessionSummary addLine(Long sessionId, Long productId, Integer quantity) {
        SalesSession session = findSession(sessionId);
        if (!session.isOpen()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "session is already closed");
        }
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "product not found"));
        if (!product.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "product is not active");
        }
        if (quantity == null || quantity < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "quantity must be at least 1");
        }
        saleLineRepository.save(new SaleLine(session, product, quantity));
        return toSummary(session);
    }

    /** Revert the last sold item of an open session (decrements quantity or deletes the line). */
    @Transactional
    public SessionSummary revertLastLine(Long sessionId) {
        SalesSession session = findSession(sessionId);
        if (!session.isOpen()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "session is already closed");
        }
        SaleLine last = saleLineRepository.findFirstBySessionIdOrderByIdDesc(sessionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no sale lines to revert"));
        if (last.getQuantity() > 1) {
            last.setQuantity(last.getQuantity() - 1);
            saleLineRepository.save(last);
        } else {
            saleLineRepository.delete(last);
        }
        return toSummary(session);
    }

    @Transactional
    public SessionSummary closeSession(Long sessionId) {
        SalesSession session = findSession(sessionId);
        if (!session.isOpen()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "session is already closed");
        }
        session.close();
        return toSummary(sessionRepository.save(session));
    }

    private SalesSession findSession(Long sessionId) {
        return sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "session not found"));
    }

    private SessionSummary toSummary(SalesSession session) {
        Map<Long, LineSummary> byProduct = new LinkedHashMap<>();
        for (SaleLine line : saleLineRepository.findBySessionIdOrderBySoldAtAsc(session.getId())) {
            byProduct.merge(
                    line.getProduct().getId(),
                    new LineSummary(line.getProduct().getId(), line.getProduct().getName(), line.getQuantity(),
                            line.getNet()),
                    (a, b) -> new LineSummary(a.productId(), a.productName(), a.quantity() + b.quantity(),
                            a.net().add(b.net())));
        }
        List<LineSummary> lines = List.copyOf(byProduct.values());
        int totalQuantity = lines.stream().mapToInt(LineSummary::quantity).sum();
        BigDecimal net = lines.stream().map(LineSummary::net).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new SessionSummary(session.getId(), session.getUser().getName(), session.getStartCash(),
                session.getStartedAt(), session.getEndedAt(), session.isOpen(), lines, totalQuantity, net);
    }
}
