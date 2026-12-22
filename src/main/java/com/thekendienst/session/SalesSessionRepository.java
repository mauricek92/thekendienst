package com.thekendienst.session;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SalesSessionRepository extends JpaRepository<SalesSession, Long> {

    Optional<SalesSession> findFirstByEndedAtIsNull();

    long countByUser_Id(Long userId);

    @Query("select u.name, count(s) from SalesSession s join s.user u "
            + "where s.endedAt is not null and s.endedAt >= :from and s.endedAt < :to "
            + "group by u.name order by u.name")
    List<Object[]> countFinishedSessionsPerUser(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
