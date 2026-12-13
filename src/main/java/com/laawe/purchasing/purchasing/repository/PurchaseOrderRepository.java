package com.laawe.purchasing.purchasing.repository;

import com.laawe.purchasing.purchasing.entity.PurchaseOrder;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long>, JpaSpecificationExecutor<PurchaseOrder> {

    @EntityGraph(attributePaths = "items")
    Optional<PurchaseOrder> findByIdf(UUID idf);

    boolean existsByPoNumber(String poNumber);
}
