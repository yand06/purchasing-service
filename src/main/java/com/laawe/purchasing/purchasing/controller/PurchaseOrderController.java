package com.laawe.purchasing.purchasing.controller;

import com.laawe.purchasing.common.constant.ResponseCode;
import com.laawe.purchasing.common.exception.BusinessException;
import com.laawe.purchasing.common.i18n.Translator;
import com.laawe.purchasing.common.response.GenericApiResponse;
import com.laawe.purchasing.purchasing.dto.request.CreatePurchaseOrderRequest;
import com.laawe.purchasing.purchasing.dto.request.UpdatePurchaseOrderRequest;
import com.laawe.purchasing.purchasing.dto.response.PurchaseOrderResponse;
import com.laawe.purchasing.purchasing.service.PurchaseOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static com.laawe.purchasing.purchasing.constant.AppConstant.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(BASE_API_URL)
@Tag(name = "Purchase Orders", description = "Purchase order management endpoints")
@SecurityRequirement(name = "bearerAuth")
public class PurchaseOrderController {

    private static final Set<String> ALLOWED_ROLES = Set.of(ROLE_ADMIN, ROLE_SUPERUSER);

    private final PurchaseOrderService purchaseOrderService;

    @GetMapping(PURCHASE_ORDERS_API)
    @Operation(summary = "List purchase orders", description = "Return paginated purchase orders filtered by search text or status.")
    public ResponseEntity<GenericApiResponse<Page<PurchaseOrderResponse>>> getAll(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(purchaseOrderService.getAll(search, status, page, size));
    }

    @GetMapping(PURCHASE_ORDER_BY_IDF_API)
    @Operation(summary = "Get purchase order detail", description = "Return a single purchase order by its identifier (idf).")
    public ResponseEntity<GenericApiResponse<PurchaseOrderResponse>> getByIdf(@PathVariable UUID idf) {
        return ResponseEntity.ok(purchaseOrderService.getByIdf(idf));
    }

    @PostMapping(PURCHASE_ORDERS_API)
    @Operation(summary = "Create purchase order", description = "Create a new purchase order in DRAFT status.")
    public ResponseEntity<GenericApiResponse<PurchaseOrderResponse>> create(
            @Parameter(hidden = true) @RequestHeader(name = HEADER_X_USER_ID) String userId,
            @Parameter(hidden = true) @RequestHeader(name = HEADER_X_USER_NAME, required = false) String userName,
            @Valid @RequestBody CreatePurchaseOrderRequest request
    ) {
        return ResponseEntity.ok(purchaseOrderService.create(request, actingUser(userName, userId)));
    }

    @PutMapping(PURCHASE_ORDER_BY_IDF_API)
    @Operation(summary = "Update purchase order", description = "Update a DRAFT purchase order. Items are replaced when provided.")
    public ResponseEntity<GenericApiResponse<PurchaseOrderResponse>> update(
            @PathVariable UUID idf,
            @Parameter(hidden = true) @RequestHeader(name = HEADER_X_USER_ID) String userId,
            @Parameter(hidden = true) @RequestHeader(name = HEADER_X_USER_NAME, required = false) String userName,
            @Valid @RequestBody UpdatePurchaseOrderRequest request
    ) {
        return ResponseEntity.ok(purchaseOrderService.update(idf, request, actingUser(userName, userId)));
    }

    @PostMapping(PURCHASE_ORDER_SUBMIT_API)
    @Operation(summary = "Submit purchase order", description = "Move a DRAFT purchase order to SUBMITTED.")
    public ResponseEntity<GenericApiResponse<PurchaseOrderResponse>> submit(
            @PathVariable UUID idf,
            @Parameter(hidden = true) @RequestHeader(name = HEADER_X_USER_ID) String userId,
            @Parameter(hidden = true) @RequestHeader(name = HEADER_X_USER_NAME, required = false) String userName
    ) {
        return ResponseEntity.ok(purchaseOrderService.submit(idf, actingUser(userName, userId)));
    }

