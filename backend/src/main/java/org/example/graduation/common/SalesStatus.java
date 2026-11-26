package org.example.graduation.common;

/**
 * 销售与售后状态常量。
 */
public final class SalesStatus {

    private SalesStatus() {
    }

    // 销售订单
    public static final String ORDER_DRAFT = "DRAFT";
    public static final String ORDER_PENDING_SHIPMENT = "PENDING_SHIPMENT";
    public static final String ORDER_PARTIAL_SHIPPED = "PARTIAL_SHIPPED";
    public static final String ORDER_SHIPPED = "SHIPPED";
    public static final String ORDER_COMPLETED = "COMPLETED";
    public static final String ORDER_CANCELLED = "CANCELLED";

    // 领料单
    public static final String ISSUE_ISSUED = "ISSUED";
    public static final String ISSUE_PARTIALLY_RETURNED = "PARTIALLY_RETURNED";
    public static final String ISSUE_RETURNED = "RETURNED";

    // 发货单
    public static final String SHIPMENT_SHIPPED = "SHIPPED";
    public static final String SHIPMENT_CANCELLED = "CANCELLED";

    // 售后类型
    public static final String TYPE_RETURN = "RETURN";
    public static final String TYPE_EXCHANGE = "EXCHANGE";
    public static final String TYPE_REPAIR = "REPAIR";
    public static final String TYPE_CONSULT = "CONSULT";

    // 售后状态
    public static final String AFTER_PENDING = "PENDING";
    public static final String AFTER_PROCESSING = "PROCESSING";
    public static final String AFTER_PENDING_ACCEPTANCE = "PENDING_ACCEPTANCE";
    public static final String AFTER_COMPLETED = "COMPLETED";
    public static final String AFTER_CLOSED = "CLOSED";
    public static final String AFTER_CANCELLED = "CANCELLED";

    // 售后明细处置方式
    public static final String DISPOSITION_RESTOCK = "RESTOCK";
    public static final String DISPOSITION_REPAIR = "REPAIR";
    public static final String DISPOSITION_QUARANTINE = "QUARANTINE";
    public static final String DISPOSITION_SCRAP = "SCRAP";
}