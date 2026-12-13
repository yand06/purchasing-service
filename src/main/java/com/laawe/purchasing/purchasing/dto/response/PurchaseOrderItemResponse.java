package com.laawe.purchasing.purchasing.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record PurchaseOrderItemResponse(
        UUID idf,
        String itemName,
        String itemDescription,
        Integer quantity,
        BigDecimal unitPrice,
        BigDecimal subtotal
) {
}
