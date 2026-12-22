package com.thekendienst.session;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SaleLineRepository extends JpaRepository<SaleLine, Long> {

    List<SaleLine> findBySessionIdOrderBySoldAtAsc(Long sessionId);

    Optional<SaleLine> findFirstBySessionIdOrderByIdDesc(Long sessionId);

    @Query("select p.name, sum(l.quantity), sum(l.quantity * l.unitPrice) from SaleLine l join l.product p "
            + "where l.soldAt >= :from and l.soldAt < :to "
            + "group by p.name order by p.name")
    List<Object[]> sumProductsSold(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
