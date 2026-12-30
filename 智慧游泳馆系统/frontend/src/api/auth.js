import http from './http'

export function login(payload) {
  return http.post('/api/auth/login', payload)
}

export function register(payload) {
  return http.post('/api/auth/register', payload)
}

export function logout() {
  return http.post('/api/auth/logout')
}

export function getMe() {
  return http.get('/api/auth/me')
}
