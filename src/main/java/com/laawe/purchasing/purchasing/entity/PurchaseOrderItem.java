package com.laawe.purchasing.purchasing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static com.laawe.purchasing.purchasing.constant.AppConstant.*;

@Entity
@Table(name = TABLE_PURCHASE_ORDER_ITEM, schema = PUBLIC)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PurchaseOrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = PURCHASE_ORDER_ITEM_ID)
    private Long id;

    @UuidGenerator
    @Column(name = PURCHASE_ORDER_ITEM_IDF, unique = true, nullable = false)
    private UUID idf;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = PURCHASE_ORDER_ITEM_PURCHASE_ORDER_ID)
    private PurchaseOrder purchaseOrder;

    @Column(name = PURCHASE_ORDER_ITEM_NAME, nullable = false, length = 255)
    private String itemName;

    @Column(name = PURCHASE_ORDER_ITEM_DESCRIPTION, columnDefinition = TEXT)
    private String itemDescription;

    @Column(name = PURCHASE_ORDER_ITEM_QUANTITY, nullable = false)
    private Integer quantity;

    @Column(name = PURCHASE_ORDER_ITEM_UNIT_PRICE, nullable = false, precision = 19, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = PURCHASE_ORDER_ITEM_SUBTOTAL, nullable = false, precision = 19, scale = 2)
    private BigDecimal subtotal;

    @Column(name = PURCHASE_ORDER_ITEM_CREATED_BY, length = 255)
    private String createdBy;

    @Column(name = PURCHASE_ORDER_ITEM_CREATED_AT, updatable = false)
    private LocalDateTime createdAt;
}
