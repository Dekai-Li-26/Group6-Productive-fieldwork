import http from './http'

export function listStaff(params) {
  return http.get('/api/staff', { params })
}

export function createStaff(payload) {
  return http.post('/api/staff', payload)
}

export function updateStaff(id, payload) {
  return http.put(`/api/staff/${id}`, payload)
}

export function deleteStaff(id) {
  return http.delete(`/api/staff/${id}`)
}