    @PostMapping(PURCHASE_ORDER_APPROVE_API)
    @Operation(summary = "Approve purchase order", description = "Approve a SUBMITTED purchase order. Requires ADMIN or SUPERUSER role.")
    public ResponseEntity<GenericApiResponse<PurchaseOrderResponse>> approve(
            @PathVariable UUID idf,
            @Parameter(hidden = true) @RequestHeader(name = HEADER_X_USER_ID) String userId,
            @Parameter(hidden = true) @RequestHeader(name = HEADER_X_USER_NAME, required = false) String userName,
            @Parameter(hidden = true) @RequestHeader(name = HEADER_X_USER_ROLES, required = false) String userRoles
    ) {
        verifyAdminRole(userRoles);
        return ResponseEntity.ok(purchaseOrderService.approve(idf, actingUser(userName, userId)));
    }

    @PostMapping(PURCHASE_ORDER_REJECT_API)
    @Operation(summary = "Reject purchase order", description = "Reject a SUBMITTED purchase order. Requires ADMIN or SUPERUSER role.")
    public ResponseEntity<GenericApiResponse<PurchaseOrderResponse>> reject(
            @PathVariable UUID idf,
            @Parameter(hidden = true) @RequestHeader(name = HEADER_X_USER_ID) String userId,
            @Parameter(hidden = true) @RequestHeader(name = HEADER_X_USER_NAME, required = false) String userName,
            @Parameter(hidden = true) @RequestHeader(name = HEADER_X_USER_ROLES, required = false) String userRoles
    ) {
        verifyAdminRole(userRoles);
        return ResponseEntity.ok(purchaseOrderService.reject(idf, actingUser(userName, userId)));
    }

    @PostMapping(PURCHASE_ORDER_COMPLETE_API)
    @Operation(summary = "Complete purchase order", description = "Move an APPROVED purchase order to COMPLETED.")
    public ResponseEntity<GenericApiResponse<PurchaseOrderResponse>> complete(
            @PathVariable UUID idf,
            @Parameter(hidden = true) @RequestHeader(name = HEADER_X_USER_ID) String userId,
            @Parameter(hidden = true) @RequestHeader(name = HEADER_X_USER_NAME, required = false) String userName
    ) {
        return ResponseEntity.ok(purchaseOrderService.complete(idf, actingUser(userName, userId)));
    }

    @PostMapping(PURCHASE_ORDER_CANCEL_API)
    @Operation(summary = "Cancel purchase order", description = "Cancel a DRAFT or SUBMITTED purchase order.")
    public ResponseEntity<GenericApiResponse<PurchaseOrderResponse>> cancel(
            @PathVariable UUID idf,
            @Parameter(hidden = true) @RequestHeader(name = HEADER_X_USER_ID) String userId,
            @Parameter(hidden = true) @RequestHeader(name = HEADER_X_USER_NAME, required = false) String userName
    ) {
        return ResponseEntity.ok(purchaseOrderService.cancel(idf, actingUser(userName, userId)));
    }

    private String actingUser(String userName, String userId) {
        return StringUtils.hasText(userName) ? userName : userId;
    }

    private void verifyAdminRole(String userRoles) {
        if (!StringUtils.hasText(userRoles)) {
            throw new BusinessException(ResponseCode.FORBIDDEN, Translator.toLocale(ResponseCode.FORBIDDEN.getMessageKey()));
        }
        boolean authorized = Arrays.stream(userRoles.split(","))
                .map(String::trim)
                .map(role -> role.startsWith("ROLE_") ? role.substring(5) : role)
                .map(role -> role.toUpperCase(Locale.ROOT))
                .anyMatch(ALLOWED_ROLES::contains);

        if (!authorized) {
            throw new BusinessException(ResponseCode.FORBIDDEN, Translator.toLocale(ResponseCode.FORBIDDEN.getMessageKey()));
        }
    }
}
