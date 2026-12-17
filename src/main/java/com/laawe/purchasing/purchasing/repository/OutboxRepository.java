package com.laawe.purchasing.purchasing.repository;

import com.laawe.purchasing.purchasing.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutboxRepository extends JpaRepository<OutboxEvent, Long> {
}
