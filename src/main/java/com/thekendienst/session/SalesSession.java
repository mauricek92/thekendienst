package com.thekendienst.session;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.thekendienst.user.AppUser;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "sales_session")
public class SalesSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private AppUser user;

    /** Informational snapshot of the register content at login; never validated. */
    @Column(nullable = false)
    private BigDecimal startCash;

    @Column(nullable = false)
    private LocalDateTime startedAt;

    /** Null while the session is open. */
    private LocalDateTime endedAt;

    protected SalesSession() {
    }

    public SalesSession(AppUser user, BigDecimal startCash) {
        this.user = user;
        this.startCash = startCash;
        this.startedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public AppUser getUser() {
        return user;
    }

    public BigDecimal getStartCash() {
        return startCash;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getEndedAt() {
        return endedAt;
    }

    public void close() {
        this.endedAt = LocalDateTime.now();
    }

    public boolean isOpen() {
        return endedAt == null;
    }
}
