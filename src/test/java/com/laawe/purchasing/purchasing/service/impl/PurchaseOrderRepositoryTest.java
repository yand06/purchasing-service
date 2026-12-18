package com.laawe.purchasing.purchasing.service.impl;

import com.laawe.purchasing.purchasing.entity.PurchaseOrder;
import com.laawe.purchasing.purchasing.entity.PurchaseOrderItem;
import com.laawe.purchasing.purchasing.repository.PurchaseOrderRepository;
import com.laawe.purchasing.purchasing.util.PurchaseOrderAccess;
import org.hibernate.Hibernate;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    @Test
    void findByIdfLoadsItemsAndOrphanRemovalDeletesRemovedItems() {
        PurchaseOrder order = PurchaseOrder.builder()
                .idf(UUID.randomUUID())
                .poNumber("PO-20261212-0001")
                .vendorIdf("vendor-1")
                .vendorName("PT Alpha")
                .requesterUsername("requester-1")
                .status(1)
                .totalAmount(new BigDecimal("36.00"))
                .createdAt(LocalDateTime.now())
                .build();
        order.getItems().add(item(order, "Laptop", 2, "10.50", "21.00"));
        order.getItems().add(item(order, "Mouse", 3, "5.00", "15.00"));
        purchaseOrderRepository.saveAndFlush(order);
        UUID orderIdf = order.getIdf();
        UUID removedItemIdf = order.getItems().get(0).getIdf();
        entityManager.clear();

        PurchaseOrder loaded = purchaseOrderRepository.findByIdf(orderIdf).orElseThrow();

        assertTrue(Hibernate.isInitialized(loaded.getItems()));
        assertEquals(2, loaded.getItems().size());
        assertTrue(loaded.getItems().stream()
                .anyMatch(item -> "Laptop".equals(item.getItemName())));

        loaded.getItems().remove(0);
        loaded.getItems().add(item(loaded, "Keyboard", 1, "25.00", "25.00"));
        loaded.setTotalAmount(new BigDecimal("40.00"));
        purchaseOrderRepository.saveAndFlush(loaded);
        entityManager.clear();

        Long itemCount = entityManager.getEntityManager()
                .createQuery("select count(i) from PurchaseOrderItem i", Long.class)
                .getSingleResult();
        assertEquals(2L, itemCount);
        Long removedItemCount = entityManager.getEntityManager()
                .createQuery("select count(i) from PurchaseOrderItem i where i.idf = :idf", Long.class)
                .setParameter("idf", removedItemIdf)
                .getSingleResult();
        assertEquals(0L, removedItemCount);

        PurchaseOrder reloaded = purchaseOrderRepository.findByIdf(orderIdf).orElseThrow();
        assertFalse(reloaded.getItems().stream()
                .anyMatch(item -> item.getIdf().equals(removedItemIdf)));
        assertTrue(reloaded.getItems().stream()
                .anyMatch(item -> "Keyboard".equals(item.getItemName())));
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

    private PurchaseOrderItem item(
            PurchaseOrder purchaseOrder,
            String name,
            int quantity,
            String unitPrice,
            String subtotal
    ) {
        return PurchaseOrderItem.builder()
                .purchaseOrder(purchaseOrder)
                .itemName(name)
                .quantity(quantity)
                .unitPrice(new BigDecimal(unitPrice))
                .subtotal(new BigDecimal(subtotal))
                .createdAt(LocalDateTime.now())
                .build();
    }
}
