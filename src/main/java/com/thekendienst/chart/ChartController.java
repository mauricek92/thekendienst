package com.thekendienst.chart;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.thekendienst.session.SaleLineRepository;
import com.thekendienst.session.SalesSessionRepository;

@RestController
@RequestMapping("/api/charts")
public class ChartController {

    public record SessionCountResponse(String user, long sessions) {
    }

    public record ProductSalesResponse(String product, long quantity, BigDecimal net) {
    }

    private final SalesSessionRepository sessionRepository;
    private final SaleLineRepository saleLineRepository;

    public ChartController(SalesSessionRepository sessionRepository, SaleLineRepository saleLineRepository) {
        this.sessionRepository = sessionRepository;
        this.saleLineRepository = saleLineRepository;
    }

    /** Finished (closed) sessions per user; open sessions are excluded. */
    @GetMapping("/sessions-per-user")
    public List<SessionCountResponse> sessionsPerUser(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDateTime[] range = range(from, to);
        return sessionRepository.countFinishedSessionsPerUser(range[0], range[1]).stream()
                .map(row -> new SessionCountResponse((String) row[0], ((Number) row[1]).longValue()))
                .toList();
    }

    @GetMapping("/products-sold")
    public List<ProductSalesResponse> productsSold(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDateTime[] range = range(from, to);
        return saleLineRepository.sumProductsSold(range[0], range[1]).stream()
                .map(row -> new ProductSalesResponse((String) row[0], ((Number) row[1]).longValue(),
                        (BigDecimal) row[2]))
                .toList();
    }

    private LocalDateTime[] range(LocalDate from, LocalDate to) {
        LocalDateTime fromDt = from != null ? from.atStartOfDay() : LocalDateTime.of(1970, 1, 1, 0, 0);
        LocalDateTime toDt = to != null ? to.plusDays(1).atStartOfDay() : LocalDateTime.of(2100, 1, 1, 0, 0);
        return new LocalDateTime[] { fromDt, toDt };
    }
}
