package com.laawe.purchasing.purchasing.controller;

import com.laawe.purchasing.common.constant.ResponseCode;
import com.laawe.purchasing.common.constant.GatewayHeaders;
import com.laawe.purchasing.common.exception.BusinessException;
import com.laawe.purchasing.common.exception.GlobalExceptionHandler;
import com.laawe.purchasing.common.response.GenericApiResponse;
import com.laawe.purchasing.common.security.GatewayHeaderAuthenticationFilter;
import com.laawe.purchasing.purchasing.config.SecurityConfig;
import com.laawe.purchasing.purchasing.config.SecurityExceptionHandler;
import com.laawe.purchasing.purchasing.dto.response.PurchaseOrderItemResponse;
import com.laawe.purchasing.purchasing.dto.response.PurchaseOrderResponse;
import com.laawe.purchasing.purchasing.service.PurchaseOrderService;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = PurchaseOrderController.class)
@Import({GlobalExceptionHandler.class, SecurityConfig.class, SecurityExceptionHandler.class})
@ActiveProfiles("test")
class PurchaseOrderControllerTest {

    private static final String GATEWAY_SECRET = "test-gateway-secret";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PurchaseOrderService purchaseOrderService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getAllWithoutGatewayHeadersReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/purchasing/purchase-orders"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("07"));
    }

    @Test
    void requestWithInvalidGatewaySecretReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/purchasing/purchase-orders")
                        .header(GatewayHeaders.GATEWAY_SECRET, "wrong-secret")
                        .header(GatewayHeaders.USER_ID, UUID.randomUUID().toString())
                        .header(GatewayHeaders.USER_ROLES, "ROLE_ADMIN"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createWithGatewayHeadersReturnsOk() throws Exception {
        when(purchaseOrderService.create(any(), eq("user-1")))
                .thenReturn(GenericApiResponse.success(purchaseOrderResponse(), "SUCCESSFULLY CREATED PURCHASE ORDER"));

        mockMvc.perform(post("/api/v1/purchasing/purchase-orders")
                        .header(GatewayHeaders.GATEWAY_SECRET, GATEWAY_SECRET)
                        .header(GatewayHeaders.USER_ID, "user-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("00"))
                .andExpect(jsonPath("$.data.poNumber").value("PO-20261212-0001"));
    }

    @Test
    void approveWithUserRoleReturnsForbidden() throws Exception {
        mockMvc.perform(post("/api/v1/purchasing/purchase-orders/{idf}/approve", UUID.randomUUID())
                        .header(GatewayHeaders.GATEWAY_SECRET, GATEWAY_SECRET)
                        .header(GatewayHeaders.USER_ID, "user-1")
                        .header(GatewayHeaders.USER_ROLES, "ROLE_USER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("06"));
    }

    @Test
    void approveWithAdminRoleReturnsOk() throws Exception {
        UUID idf = UUID.randomUUID();
        when(purchaseOrderService.approve(eq(idf), argThat(
                access -> access != null && "user-1".equals(access.username()) && access.isPrivileged())))
                .thenReturn(GenericApiResponse.success(purchaseOrderResponse()));

        mockMvc.perform(post("/api/v1/purchasing/purchase-orders/{idf}/approve", idf)
                        .header(GatewayHeaders.GATEWAY_SECRET, GATEWAY_SECRET)
                        .header(GatewayHeaders.USER_ID, "user-1")
                        .header(GatewayHeaders.USER_ROLES, "ROLE_ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("00"));
    }

    @Test
    void createWithEmptyItemsReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/purchasing/purchase-orders")
                        .header(GatewayHeaders.GATEWAY_SECRET, GATEWAY_SECRET)
                        .header(GatewayHeaders.USER_ID, "user-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "vendorIdf": "vendor-1",
                                  "vendorName": "PT Alpha",
                                  "items": []
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("02"));
    }

    @Test
    void getAllWithUserRoleHeaderReturnsOk() throws Exception {
        when(purchaseOrderService.getAll(any(), any(), anyInt(), anyInt(),
                any(com.laawe.purchasing.purchasing.util.PurchaseOrderAccess.class)))
                .thenReturn(GenericApiResponse.success(new PageImpl<>(List.of())));

        mockMvc.perform(get("/api/v1/purchasing/purchase-orders")
                        .header(GatewayHeaders.GATEWAY_SECRET, GATEWAY_SECRET)
                        .header(GatewayHeaders.USER_ID, "user-1")
                        .header(GatewayHeaders.USER_ROLES, "ROLE_USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("00"));
    }

    @Test
    void ownershipViolationReturnsForbidden() throws Exception {
        UUID idf = UUID.randomUUID();
        doThrow(new BusinessException(ResponseCode.FORBIDDEN,
                "You do not have access to this purchase order"))
                .when(purchaseOrderService).cancel(any(UUID.class),
                        any(com.laawe.purchasing.purchasing.util.PurchaseOrderAccess.class));

        mockMvc.perform(post("/api/v1/purchasing/purchase-orders/{idf}/cancel", idf)
                        .header(GatewayHeaders.GATEWAY_SECRET, GATEWAY_SECRET)
                        .header(GatewayHeaders.USER_ID, "user-1")
                        .header(GatewayHeaders.USER_ROLES, "ROLE_USER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("06"));
    }

    @Test
    void mutationWithoutRoleHeaderStillRequiresGatewayAuth() throws Exception {
        UUID idf = UUID.randomUUID();
        doThrow(new BusinessException(ResponseCode.FORBIDDEN,
                "You do not have access to this purchase order"))
                .when(purchaseOrderService).cancel(any(UUID.class),
                        any(com.laawe.purchasing.purchasing.util.PurchaseOrderAccess.class));

        mockMvc.perform(post("/api/v1/purchasing/purchase-orders/{idf}/cancel", idf)
                        .header(GatewayHeaders.GATEWAY_SECRET, GATEWAY_SECRET)
                        .header(GatewayHeaders.USER_ID, "user-1"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("06"));
    }

    @Test
    void gatewaySecretIsStrippedOnErrorDispatch() throws Exception {
        assertGatewaySecretStripped(DispatcherType.ERROR);
    }

    @Test
    void gatewaySecretIsStrippedOnAsyncDispatch() throws Exception {
        assertGatewaySecretStripped(DispatcherType.ASYNC);
    }

    private void assertGatewaySecretStripped(DispatcherType dispatcherType) throws Exception {
        SecurityContextHolder.clearContext();
        GatewayHeaderAuthenticationFilter filter = new GatewayHeaderAuthenticationFilter(GATEWAY_SECRET);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setDispatcherType(dispatcherType);
        request.addHeader(GatewayHeaders.GATEWAY_SECRET, GATEWAY_SECRET);
        request.addHeader(GatewayHeaders.USER_ID, "user-1");
        request.addHeader(GatewayHeaders.USER_ROLES, "ROLE_ADMIN");
        MockFilterChain filterChain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), filterChain);

        HttpServletRequest chained = (HttpServletRequest) filterChain.getRequest();
        assertThat(chained).isNotNull();
        assertThat(chained.getHeader(GatewayHeaders.GATEWAY_SECRET)).isNull();
    }

    private String validCreateBody() {
        return """
                {
                  "vendorIdf": "9c1e7f2a-0000-0000-0000-000000000001",
                  "vendorName": "PT Alpha",
                  "items": [
                    {
                      "itemName": "Laptop",
                      "itemDescription": "14 inch",
                      "quantity": 2,
                      "unitPrice": 10.50
                    }
                  ],
                  "notes": "urgent"
                }
                """;
    }

    private PurchaseOrderResponse purchaseOrderResponse() {
        return new PurchaseOrderResponse(
                UUID.randomUUID(),
                "PO-20261212-0001",
                UUID.randomUUID().toString(),
                "PT Alpha",
                "requester-1",
                "DRAFT",
                new BigDecimal("36.00"),
                "urgent",
                List.of(new PurchaseOrderItemResponse(
                        UUID.randomUUID(),
                        "Laptop",
                        "14 inch",
                        2,
                        new BigDecimal("10.50"),
                        new BigDecimal("21.00")
                )),
                "user-1",
                LocalDateTime.now(),
                "user-1",
                LocalDateTime.now()
        );
    }
}
