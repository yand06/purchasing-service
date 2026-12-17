package com.laawe.purchasing.purchasing.constant;

public class AppConstant {

    public static final String BASE_API_URL = "/api/v1/purchasing";
    public static final String PURCHASE_ORDERS_API = "/purchase-orders";
    public static final String PURCHASE_ORDER_BY_IDF_API = "/purchase-orders/{idf}";
    public static final String PURCHASE_ORDER_SUBMIT_API = "/purchase-orders/{idf}/submit";
    public static final String PURCHASE_ORDER_APPROVE_API = "/purchase-orders/{idf}/approve";
    public static final String PURCHASE_ORDER_REJECT_API = "/purchase-orders/{idf}/reject";
    public static final String PURCHASE_ORDER_COMPLETE_API = "/purchase-orders/{idf}/complete";
    public static final String PURCHASE_ORDER_CANCEL_API = "/purchase-orders/{idf}/cancel";

    public static final String PUBLIC = "public";

    /* M_PURCHASE_ORDER TABLE */
    public static final String TABLE_PURCHASE_ORDER = "m_purchase_order";
    public static final String PURCHASE_ORDER_ID = "purchase_order_id";
    public static final String PURCHASE_ORDER_IDF = "purchase_order_idf";
    public static final String PURCHASE_ORDER_NUMBER = "purchase_order_number";
    public static final String PURCHASE_ORDER_VENDOR_IDF = "purchase_order_vendor_idf";
    public static final String PURCHASE_ORDER_VENDOR_NAME = "purchase_order_vendor_name";
    public static final String PURCHASE_ORDER_REQUESTER_USERNAME = "purchase_order_requester_username";
    public static final String PURCHASE_ORDER_STATUS = "purchase_order_status";
    public static final String PURCHASE_ORDER_TOTAL_AMOUNT = "purchase_order_total_amount";
    public static final String PURCHASE_ORDER_NOTES = "purchase_order_notes";
    public static final String PURCHASE_ORDER_CREATED_BY = "purchase_order_created_by";
    public static final String PURCHASE_ORDER_CREATED_AT = "purchase_order_created_at";
    public static final String PURCHASE_ORDER_UPDATED_BY = "purchase_order_updated_by";
    public static final String PURCHASE_ORDER_UPDATED_AT = "purchase_order_updated_at";

    /* T_PURCHASE_ORDER_ITEM TABLE */
    public static final String TABLE_PURCHASE_ORDER_ITEM = "t_purchase_order_item";
    public static final String PURCHASE_ORDER_ITEM_ID = "purchase_order_item_id";
    public static final String PURCHASE_ORDER_ITEM_IDF = "purchase_order_item_idf";
    public static final String PURCHASE_ORDER_ITEM_PURCHASE_ORDER_ID = "purchase_order_item_purchase_order_id";
    public static final String PURCHASE_ORDER_ITEM_NAME = "purchase_order_item_name";
    public static final String PURCHASE_ORDER_ITEM_DESCRIPTION = "purchase_order_item_description";
    public static final String PURCHASE_ORDER_ITEM_QUANTITY = "purchase_order_item_quantity";
    public static final String PURCHASE_ORDER_ITEM_UNIT_PRICE = "purchase_order_item_unit_price";
    public static final String PURCHASE_ORDER_ITEM_SUBTOTAL = "purchase_order_item_subtotal";
    public static final String PURCHASE_ORDER_ITEM_CREATED_BY = "purchase_order_item_created_by";
    public static final String PURCHASE_ORDER_ITEM_CREATED_AT = "purchase_order_item_created_at";

    public static final String HEADER_X_USER_ID = "X-User-ID";
    public static final String HEADER_X_USER_NAME = "X-User-Name";
    public static final String HEADER_X_USER_ROLES = "X-User-Roles";
    public static final String ROLE_PREFIX = "ROLE_";
    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_SUPERUSER = "SUPERUSER";
    public static final String ROLE_USER = "USER";

    public static final Integer STATUS_DRAFT = 1;
    public static final Integer STATUS_SUBMITTED = 2;
    public static final Integer STATUS_APPROVED = 3;
    public static final Integer STATUS_REJECTED = 4;
    public static final Integer STATUS_COMPLETED = 5;
    public static final Integer STATUS_CANCELLED = 6;

    public static final String ACTION_PO_CREATED = "PO_CREATED";
    public static final String ACTION_PO_UPDATED = "PO_UPDATED";
    public static final String ACTION_PO_SUBMITTED = "PO_SUBMITTED";
    public static final String ACTION_PO_APPROVED = "PO_APPROVED";
    public static final String ACTION_PO_REJECTED = "PO_REJECTED";
    public static final String ACTION_PO_COMPLETED = "PO_COMPLETED";
    public static final String ACTION_PO_CANCELLED = "PO_CANCELLED";

    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_SIZE = 10;
    public static final int MAX_PAGE_SIZE = 100;

    public static final String SERVICE_NAME = "PURCHASING-SERVICE";
    public static final String TEXT = "TEXT";

    /* T_OUTBOX_EVENT TABLE */
    public static final String TABLE_OUTBOX_EVENT = "t_outbox_event";
    public static final String OUTBOX_EVENT_ID = "outbox_event_id";
    public static final String OUTBOX_EVENT_IDF = "outbox_event_idf";
    public static final String OUTBOX_EVENT_TYPE = "outbox_event_type";
    public static final String OUTBOX_EVENT_TOPIC = "outbox_event_topic";
    public static final String OUTBOX_EVENT_KEY = "outbox_event_key";
    public static final String OUTBOX_EVENT_PAYLOAD = "outbox_event_payload";
    public static final String OUTBOX_EVENT_STATUS = "outbox_event_status";
    public static final String OUTBOX_EVENT_RETRY_COUNT = "outbox_event_retry_count";
    public static final String OUTBOX_EVENT_LAST_ERROR = "outbox_event_last_error";
    public static final String OUTBOX_EVENT_CREATED_AT = "outbox_event_created_at";
    public static final String OUTBOX_EVENT_PUBLISHED_AT = "outbox_event_published_at";
}
