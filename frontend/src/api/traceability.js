import request from '@/utils/request'

export function getMaterialTrace(batchNo) {
  return request.get(`/traceability/material-batches/${encodeURIComponent(batchNo)}`)
}

export function getFinishedTrace(batchNo) {
  return request.get(`/traceability/finished-batches/${encodeURIComponent(batchNo)}`)
}

export function getOrderTrace(orderNo) {
  return request.get(`/traceability/orders/${encodeURIComponent(orderNo)}`)
}

export function getShipmentTrace(shipmentNo) {
  return request.get(`/traceability/shipments/${encodeURIComponent(shipmentNo)}`)
}

export function getAfterSalesTrace(recordNo) {
  return request.get(`/traceability/after-sales/${encodeURIComponent(recordNo)}`)
}