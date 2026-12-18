package com.laawe.purchasing.purchasing.controller;

import com.laawe.purchasing.common.response.GenericApiResponse;
import com.laawe.purchasing.purchasing.dto.request.CreatePurchaseOrderRequest;
import com.laawe.purchasing.purchasing.dto.request.UpdatePurchaseOrderRequest;
import com.laawe.purchasing.purchasing.dto.response.PurchaseOrderResponse;
import com.laawe.purchasing.purchasing.service.PurchaseOrderService;
import com.laawe.purchasing.purchasing.util.PurchaseOrderAccess;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import static com.laawe.purchasing.purchasing.constant.AppConstant.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(BASE_API_URL)
@Tag(name = "Purchase Orders", description = "Purchase order management endpoints")
@SecurityRequirement(name = "bearerAuth")
public class PurchaseOrderController {

    private final PurchaseOrderService purchaseOrderService;

    @GetMapping(PURCHASE_ORDERS_API)
    @Operation(summary = "List purchase orders", description = "Return paginated purchase orders filtered by search text or status.")
    public ResponseEntity<GenericApiResponse<Page<PurchaseOrderResponse>>> getAll(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication
    ) {
        return ResponseEntity.ok(purchaseOrderService.getAll(search, status, page, size,
                PurchaseOrderAccess.from(authentication)));
    }

    @GetMapping(PURCHASE_ORDER_BY_IDF_API)
    @Operation(summary = "Get purchase order detail", description = "Return a single purchase order by its identifier (idf).")
    public ResponseEntity<GenericApiResponse<PurchaseOrderResponse>> getByIdf(
            @PathVariable UUID idf,
            Authentication authentication
    ) {
        PurchaseOrderAccess access = PurchaseOrderAccess.from(authentication);
        return ResponseEntity.ok(purchaseOrderService.getByIdf(idf, access));
    }

    @PostMapping(PURCHASE_ORDERS_API)
    @Operation(summary = "Create purchase order", description = "Create a new purchase order in DRAFT status.")
    public ResponseEntity<GenericApiResponse<PurchaseOrderResponse>> create(
            Authentication authentication,
            @Valid @RequestBody CreatePurchaseOrderRequest request
    ) {
        return ResponseEntity.ok(purchaseOrderService.create(request, authentication.getName()));
    }

    @PutMapping(PURCHASE_ORDER_BY_IDF_API)
    @Operation(summary = "Update purchase order", description = "Update a DRAFT purchase order. Items are replaced when provided.")
    public ResponseEntity<GenericApiResponse<PurchaseOrderResponse>> update(
            @PathVariable UUID idf,
            Authentication authentication,
            @Valid @RequestBody UpdatePurchaseOrderRequest request
    ) {
        PurchaseOrderAccess access = PurchaseOrderAccess.from(authentication);
        return ResponseEntity.ok(purchaseOrderService.update(idf, request, access));
    }

    @PostMapping(PURCHASE_ORDER_SUBMIT_API)
    @Operation(summary = "Submit purchase order", description = "Move a DRAFT purchase order to SUBMITTED.")
    public ResponseEntity<GenericApiResponse<PurchaseOrderResponse>> submit(
            @PathVariable UUID idf,
            Authentication authentication
    ) {
        PurchaseOrderAccess access = PurchaseOrderAccess.from(authentication);
        return ResponseEntity.ok(purchaseOrderService.submit(idf, access));
    }

    @PostMapping(PURCHASE_ORDER_APPROVE_API)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERUSER')")
    @Operation(summary = "Approve purchase order", description = "Approve a SUBMITTED purchase order. Requires ADMIN or SUPERUSER role.")
    public ResponseEntity<GenericApiResponse<PurchaseOrderResponse>> approve(
            @PathVariable UUID idf,
            Authentication authentication
    ) {
        PurchaseOrderAccess access = PurchaseOrderAccess.from(authentication);
        return ResponseEntity.ok(purchaseOrderService.approve(idf, access));
    }

    @PostMapping(PURCHASE_ORDER_REJECT_API)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERUSER')")
    @Operation(summary = "Reject purchase order", description = "Reject a SUBMITTED purchase order. Requires ADMIN or SUPERUSER role.")
    public ResponseEntity<GenericApiResponse<PurchaseOrderResponse>> reject(
            @PathVariable UUID idf,
            Authentication authentication
    ) {
        PurchaseOrderAccess access = PurchaseOrderAccess.from(authentication);
        return ResponseEntity.ok(purchaseOrderService.reject(idf, access));
    }

    @PostMapping(PURCHASE_ORDER_COMPLETE_API)
    @Operation(summary = "Complete purchase order", description = "Move an APPROVED purchase order to COMPLETED.")
    public ResponseEntity<GenericApiResponse<PurchaseOrderResponse>> complete(
            @PathVariable UUID idf,
            Authentication authentication
    ) {
        PurchaseOrderAccess access = PurchaseOrderAccess.from(authentication);
        return ResponseEntity.ok(purchaseOrderService.complete(idf, access));
    }

    @PostMapping(PURCHASE_ORDER_CANCEL_API)
    @Operation(summary = "Cancel purchase order", description = "Cancel a DRAFT or SUBMITTED purchase order.")
    public ResponseEntity<GenericApiResponse<PurchaseOrderResponse>> cancel(
            @PathVariable UUID idf,
            Authentication authentication
    ) {
        PurchaseOrderAccess access = PurchaseOrderAccess.from(authentication);
        return ResponseEntity.ok(purchaseOrderService.cancel(idf, access));
    }
}
