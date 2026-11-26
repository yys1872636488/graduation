import request from '@/utils/request'

export function getOverview() {
  return request.get('/statistics/overview')
}

export function getQuality(params) {
  return request.get('/statistics/quality', { params })
}

export function getDashboardTodos() {
  return request.get('/statistics/todos')
}