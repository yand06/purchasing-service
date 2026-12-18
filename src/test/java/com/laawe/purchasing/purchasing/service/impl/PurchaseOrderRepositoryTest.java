package com.laawe.purchasing.purchasing.service.impl;

import com.laawe.purchasing.purchasing.entity.PurchaseOrder;
import com.laawe.purchasing.purchasing.repository.PurchaseOrderRepository;
import com.laawe.purchasing.purchasing.util.PurchaseOrderAccess;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest
@ActiveProfiles("test")
class PurchaseOrderRepositoryTest {

    @Autowired
    private PurchaseOrderRepository purchaseOrderRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void requesterScopedSpecificationReturnsOnlyOwnedRows() {
        PurchaseOrder owned = scopedOrder("user-a", "PO-20261217-0001");
        PurchaseOrder foreign = scopedOrder("user-b", "PO-20261217-0002");
        purchaseOrderRepository.saveAll(List.of(owned, foreign));
        entityManager.clear();

        Specification<PurchaseOrder> spec = PurchaseOrderServiceImpl.buildListSpecification(
                null, null, new PurchaseOrderAccess("user-a", Set.of("USER")));
        List<PurchaseOrder> rows = purchaseOrderRepository.findAll(spec);

        assertEquals(1, rows.size());
        assertEquals("user-a", rows.get(0).getRequesterUsername());
    }

    @Test
    void searchWithinScopedSpecificationCannotEscapeOwnership() {
        PurchaseOrder owned = scopedOrder("user-a", "PO-20261217-0003");
        PurchaseOrder foreign = scopedOrder("user-b", "PO-20261217-0004");
        purchaseOrderRepository.saveAll(List.of(owned, foreign));
        entityManager.clear();

        Specification<PurchaseOrder> spec = PurchaseOrderServiceImpl.buildListSpecification(
                "20261217-", null, new PurchaseOrderAccess("user-a", Set.of("USER")));
        List<PurchaseOrder> rows = purchaseOrderRepository.findAll(spec);

        assertEquals(1, rows.size());
        assertEquals("user-a", rows.get(0).getRequesterUsername());
    }

    @Test
    void privilegedSpecificationSeesForeignRows() {
        PurchaseOrder owned = scopedOrder("user-a", "PO-20261217-0005");
        PurchaseOrder foreign = scopedOrder("user-b", "PO-20261217-0006");
        purchaseOrderRepository.saveAll(List.of(owned, foreign));
        entityManager.clear();

        Specification<PurchaseOrder> spec = PurchaseOrderServiceImpl.buildListSpecification(
                null, null, new PurchaseOrderAccess("admin-1", Set.of("ADMIN")));
        List<PurchaseOrder> rows = purchaseOrderRepository.findAll(spec);

        assertEquals(2, rows.size());
    }

    private PurchaseOrder scopedOrder(String requester, String poNumber) {
        return PurchaseOrder.builder()
                .idf(UUID.randomUUID())
                .poNumber(poNumber)
                .vendorIdf("vendor-1")
                .requesterUsername(requester)
                .status(1)
                .totalAmount(BigDecimal.ZERO)
                .createdAt(LocalDateTime.now())
                .build();
    }
}
