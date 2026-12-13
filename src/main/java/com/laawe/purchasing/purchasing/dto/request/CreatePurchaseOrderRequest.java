package com.laawe.purchasing.purchasing.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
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
public class CreatePurchaseOrderRequest {

    @NotBlank
    @Size(max = 64)
    private String vendorIdf;

    @NotBlank
    @Size(max = 255)
    private String vendorName;

    @NotEmpty
    @Valid
    private List<PurchaseOrderItemRequest> items;

    private String notes;
}
