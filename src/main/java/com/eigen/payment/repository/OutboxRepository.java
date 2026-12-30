package com.eigen.payment.repository;

import com.eigen.payment.entity.OutboxEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDateTime;
import java.util.List;

public interface OutboxRepository extends JpaRepository<OutboxEvent, String> {
    @Query("select e from OutboxEvent e where e.publishedAt is null and e.nextAttemptAt <= :now order by e.createdAt")
    List<OutboxEvent> findPending(LocalDateTime now, Pageable pageable);
}
