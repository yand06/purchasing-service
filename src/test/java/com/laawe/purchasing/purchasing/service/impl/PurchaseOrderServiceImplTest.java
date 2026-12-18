package com.laawe.purchasing.purchasing.service.impl;

import com.laawe.purchasing.common.constant.ResponseCode;
import com.laawe.purchasing.common.dto.LogRequest;
import com.laawe.purchasing.common.dto.NotificationRequest;
import com.laawe.purchasing.common.exception.BusinessException;
import com.laawe.purchasing.common.response.GenericApiResponse;
import com.laawe.purchasing.purchasing.dto.request.CreatePurchaseOrderRequest;
import com.laawe.purchasing.purchasing.dto.request.PurchaseOrderItemRequest;
import com.laawe.purchasing.purchasing.dto.request.UpdatePurchaseOrderRequest;
import com.laawe.purchasing.purchasing.dto.response.PurchaseOrderResponse;
import com.laawe.purchasing.purchasing.entity.PurchaseOrder;
import com.laawe.purchasing.purchasing.repository.PurchaseOrderRepository;
import com.laawe.purchasing.purchasing.util.AuditLogPublisher;
import com.laawe.purchasing.purchasing.util.NotificationPublisher;
import com.laawe.purchasing.purchasing.util.PurchaseOrderAccess;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.laawe.purchasing.purchasing.constant.AppConstant.STATUS_APPROVED;
import static com.laawe.purchasing.purchasing.constant.AppConstant.STATUS_CANCELLED;
import static com.laawe.purchasing.purchasing.constant.AppConstant.STATUS_COMPLETED;
import static com.laawe.purchasing.purchasing.constant.AppConstant.STATUS_DRAFT;
import static com.laawe.purchasing.purchasing.constant.AppConstant.STATUS_REJECTED;
import static com.laawe.purchasing.purchasing.constant.AppConstant.STATUS_SUBMITTED;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PurchaseOrderServiceImplTest {

    @Mock
    private PurchaseOrderRepository purchaseOrderRepository;

    @Mock
    private AuditLogPublisher auditLogPublisher;

    @Mock
    private NotificationPublisher notificationPublisher;

    @InjectMocks
    private PurchaseOrderServiceImpl purchaseOrderService;

    private PurchaseOrderAccess access(String user, String... roles) {
        return new PurchaseOrderAccess(user, Set.of(roles));
    }

    @Test
    void createComputesTotalAmountAndSetsDraftStatus() {
        when(purchaseOrderRepository.count()).thenReturn(0L);
        when(purchaseOrderRepository.existsByPoNumber(anyString())).thenReturn(false);
        when(purchaseOrderRepository.save(any(PurchaseOrder.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GenericApiResponse<PurchaseOrderResponse> response = purchaseOrderService.create(createRequest(), "user-1");

        assertEquals("DRAFT", response.getData().status());
        assertTrue(response.getData().poNumber().startsWith("PO-"));
        assertEquals("user-1", response.getData().requesterUsername());
        assertEquals(0, new BigDecimal("36.00").compareTo(response.getData().totalAmount()));
        assertEquals(0, new BigDecimal("21.00").compareTo(response.getData().items().get(0).subtotal()));
        assertEquals(0, new BigDecimal("15.00").compareTo(response.getData().items().get(1).subtotal()));
        verify(purchaseOrderRepository).save(any(PurchaseOrder.class));
        verify(auditLogPublisher).publish(any(LogRequest.class));
    }

    @Test
    void createRetriesWhenPoNumberCollidesAndSucceeds() {
        when(purchaseOrderRepository.count()).thenReturn(0L);
        when(purchaseOrderRepository.existsByPoNumber(anyString())).thenReturn(false);
        when(purchaseOrderRepository.save(any(PurchaseOrder.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GenericApiResponse<PurchaseOrderResponse> response = purchaseOrderService.create(createRequest(), "user-1");

        assertNotNull(response.getData().poNumber());
        verify(purchaseOrderRepository, times(2)).save(any(PurchaseOrder.class));
    }

    @Test
    void createFailsAfterAllPoNumberAttempts() {
        when(purchaseOrderRepository.count()).thenReturn(0L);
        when(purchaseOrderRepository.existsByPoNumber(anyString())).thenReturn(false);
        when(purchaseOrderRepository.save(any(PurchaseOrder.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> purchaseOrderService.create(createRequest(), "user-1"));

        assertEquals(ResponseCode.BAD_REQUEST, ex.getResponseCode());
        assertEquals("Unable to generate unique purchase order number", ex.getMessage());
        verify(purchaseOrderRepository, times(5)).save(any(PurchaseOrder.class));
    }

    @Test
    void createNormalizesUnitPriceToTwoDecimals() {
        when(purchaseOrderRepository.count()).thenReturn(0L);
        when(purchaseOrderRepository.existsByPoNumber(anyString())).thenReturn(false);
        when(purchaseOrderRepository.save(any(PurchaseOrder.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CreatePurchaseOrderRequest request = CreatePurchaseOrderRequest.builder()
                .vendorIdf(UUID.randomUUID().toString())
                .vendorName("PT Alpha")
                .items(List.of(item(3, "10.555")))
                .build();

        GenericApiResponse<PurchaseOrderResponse> response = purchaseOrderService.create(request, "user-1");

        assertEquals(new BigDecimal("10.56"), response.getData().items().get(0).unitPrice());
        assertEquals(new BigDecimal("31.68"), response.getData().items().get(0).subtotal());
        assertEquals(new BigDecimal("31.68"), response.getData().totalAmount());
    }

    @Test
    void createMapsOptimisticLockFailureToBadRequest() {
        when(purchaseOrderRepository.count()).thenReturn(0L);
        when(purchaseOrderRepository.existsByPoNumber(anyString())).thenReturn(false);
        when(purchaseOrderRepository.save(any(PurchaseOrder.class)))
                .thenThrow(new ObjectOptimisticLockingFailureException(PurchaseOrder.class, 1L));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> purchaseOrderService.create(createRequest(), "user-1"));

        assertEquals(ResponseCode.BAD_REQUEST, ex.getResponseCode());
        assertEquals("Purchase order was modified concurrently, please retry", ex.getMessage());
    }

    @Test
    void updateRejectsNonDraftPurchaseOrder() {
        UUID idf = UUID.randomUUID();
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.of(purchaseOrder(idf, STATUS_APPROVED)));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> purchaseOrderService.update(idf, UpdatePurchaseOrderRequest.builder().notes("changed").build(), access("requester-1", "USER")));

        assertEquals(ResponseCode.BAD_REQUEST, ex.getResponseCode());
        verify(purchaseOrderRepository, never()).save(any());
        verifyNoInteractions(auditLogPublisher, notificationPublisher);
    }

    @Test
    void updateReplacesItemsAndRecalculatesTotal() {
        UUID idf = UUID.randomUUID();
        PurchaseOrder purchaseOrder = purchaseOrder(idf, STATUS_DRAFT);
        purchaseOrder.getItems().add(com.laawe.purchasing.purchasing.entity.PurchaseOrderItem.builder()
                .itemName("Old")
                .quantity(1)
                .unitPrice(new BigDecimal("99.00"))
                .subtotal(new BigDecimal("99.00"))
                .build());
        purchaseOrder.setTotalAmount(new BigDecimal("99.00"));
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.of(purchaseOrder));
        when(purchaseOrderRepository.save(any(PurchaseOrder.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UpdatePurchaseOrderRequest request = UpdatePurchaseOrderRequest.builder()
                .items(List.of(item(2, "10.50"), item(3, "5.00")))
                .build();

        GenericApiResponse<PurchaseOrderResponse> response = purchaseOrderService.update(idf, request, access("requester-1", "USER"));

        assertEquals(2, response.getData().items().size());
        assertEquals(0, new BigDecimal("36.00").compareTo(response.getData().totalAmount()));
        assertEquals(0, new BigDecimal("36.00").compareTo(purchaseOrder.getTotalAmount()));
        verify(auditLogPublisher).publish(any(LogRequest.class));
    }

    @Test
    void updateIgnoresBlankVendorFields() {
        UUID idf = UUID.randomUUID();
        PurchaseOrder purchaseOrder = purchaseOrder(idf, STATUS_DRAFT);
        purchaseOrder.setVendorName("PT Alpha");
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.of(purchaseOrder));
        when(purchaseOrderRepository.save(any(PurchaseOrder.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UpdatePurchaseOrderRequest request = UpdatePurchaseOrderRequest.builder()
                .vendorIdf("  ")
                .vendorName("")
                .build();

        GenericApiResponse<PurchaseOrderResponse> response = purchaseOrderService.update(idf, request, access("requester-1", "USER"));

        assertEquals(purchaseOrder.getVendorIdf(), response.getData().vendorIdf());
        assertEquals("PT Alpha", response.getData().vendorName());
    }

    @Test
    void updateMapsOptimisticLockFailureToBadRequest() {
        UUID idf = UUID.randomUUID();
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.of(purchaseOrder(idf, STATUS_DRAFT)));
        when(purchaseOrderRepository.save(any(PurchaseOrder.class)))
                .thenThrow(new ObjectOptimisticLockingFailureException(PurchaseOrder.class, 1L));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> purchaseOrderService.update(idf,
                        UpdatePurchaseOrderRequest.builder().notes("changed").build(), access("requester-1", "USER")));

        assertEquals(ResponseCode.BAD_REQUEST, ex.getResponseCode());
    }

    @Test
    void submitMovesDraftToSubmittedAndPublishesNotification() {
        UUID idf = UUID.randomUUID();
        PurchaseOrder purchaseOrder = purchaseOrder(idf, STATUS_DRAFT);
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.of(purchaseOrder));
        when(purchaseOrderRepository.save(any(PurchaseOrder.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GenericApiResponse<PurchaseOrderResponse> response = purchaseOrderService.submit(idf, access("requester-1", "USER"));

        assertEquals("SUBMITTED", response.getData().status());
        assertEquals(STATUS_SUBMITTED, purchaseOrder.getStatus());

        ArgumentCaptor<NotificationRequest> captor = ArgumentCaptor.forClass(NotificationRequest.class);
        verify(notificationPublisher).publish(captor.capture());
        NotificationRequest notification = captor.getValue();
        assertEquals("PURCHASE_ORDER_SUBMITTED", notification.getNotificationType());
        assertEquals("PURCHASING-SERVICE", notification.getServiceName());
        assertEquals("requester-1", notification.getRecipientUsername());
        assertEquals("PO-20261212-0001", notification.getPayload().get("poNumber"));
        assertEquals("SUBMITTED", notification.getPayload().get("status"));
        verify(auditLogPublisher).publish(any(LogRequest.class));
    }

    @Test
    void submitRejectsInvalidStatusTransition() {
        UUID idf = UUID.randomUUID();
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.of(purchaseOrder(idf, STATUS_APPROVED)));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> purchaseOrderService.submit(idf, access("requester-1", "USER")));

        assertEquals(ResponseCode.BAD_REQUEST, ex.getResponseCode());
        verify(purchaseOrderRepository, never()).save(any());
        verifyNoInteractions(notificationPublisher);
    }

    @Test
    void approveMovesSubmittedToApproved() {
        UUID idf = UUID.randomUUID();
        PurchaseOrder purchaseOrder = purchaseOrder(idf, STATUS_SUBMITTED);
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.of(purchaseOrder));
        when(purchaseOrderRepository.save(any(PurchaseOrder.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GenericApiResponse<PurchaseOrderResponse> response = purchaseOrderService.approve(idf, access("admin-1", "ADMIN"));

        assertEquals("APPROVED", response.getData().status());
        assertEquals(STATUS_APPROVED, purchaseOrder.getStatus());
        verify(notificationPublisher).publish(any(NotificationRequest.class));
        verify(auditLogPublisher).publish(any(LogRequest.class));
    }

    @Test
    void rejectMovesSubmittedToRejected() {
        UUID idf = UUID.randomUUID();
        PurchaseOrder purchaseOrder = purchaseOrder(idf, STATUS_SUBMITTED);
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.of(purchaseOrder));
        when(purchaseOrderRepository.save(any(PurchaseOrder.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GenericApiResponse<PurchaseOrderResponse> response = purchaseOrderService.reject(idf, access("admin-1", "ADMIN"));

        assertEquals("REJECTED", response.getData().status());
        assertEquals(STATUS_REJECTED, purchaseOrder.getStatus());
        ArgumentCaptor<NotificationRequest> captor = ArgumentCaptor.forClass(NotificationRequest.class);
        verify(notificationPublisher).publish(captor.capture());
        assertEquals("PURCHASE_ORDER_REJECTED", captor.getValue().getNotificationType());
        verify(auditLogPublisher).publish(any(LogRequest.class));
    }

    @Test
    void completeMovesApprovedToCompleted() {
        UUID idf = UUID.randomUUID();
        PurchaseOrder purchaseOrder = purchaseOrder(idf, STATUS_APPROVED);
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.of(purchaseOrder));
        when(purchaseOrderRepository.save(any(PurchaseOrder.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GenericApiResponse<PurchaseOrderResponse> response = purchaseOrderService.complete(idf, access("requester-1", "USER"));

        assertEquals("COMPLETED", response.getData().status());
        assertEquals(STATUS_COMPLETED, purchaseOrder.getStatus());
        verify(notificationPublisher).publish(any(NotificationRequest.class));
        verify(auditLogPublisher).publish(any(LogRequest.class));
    }

    @Test
    void cancelMovesDraftToCancelled() {
        UUID idf = UUID.randomUUID();
        PurchaseOrder purchaseOrder = purchaseOrder(idf, STATUS_DRAFT);
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.of(purchaseOrder));
        when(purchaseOrderRepository.save(any(PurchaseOrder.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GenericApiResponse<PurchaseOrderResponse> response = purchaseOrderService.cancel(idf, access("requester-1", "USER"));

        assertEquals("CANCELLED", response.getData().status());
        assertEquals(STATUS_CANCELLED, purchaseOrder.getStatus());
        verify(notificationPublisher).publish(any(NotificationRequest.class));
        verify(auditLogPublisher).publish(any(LogRequest.class));
    }

    @Test
    void cancelRejectsApprovedPurchaseOrder() {
        UUID idf = UUID.randomUUID();
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.of(purchaseOrder(idf, STATUS_APPROVED)));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> purchaseOrderService.cancel(idf, access("requester-1", "USER")));

        assertEquals(ResponseCode.BAD_REQUEST, ex.getResponseCode());
        verify(purchaseOrderRepository, never()).save(any());
        verifyNoInteractions(notificationPublisher);
    }

    @Test
    void getByIdfThrowsDataNotFoundWhenRepositoryEmpty() {
        UUID idf = UUID.randomUUID();
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () -> purchaseOrderService.getByIdf(idf, access("user-1", "USER")));

        assertEquals(ResponseCode.DATA_NOT_FOUND, ex.getResponseCode());
    }

    @Test
    void updateRejectsNonOwnerWithoutPrivilegedRole() {
        UUID idf = UUID.randomUUID();
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.of(purchaseOrder(idf, STATUS_DRAFT)));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> purchaseOrderService.update(idf, UpdatePurchaseOrderRequest.builder().notes("x").build(),
                        access("intruder-1", "USER")));

        assertEquals(ResponseCode.FORBIDDEN, ex.getResponseCode());
        verify(purchaseOrderRepository, never()).save(any());
    }

    @Test
    void ownerCanMutateOwnPurchaseOrder() {
        UUID idf = UUID.randomUUID();
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.of(purchaseOrder(idf, STATUS_DRAFT)));
        when(purchaseOrderRepository.save(any(PurchaseOrder.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GenericApiResponse<PurchaseOrderResponse> response =
                purchaseOrderService.submit(idf, access("requester-1", "USER"));

        assertEquals("SUBMITTED", response.getData().status());
    }

    @Test
    void adminCanMutateForeignPurchaseOrder() {
        UUID idf = UUID.randomUUID();
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.of(purchaseOrder(idf, STATUS_DRAFT)));
        when(purchaseOrderRepository.save(any(PurchaseOrder.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GenericApiResponse<PurchaseOrderResponse> response =
                purchaseOrderService.submit(idf, access("admin-1", "ADMIN"));

        assertEquals("SUBMITTED", response.getData().status());
    }

    @Test
    void getByIdfRejectsNonOwnerWithoutPrivilegedRole() {
        UUID idf = UUID.randomUUID();
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.of(purchaseOrder(idf, STATUS_DRAFT)));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> purchaseOrderService.getByIdf(idf, access("intruder-1", "USER")));

        assertEquals(ResponseCode.FORBIDDEN, ex.getResponseCode());
    }

    @Test
    void getByIdfAllowsAdminForForeignPurchaseOrder() {
        UUID idf = UUID.randomUUID();
        when(purchaseOrderRepository.findByIdf(idf)).thenReturn(Optional.of(purchaseOrder(idf, STATUS_DRAFT)));

        GenericApiResponse<PurchaseOrderResponse> response =
                purchaseOrderService.getByIdf(idf, access("admin-1", "ADMIN"));

        assertEquals(idf, response.getData().idf());
    }

    private CreatePurchaseOrderRequest createRequest() {
        return CreatePurchaseOrderRequest.builder()
                .vendorIdf(UUID.randomUUID().toString())
                .vendorName("PT Alpha")
                .items(List.of(item(2, "10.50"), item(3, "5.00")))
                .notes("urgent")
                .build();
    }

    @Test
    void getAllRunsForNonPrivilegedUser() {
        when(purchaseOrderRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class),
                any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(org.springframework.data.domain.Page.empty());

        purchaseOrderService.getAll(null, null, 1, 10, access("requester-1", "USER"));

        verify(purchaseOrderRepository).findAll(any(org.springframework.data.jpa.domain.Specification.class),
                any(org.springframework.data.domain.Pageable.class));
    }

    @Test
    void getAllRunsForPrivilegedUser() {
        when(purchaseOrderRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class),
                any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(org.springframework.data.domain.Page.empty());

        purchaseOrderService.getAll(null, null, 1, 10, access("admin-1", "ADMIN"));

        verify(purchaseOrderRepository).findAll(any(org.springframework.data.jpa.domain.Specification.class),
                any(org.springframework.data.domain.Pageable.class));
    }

    private PurchaseOrderItemRequest item(int quantity, String unitPrice) {
        return PurchaseOrderItemRequest.builder()
                .itemName("Item " + quantity)
                .itemDescription("Description " + quantity)
                .quantity(quantity)
                .unitPrice(new BigDecimal(unitPrice))
                .build();
    }

    private PurchaseOrder purchaseOrder(UUID idf, Integer status) {
        return PurchaseOrder.builder()
                .id(1L)
                .idf(idf)
                .poNumber("PO-20261212-0001")
                .vendorIdf(UUID.randomUUID().toString())
                .vendorName("PT Alpha")
                .requesterUsername("requester-1")
                .status(status)
                .totalAmount(BigDecimal.ZERO)
                .createdAt(LocalDateTime.now())
                .build();
    }
}
