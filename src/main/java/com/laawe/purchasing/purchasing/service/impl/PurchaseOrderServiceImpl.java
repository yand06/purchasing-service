package com.laawe.purchasing.purchasing.service.impl;

import com.laawe.purchasing.common.constant.ResponseCode;
import com.laawe.purchasing.common.dto.NotificationRequest;
import com.laawe.purchasing.common.exception.BusinessException;
import com.laawe.purchasing.common.i18n.Translator;
import com.laawe.purchasing.common.response.GenericApiResponse;
import com.laawe.purchasing.purchasing.dto.request.CreatePurchaseOrderRequest;
import com.laawe.purchasing.purchasing.dto.request.PurchaseOrderItemRequest;
import com.laawe.purchasing.purchasing.dto.request.UpdatePurchaseOrderRequest;
import com.laawe.purchasing.purchasing.dto.response.PurchaseOrderItemResponse;
import com.laawe.purchasing.purchasing.dto.response.PurchaseOrderResponse;
import com.laawe.purchasing.purchasing.entity.PurchaseOrder;
import com.laawe.purchasing.purchasing.entity.PurchaseOrderItem;
import com.laawe.purchasing.purchasing.repository.PurchaseOrderRepository;
import com.laawe.purchasing.purchasing.service.PurchaseOrderService;
import com.laawe.purchasing.purchasing.util.AuditLogPublisher;
import com.laawe.purchasing.purchasing.util.GeneralHelper;
import com.laawe.purchasing.purchasing.util.LogRequestBuilderHelper;
import com.laawe.purchasing.purchasing.util.NotificationPublisher;
import com.laawe.purchasing.purchasing.util.PurchaseOrderAccess;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static com.laawe.purchasing.purchasing.constant.AppConstant.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class PurchaseOrderServiceImpl implements PurchaseOrderService {

    private static final char LIKE_ESCAPE_CHAR = '\\';
    private static final String PO_NUMBER_PREFIX = "PO-";
    private static final String PO_NUMBER_DATE_FORMAT = "yyyyMMdd";
    private static final String PO_NUMBER_SEQUENCE_FORMAT = "%04d";
    private static final int PO_NUMBER_MAX_ATTEMPTS = 5;
    private static final Set<Integer> CANCELLABLE_STATUSES = Set.of(STATUS_DRAFT, STATUS_SUBMITTED);

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final AuditLogPublisher auditLogPublisher;
    private final NotificationPublisher notificationPublisher;

    @Override
    @Transactional(readOnly = true)
    public GenericApiResponse<Page<PurchaseOrderResponse>> getAll(String search, Integer status, int page, int size, PurchaseOrderAccess access) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Specification<PurchaseOrder> spec = buildListSpecification(search, status, access);

        Page<PurchaseOrderResponse> result = purchaseOrderRepository.findAll(spec, pageable).map(this::toResponse);
        return GenericApiResponse.success(result);
    }

    static Specification<PurchaseOrder> buildListSpecification(
            String search, Integer status, PurchaseOrderAccess access) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(search)) {
                String pattern = "%" + escapeLike(search.trim().toLowerCase()) + "%";
                if (access.isPrivileged()) {
                    predicates.add(cb.or(
                            cb.like(cb.lower(root.get("poNumber")), pattern, LIKE_ESCAPE_CHAR),
                            cb.like(cb.lower(root.get("vendorName")), pattern, LIKE_ESCAPE_CHAR),
                            cb.like(cb.lower(root.get("requesterUsername")), pattern, LIKE_ESCAPE_CHAR)
                    ));
                } else {
                    predicates.add(cb.or(
                            cb.like(cb.lower(root.get("poNumber")), pattern, LIKE_ESCAPE_CHAR),
                            cb.like(cb.lower(root.get("vendorName")), pattern, LIKE_ESCAPE_CHAR)
                    ));
                }
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (!access.isPrivileged()) {
                predicates.add(cb.equal(root.get("requesterUsername"), access.username()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    @Override
    @Transactional(readOnly = true)
    public GenericApiResponse<PurchaseOrderResponse> getByIdf(UUID idf, PurchaseOrderAccess access) {
        PurchaseOrder purchaseOrder = findPurchaseOrder(idf);
        requireOwnership(purchaseOrder, access);
        return GenericApiResponse.success(toResponse(purchaseOrder));
    }

    @Override
    @Transactional
    public GenericApiResponse<PurchaseOrderResponse> create(CreatePurchaseOrderRequest request, String user) {
        LocalDateTime now = LocalDateTime.now();
        PurchaseOrder purchaseOrder = PurchaseOrder.builder()
                .idf(UUID.randomUUID())
                .poNumber(generatePoNumber())
                .vendorIdf(request.getVendorIdf())
                .vendorName(request.getVendorName())
                .requesterUsername(user)
                .status(STATUS_DRAFT)
                .totalAmount(BigDecimal.ZERO)
                .notes(request.getNotes())
                .createdBy(user)
                .createdAt(now)
                .updatedBy(user)
                .updatedAt(now)
                .build();

        applyItems(purchaseOrder, request.getItems(), user, now);
        PurchaseOrder saved = saveWithPoNumberRetry(purchaseOrder);
        log.info("PURCHASE ORDER CREATED WITH IDF {}", saved.getIdf());

        Map<String, Object> newData = new LinkedHashMap<>();
        newData.put(PURCHASE_ORDER_NUMBER, saved.getPoNumber());
        newData.put(PURCHASE_ORDER_VENDOR_IDF, saved.getVendorIdf());
        newData.put(PURCHASE_ORDER_VENDOR_NAME, saved.getVendorName());
        newData.put(PURCHASE_ORDER_STATUS, GeneralHelper.extractPoStatus(saved.getStatus()));
        newData.put(PURCHASE_ORDER_TOTAL_AMOUNT, saved.getTotalAmount());
        auditLogPublisher.publish(LogRequestBuilderHelper.buildDataChangeLog(
                ACTION_PO_CREATED, TABLE_PURCHASE_ORDER, saved.getIdf(), null, newData, user));

        return GenericApiResponse.success(toResponse(saved), "SUCCESSFULLY CREATED PURCHASE ORDER");
    }

    @Override
    @Transactional
    public GenericApiResponse<PurchaseOrderResponse> update(UUID idf, UpdatePurchaseOrderRequest request, PurchaseOrderAccess access) {
        PurchaseOrder purchaseOrder = findPurchaseOrder(idf);
        requireOwnership(purchaseOrder, access);
        if (!STATUS_DRAFT.equals(purchaseOrder.getStatus())) {
            throw new BusinessException(ResponseCode.BAD_REQUEST, "Only DRAFT purchase orders can be updated");
        }

        Map<String, Object> oldData = new LinkedHashMap<>();
        Map<String, Object> newData = new LinkedHashMap<>();

        if (request.getVendorIdf() != null && StringUtils.hasText(request.getVendorIdf())
                && !Objects.equals(purchaseOrder.getVendorIdf(), request.getVendorIdf())) {
            oldData.put(PURCHASE_ORDER_VENDOR_IDF, purchaseOrder.getVendorIdf());
            newData.put(PURCHASE_ORDER_VENDOR_IDF, request.getVendorIdf());
            purchaseOrder.setVendorIdf(request.getVendorIdf());
        }
        if (request.getVendorName() != null && StringUtils.hasText(request.getVendorName())
                && !Objects.equals(purchaseOrder.getVendorName(), request.getVendorName())) {
            oldData.put(PURCHASE_ORDER_VENDOR_NAME, purchaseOrder.getVendorName());
            newData.put(PURCHASE_ORDER_VENDOR_NAME, request.getVendorName());
            purchaseOrder.setVendorName(request.getVendorName());
        }
        if (request.getNotes() != null && !Objects.equals(purchaseOrder.getNotes(), request.getNotes())) {
            oldData.put(PURCHASE_ORDER_NOTES, purchaseOrder.getNotes());
            newData.put(PURCHASE_ORDER_NOTES, request.getNotes());
            purchaseOrder.setNotes(request.getNotes());
        }
        if (request.getItems() != null) {
            oldData.put(PURCHASE_ORDER_TOTAL_AMOUNT, purchaseOrder.getTotalAmount());
            applyItems(purchaseOrder, request.getItems(), access.username(), LocalDateTime.now());
            newData.put(PURCHASE_ORDER_TOTAL_AMOUNT, purchaseOrder.getTotalAmount());
        }

        purchaseOrder.setUpdatedBy(access.username());
        purchaseOrder.setUpdatedAt(LocalDateTime.now());
        PurchaseOrder saved = savePurchaseOrder(purchaseOrder);
        log.info("PURCHASE ORDER UPDATED WITH IDF {}", saved.getIdf());

        auditLogPublisher.publish(LogRequestBuilderHelper.buildDataChangeLog(
                ACTION_PO_UPDATED, TABLE_PURCHASE_ORDER, saved.getIdf(), oldData, newData, access.username()));

        return GenericApiResponse.success(toResponse(saved), "SUCCESSFULLY UPDATED PURCHASE ORDER");
    }

    @Override
    @Transactional
    public GenericApiResponse<PurchaseOrderResponse> submit(UUID idf, PurchaseOrderAccess access) {
        PurchaseOrder purchaseOrder = findPurchaseOrder(idf);
        requireOwnership(purchaseOrder, access);
        if (!STATUS_DRAFT.equals(purchaseOrder.getStatus())) {
            throw invalidStatusTransition();
        }
        return applyTransition(purchaseOrder, STATUS_SUBMITTED, ACTION_PO_SUBMITTED,
                "PURCHASE_ORDER_SUBMITTED", "submitted", access.username());
    }

    @Override
    @Transactional
    public GenericApiResponse<PurchaseOrderResponse> approve(UUID idf, PurchaseOrderAccess access) {
        PurchaseOrder purchaseOrder = findPurchaseOrder(idf);
        requireOwnership(purchaseOrder, access);
        if (!STATUS_SUBMITTED.equals(purchaseOrder.getStatus())) {
            throw invalidStatusTransition();
        }
        return applyTransition(purchaseOrder, STATUS_APPROVED, ACTION_PO_APPROVED,
                "PURCHASE_ORDER_APPROVED", "approved", access.username());
    }

    @Override
    @Transactional
    public GenericApiResponse<PurchaseOrderResponse> reject(UUID idf, PurchaseOrderAccess access) {
        PurchaseOrder purchaseOrder = findPurchaseOrder(idf);
        requireOwnership(purchaseOrder, access);
        if (!STATUS_SUBMITTED.equals(purchaseOrder.getStatus())) {
            throw invalidStatusTransition();
        }
        return applyTransition(purchaseOrder, STATUS_REJECTED, ACTION_PO_REJECTED,
                "PURCHASE_ORDER_REJECTED", "rejected", access.username());
    }

    @Override
    @Transactional
    public GenericApiResponse<PurchaseOrderResponse> complete(UUID idf, PurchaseOrderAccess access) {
        PurchaseOrder purchaseOrder = findPurchaseOrder(idf);
        requireOwnership(purchaseOrder, access);
        if (!STATUS_APPROVED.equals(purchaseOrder.getStatus())) {
            throw invalidStatusTransition();
        }
        return applyTransition(purchaseOrder, STATUS_COMPLETED, ACTION_PO_COMPLETED,
                "PURCHASE_ORDER_COMPLETED", "completed", access.username());
    }

    @Override
    @Transactional
    public GenericApiResponse<PurchaseOrderResponse> cancel(UUID idf, PurchaseOrderAccess access) {
        PurchaseOrder purchaseOrder = findPurchaseOrder(idf);
        requireOwnership(purchaseOrder, access);
        if (!CANCELLABLE_STATUSES.contains(purchaseOrder.getStatus())) {
            throw invalidStatusTransition();
        }
        return applyTransition(purchaseOrder, STATUS_CANCELLED, ACTION_PO_CANCELLED,
                "PURCHASE_ORDER_CANCELLED", "cancelled", access.username());
    }

    private GenericApiResponse<PurchaseOrderResponse> applyTransition(
            PurchaseOrder purchaseOrder,
            Integer targetStatus,
            String action,
            String notificationType,
            String actionWord,
            String user
    ) {
        Integer previousStatus = purchaseOrder.getStatus();
        purchaseOrder.setStatus(targetStatus);
        purchaseOrder.setUpdatedBy(user);
        purchaseOrder.setUpdatedAt(LocalDateTime.now());
        PurchaseOrder saved = savePurchaseOrder(purchaseOrder);
        log.info("PURCHASE ORDER {} WITH IDF {}", action, saved.getIdf());

        Map<String, Object> oldData = new LinkedHashMap<>();
        oldData.put(PURCHASE_ORDER_STATUS, GeneralHelper.extractPoStatus(previousStatus));
        Map<String, Object> newData = new LinkedHashMap<>();
        newData.put(PURCHASE_ORDER_STATUS, GeneralHelper.extractPoStatus(saved.getStatus()));
        auditLogPublisher.publish(LogRequestBuilderHelper.buildDataChangeLog(
                action, TABLE_PURCHASE_ORDER, saved.getIdf(), oldData, newData, user));

        publishNotification(saved, notificationType, actionWord, user);

        return GenericApiResponse.success(toResponse(saved), "SUCCESSFULLY UPDATED PURCHASE ORDER STATUS");
    }

    private void publishNotification(
            PurchaseOrder purchaseOrder,
            String notificationType,
            String actionWord,
            String user
    ) {
        String recipient = StringUtils.hasText(purchaseOrder.getRequesterUsername())
                ? purchaseOrder.getRequesterUsername()
                : user;
        NotificationRequest notificationRequest = NotificationRequest.builder()
                .notificationIdf(UUID.randomUUID())
                .notificationType(notificationType)
                .serviceName(SERVICE_NAME)
                .recipientUsername(recipient)
                .subject("Purchase order " + purchaseOrder.getPoNumber() + " " + actionWord)
                .message("Purchase order " + purchaseOrder.getPoNumber() + " has been " + actionWord + ".")
                .payload(Map.of(
                        "poNumber", purchaseOrder.getPoNumber(),
                        "status", GeneralHelper.extractPoStatus(purchaseOrder.getStatus())))
                .createdAt(LocalDateTime.now())
                .build();
        notificationPublisher.publish(notificationRequest);
    }

    private void applyItems(
            PurchaseOrder purchaseOrder,
            List<PurchaseOrderItemRequest> items,
            String user,
            LocalDateTime now
    ) {
        purchaseOrder.getItems().clear();
        if (items != null) {
            for (PurchaseOrderItemRequest itemRequest : items) {
                BigDecimal unitPrice = itemRequest.getUnitPrice().setScale(2, RoundingMode.HALF_UP);
                PurchaseOrderItem item = PurchaseOrderItem.builder()
                        .purchaseOrder(purchaseOrder)
                        .itemName(itemRequest.getItemName())
                        .itemDescription(itemRequest.getItemDescription())
                        .quantity(itemRequest.getQuantity())
                        .unitPrice(unitPrice)
                        .subtotal(calculateSubtotal(itemRequest.getQuantity(), unitPrice))
                        .createdBy(user)
                        .createdAt(now)
                        .build();
                purchaseOrder.getItems().add(item);
            }
        }
        purchaseOrder.setTotalAmount(calculateTotal(purchaseOrder.getItems()));
    }

    private BigDecimal calculateSubtotal(Integer quantity, BigDecimal unitPrice) {
        return unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateTotal(List<PurchaseOrderItem> items) {
        return items.stream()
                .map(PurchaseOrderItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private String generatePoNumber() {
        String datePart = LocalDate.now().format(DateTimeFormatter.ofPattern(PO_NUMBER_DATE_FORMAT));
        long sequence = purchaseOrderRepository.count() + 1;
        for (int attempt = 0; attempt < PO_NUMBER_MAX_ATTEMPTS; attempt++) {
            String candidate = PO_NUMBER_PREFIX + datePart + "-"
                    + String.format(PO_NUMBER_SEQUENCE_FORMAT, sequence + attempt);
            if (!purchaseOrderRepository.existsByPoNumber(candidate)) {
                return candidate;
            }
        }
        return PO_NUMBER_PREFIX + datePart + "-" + UUID.randomUUID().toString()
                .replace("-", "")
                .substring(0, 6)
                .toUpperCase(Locale.ROOT);
    }

    private PurchaseOrder savePurchaseOrder(PurchaseOrder purchaseOrder) {
        try {
            return purchaseOrderRepository.save(purchaseOrder);
        } catch (ObjectOptimisticLockingFailureException ex) {
            throw new BusinessException(ResponseCode.BAD_REQUEST,
                    "Purchase order was modified concurrently, please retry");
        }
    }

    private PurchaseOrder saveWithPoNumberRetry(PurchaseOrder purchaseOrder) {
        for (int attempt = 0; attempt < PO_NUMBER_MAX_ATTEMPTS; attempt++) {
            purchaseOrder.setPoNumber(generatePoNumber());
            try {
                return purchaseOrderRepository.save(purchaseOrder);
            } catch (ObjectOptimisticLockingFailureException ex) {
                throw new BusinessException(ResponseCode.BAD_REQUEST,
                        "Purchase order was modified concurrently, please retry");
            } catch (DataIntegrityViolationException ex) {
                log.warn("PURCHASE ORDER NUMBER COLLISION ON ATTEMPT {} FOR {}", attempt + 1,
                        purchaseOrder.getPoNumber());
            }
        }
        throw new BusinessException(ResponseCode.BAD_REQUEST, "Unable to generate unique purchase order number");
    }

    private PurchaseOrder findPurchaseOrder(UUID idf) {
        return purchaseOrderRepository.findByIdf(idf)
                .orElseThrow(() -> new BusinessException(ResponseCode.DATA_NOT_FOUND,
                        Translator.toLocale(ResponseCode.DATA_NOT_FOUND.getMessageKey())));
    }

    private void requireOwnership(PurchaseOrder purchaseOrder, PurchaseOrderAccess access) {
        if (!access.isPrivileged() && !Objects.equals(purchaseOrder.getRequesterUsername(), access.username())) {
            throw new BusinessException(ResponseCode.FORBIDDEN,
                    Translator.toLocale("response.code.purchase_order_not_owner"));
        }
    }

    private BusinessException invalidStatusTransition() {
        return new BusinessException(ResponseCode.BAD_REQUEST, "Invalid status transition");
    }

    private static String escapeLike(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    private PurchaseOrderResponse toResponse(PurchaseOrder purchaseOrder) {
        return new PurchaseOrderResponse(
                purchaseOrder.getIdf(),
                purchaseOrder.getPoNumber(),
                purchaseOrder.getVendorIdf(),
                purchaseOrder.getVendorName(),
                purchaseOrder.getRequesterUsername(),
                GeneralHelper.extractPoStatus(purchaseOrder.getStatus()),
                purchaseOrder.getTotalAmount(),
                purchaseOrder.getNotes(),
                purchaseOrder.getItems().stream().map(this::toItemResponse).toList(),
                purchaseOrder.getCreatedBy(),
                purchaseOrder.getCreatedAt(),
                purchaseOrder.getUpdatedBy(),
                purchaseOrder.getUpdatedAt()
        );
    }

    private PurchaseOrderItemResponse toItemResponse(PurchaseOrderItem item) {
        return new PurchaseOrderItemResponse(
                item.getIdf(),
                item.getItemName(),
                item.getItemDescription(),
                item.getQuantity(),
                item.getUnitPrice(),
                item.getSubtotal()
        );
    }
}
