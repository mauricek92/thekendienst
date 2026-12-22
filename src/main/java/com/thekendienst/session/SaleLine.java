package com.thekendienst.session;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.thekendienst.product.Product;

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
@Table(name = "sale_line")
public class SaleLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id")
    private SalesSession session;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(nullable = false)
    private int quantity;

    /** Price snapshot at time of sale; never changes retroactively. */
    @Column(nullable = false)
    private BigDecimal unitPrice;

    @Column(nullable = false)
    private LocalDateTime soldAt;

    protected SaleLine() {
    }

    public SaleLine(SalesSession session, Product product, int quantity) {
        this.session = session;
        this.product = product;
        this.quantity = quantity;
        this.unitPrice = product.getPrice();
        this.soldAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public SalesSession getSession() {
        return session;
    }

    public Product getProduct() {
        return product;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public LocalDateTime getSoldAt() {
        return soldAt;
    }

    public BigDecimal getNet() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
