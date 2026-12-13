package com.laawe.purchasing.purchasing.service;

import com.laawe.purchasing.common.response.GenericApiResponse;
import com.laawe.purchasing.purchasing.dto.request.CreatePurchaseOrderRequest;
import com.laawe.purchasing.purchasing.dto.request.UpdatePurchaseOrderRequest;
import com.laawe.purchasing.purchasing.dto.response.PurchaseOrderResponse;
import org.springframework.data.domain.Page;

import java.util.UUID;

public interface PurchaseOrderService {

    GenericApiResponse<Page<PurchaseOrderResponse>> getAll(String search, Integer status, int page, int size);

    GenericApiResponse<PurchaseOrderResponse> getByIdf(UUID idf);

    GenericApiResponse<PurchaseOrderResponse> create(CreatePurchaseOrderRequest request, String user);

    GenericApiResponse<PurchaseOrderResponse> update(UUID idf, UpdatePurchaseOrderRequest request, String user);

    GenericApiResponse<PurchaseOrderResponse> submit(UUID idf, String user);

    GenericApiResponse<PurchaseOrderResponse> approve(UUID idf, String user);

    GenericApiResponse<PurchaseOrderResponse> reject(UUID idf, String user);

    GenericApiResponse<PurchaseOrderResponse> complete(UUID idf, String user);

    GenericApiResponse<PurchaseOrderResponse> cancel(UUID idf, String user);
}
