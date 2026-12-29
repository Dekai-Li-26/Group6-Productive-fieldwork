import http from './http'

export function getMyBookings() {
  return http.get('/api/bookings/my')
}

export function getAllBookings() {
  return http.get('/api/bookings')
}

export function createBooking(payload) {
  return http.post('/api/bookings', payload)
}

export function cancelBooking(id) {
  return http.put(`/api/bookings/${id}/cancel`)
}
