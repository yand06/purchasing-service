package com.laawe.purchasing.purchasing.controller;

import com.laawe.purchasing.common.exception.GlobalExceptionHandler;
import com.laawe.purchasing.common.response.GenericApiResponse;
import com.laawe.purchasing.purchasing.config.HeaderAuthenticationFilter;
import com.laawe.purchasing.purchasing.config.SecurityConfig;
import com.laawe.purchasing.purchasing.dto.response.PurchaseOrderItemResponse;
import com.laawe.purchasing.purchasing.dto.response.PurchaseOrderResponse;
import com.laawe.purchasing.purchasing.service.PurchaseOrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = PurchaseOrderController.class)
@Import({GlobalExceptionHandler.class, SecurityConfig.class, HeaderAuthenticationFilter.class})
@ActiveProfiles("test")
class PurchaseOrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PurchaseOrderService purchaseOrderService;

    @Test
    void getAllWithoutAuthHeadersReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/purchasing/purchase-orders"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("07"));
    }

    @Test
    void requestFromUntrustedProxyAddressReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/purchasing/purchase-orders")
                        .with(request -> {
                            request.setRemoteAddr("203.0.113.9");
                            return request;
                        })
                        .header("X-User-ID", UUID.randomUUID().toString())
                        .header("X-User-Roles", "admin"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("07"));
    }

    @Test
    void requestFromIpv4MappedLoopbackProxyAddressIsTrusted() throws Exception {
        mockMvc.perform(get("/api/v1/purchasing/purchase-orders")
                        .with(request -> {
                            request.setRemoteAddr("::ffff:127.0.0.1");
                            return request;
                        })
                        .header("X-User-ID", UUID.randomUUID().toString()))
                .andExpect(status().isOk());
    }

    @Test
    void createWithUserHeaderReturnsOk() throws Exception {
        when(purchaseOrderService.create(any(), eq("user-1")))
                .thenReturn(GenericApiResponse.success(purchaseOrderResponse(), "SUCCESSFULLY CREATED PURCHASE ORDER"));

        mockMvc.perform(post("/api/v1/purchasing/purchase-orders")
                        .with(request -> {
                            request.setRemoteAddr("127.0.0.1");
                            return request;
                        })
                        .header("X-User-ID", "user-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("00"))
                .andExpect(jsonPath("$.data.poNumber").value("PO-20261212-0001"));
    }

    @Test
    void createUsesUserNameAsActingUserWhenPresent() throws Exception {
        when(purchaseOrderService.create(any(), eq("alice")))
                .thenReturn(GenericApiResponse.success(purchaseOrderResponse(), "SUCCESSFULLY CREATED PURCHASE ORDER"));

        mockMvc.perform(post("/api/v1/purchasing/purchase-orders")
                        .with(request -> {
                            request.setRemoteAddr("127.0.0.1");
                            return request;
                        })
                        .header("X-User-ID", UUID.randomUUID().toString())
                        .header("X-User-Name", "alice")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("00"));
    }

    @Test
    void approveWithUserRoleReturnsForbidden() throws Exception {
        mockMvc.perform(post("/api/v1/purchasing/purchase-orders/{idf}/approve", UUID.randomUUID())
                        .with(request -> {
                            request.setRemoteAddr("127.0.0.1");
                            return request;
                        })
                        .header("X-User-ID", "user-1")
                        .header("X-User-Roles", "ROLE_USER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("06"));
    }

    @Test
    void approveWithAdminRoleReturnsOk() throws Exception {
        UUID idf = UUID.randomUUID();
        when(purchaseOrderService.approve(eq(idf), eq("user-1")))
                .thenReturn(GenericApiResponse.success(purchaseOrderResponse()));

        mockMvc.perform(post("/api/v1/purchasing/purchase-orders/{idf}/approve", idf)
                        .with(request -> {
                            request.setRemoteAddr("127.0.0.1");
                            return request;
                        })
                        .header("X-User-ID", "user-1")
                        .header("X-User-Roles", "ROLE_ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("00"));
    }

    @Test
    void createWithEmptyItemsReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/purchasing/purchase-orders")
                        .with(request -> {
                            request.setRemoteAddr("127.0.0.1");
                            return request;
                        })
                        .header("X-User-ID", "user-1")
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
