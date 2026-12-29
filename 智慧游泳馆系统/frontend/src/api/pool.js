import http from './http'

export function listPools() {
  return http.get('/api/pools')
}

export function getAllAvailability(date, slot) {
  return http.get('/api/pools/availability', {
    params: { date, slot },
  })
}
