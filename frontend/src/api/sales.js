import request from '@/utils/request'

export function listSalesOrders(params) {
  return request.get('/sales-orders', { params })
}

export function getSalesOrder(id) {
  return request.get(`/sales-orders/${id}`)
}

export function createSalesOrder(data) {
  return request.post('/sales-orders', data)
}

export function updateSalesOrder(id, data) {
  return request.put(`/sales-orders/${id}`, data)
}

export function cancelSalesOrder(id, reason) {
  return request.post(`/sales-orders/${id}/cancel`, { reason })
}

export function completeSalesOrder(id) {
  return request.post(`/sales-orders/${id}/complete`)
}

export function createShipment(orderId, data) {
  return request.post(`/sales-orders/${orderId}/shipments`, data)
}

export function cancelShipment(id, reason) {
  return request.post(`/shipments/${id}/cancel`, { reason })
}

export function listShipments(params) {
  return request.get('/shipments', { params })
}

export function listAfterSales(params) {
  return request.get('/after-sales', { params })
}

export function createAfterSales(data) {
  return request.post('/after-sales', data)
}

export function cancelAfterSales(id, reason) {
  return request.post(`/after-sales/${id}/cancel`, { reason })
}

export function processAfterSales(id, data) {
  return request.post(`/after-sales/${id}/process`, data)
}