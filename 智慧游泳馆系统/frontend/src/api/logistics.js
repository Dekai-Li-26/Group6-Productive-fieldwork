import http from './http'

export function listCleaningTasks(params) {
  return http.get('/api/cleaning-tasks', { params })
}

export function listPendingCleaningTasks(params) {
  return http.get('/api/cleaning-tasks/pending', { params })
}

export function createCleaningTask(payload) {
  return http.post('/api/cleaning-tasks', payload)
}

export function updateCleaningTask(id, payload) {
  return http.put(`/api/cleaning-tasks/${id}`, payload)
}

export function completeCleaningTask(id) {
  return http.put(`/api/cleaning-tasks/${id}/complete`)
}

export function deleteCleaningTask(id) {
  return http.delete(`/api/cleaning-tasks/${id}`)
}
