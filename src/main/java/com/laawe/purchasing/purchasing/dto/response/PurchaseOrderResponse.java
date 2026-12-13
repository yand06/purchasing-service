package com.laawe.purchasing.purchasing.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record PurchaseOrderResponse(
        UUID idf,
        String poNumber,
        String vendorIdf,
        String vendorName,
        String requesterUsername,
        String status,
        BigDecimal totalAmount,
        String notes,
        List<PurchaseOrderItemResponse> items,
        String createdBy,
        LocalDateTime createdAt,
        String updatedBy,
        LocalDateTime updatedAt
) {
}
