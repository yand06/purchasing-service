package com.laawe.purchasing.purchasing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.laawe.purchasing.purchasing.constant.AppConstant.*;

@Entity
@Table(name = TABLE_PURCHASE_ORDER, schema = PUBLIC)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PurchaseOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = PURCHASE_ORDER_ID)
    private Long id;

    @Column(name = PURCHASE_ORDER_IDF, unique = true, nullable = false)
    private UUID idf;

    @Column(name = PURCHASE_ORDER_NUMBER, unique = true, nullable = false, length = 50)
    private String poNumber;

    @Column(name = PURCHASE_ORDER_VENDOR_IDF, nullable = false, length = 64)
    private String vendorIdf;

    @Column(name = PURCHASE_ORDER_VENDOR_NAME, length = 255)
    private String vendorName;

    @Column(name = PURCHASE_ORDER_REQUESTER_USERNAME, length = 255)
    private String requesterUsername;

    @Column(name = PURCHASE_ORDER_STATUS, nullable = false)
    private Integer status;

    @Column(name = PURCHASE_ORDER_TOTAL_AMOUNT, nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = PURCHASE_ORDER_NOTES, columnDefinition = TEXT)
    private String notes;

    @Column(name = PURCHASE_ORDER_CREATED_BY, length = 255)
    private String createdBy;

    @Column(name = PURCHASE_ORDER_CREATED_AT, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = PURCHASE_ORDER_UPDATED_BY, length = 255)
    private String updatedBy;

    @Column(name = PURCHASE_ORDER_UPDATED_AT)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "purchase_order_version", nullable = false)
    private Long version;

    @Builder.Default
    @OneToMany(mappedBy = "purchaseOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PurchaseOrderItem> items = new ArrayList<>();
}
