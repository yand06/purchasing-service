package com.laawe.purchasing.purchasing.service;

import com.laawe.purchasing.common.response.GenericApiResponse;
import com.laawe.purchasing.purchasing.dto.request.CreatePurchaseOrderRequest;
import com.laawe.purchasing.purchasing.dto.request.UpdatePurchaseOrderRequest;
import com.laawe.purchasing.purchasing.dto.response.PurchaseOrderResponse;
import com.laawe.purchasing.purchasing.util.PurchaseOrderAccess;
import org.springframework.data.domain.Page;

import java.util.UUID;

public interface PurchaseOrderService {

    GenericApiResponse<Page<PurchaseOrderResponse>> getAll(String search, Integer status, int page, int size, PurchaseOrderAccess access);

    GenericApiResponse<PurchaseOrderResponse> getByIdf(UUID idf, PurchaseOrderAccess access);

    GenericApiResponse<PurchaseOrderResponse> create(CreatePurchaseOrderRequest request, String user);

    GenericApiResponse<PurchaseOrderResponse> update(UUID idf, UpdatePurchaseOrderRequest request, PurchaseOrderAccess access);

    GenericApiResponse<PurchaseOrderResponse> submit(UUID idf, PurchaseOrderAccess access);

    GenericApiResponse<PurchaseOrderResponse> approve(UUID idf, PurchaseOrderAccess access);

    GenericApiResponse<PurchaseOrderResponse> reject(UUID idf, PurchaseOrderAccess access);

    GenericApiResponse<PurchaseOrderResponse> complete(UUID idf, PurchaseOrderAccess access);

    GenericApiResponse<PurchaseOrderResponse> cancel(UUID idf, PurchaseOrderAccess access);
}
