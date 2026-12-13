package com.laawe.purchasing.purchasing.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdatePurchaseOrderRequest {

    @Size(max = 64)
    private String vendorIdf;

    @Size(max = 255)
    private String vendorName;

    private String notes;

    @Size(min = 1)
    @Valid
    private List<PurchaseOrderItemRequest> items;
}
