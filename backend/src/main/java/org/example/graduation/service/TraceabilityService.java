package org.example.graduation.service;

import java.util.Map;

public interface TraceabilityService {

    Map<String, Object> traceMaterialBatch(String batchNo);

    Map<String, Object> traceFinishedBatch(String batchNo);

    Map<String, Object> traceSalesOrder(String orderNo);

    Map<String, Object> traceShipment(String shipmentNo);

    Map<String, Object> traceAfterSales(String recordNo);
}