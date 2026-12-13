CREATE TABLE IF NOT EXISTS public.m_purchase_order (
    purchase_order_id                 BIGSERIAL PRIMARY KEY,
    purchase_order_idf                UUID          NOT NULL UNIQUE,
    purchase_order_number             VARCHAR(50)   NOT NULL UNIQUE,
    purchase_order_vendor_idf         VARCHAR(64)   NOT NULL,
    purchase_order_vendor_name        VARCHAR(255),
    purchase_order_requester_username VARCHAR(255),
    purchase_order_status             INTEGER       NOT NULL,
    purchase_order_total_amount       NUMERIC(19,2) NOT NULL DEFAULT 0,
    purchase_order_notes              TEXT,
    purchase_order_created_by         VARCHAR(255),
    purchase_order_created_at         TIMESTAMP,
    purchase_order_updated_by         VARCHAR(255),
    purchase_order_updated_at         TIMESTAMP,
    purchase_order_version            BIGINT        NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS public.t_purchase_order_item (
    purchase_order_item_id                BIGSERIAL PRIMARY KEY,
    purchase_order_item_idf               UUID          NOT NULL UNIQUE,
    purchase_order_item_purchase_order_id BIGINT        NOT NULL REFERENCES public.m_purchase_order (purchase_order_id) ON DELETE CASCADE,
    purchase_order_item_name              VARCHAR(255)  NOT NULL,
    purchase_order_item_description       TEXT,
    purchase_order_item_quantity          INTEGER       NOT NULL,
    purchase_order_item_unit_price        NUMERIC(19,2) NOT NULL,
    purchase_order_item_subtotal          NUMERIC(19,2) NOT NULL,
    purchase_order_item_created_by        VARCHAR(255),
    purchase_order_item_created_at        TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_m_purchase_order_status ON public.m_purchase_order (purchase_order_status);
CREATE INDEX IF NOT EXISTS idx_m_purchase_order_vendor_idf ON public.m_purchase_order (purchase_order_vendor_idf);
CREATE INDEX IF NOT EXISTS idx_m_purchase_order_number ON public.m_purchase_order (purchase_order_number);
CREATE INDEX IF NOT EXISTS idx_m_purchase_order_requester ON public.m_purchase_order (purchase_order_requester_username);
CREATE INDEX IF NOT EXISTS idx_t_purchase_order_item_parent ON public.t_purchase_order_item (purchase_order_item_purchase_order_id);
