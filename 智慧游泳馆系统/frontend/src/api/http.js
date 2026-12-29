import axios from 'axios'

const http = axios.create({
  timeout: 15000,
  withCredentials: true,
})

http.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 200) {
        return body.data
      }
      const error = new Error(body.message || '请求失败')
      error.code = body.code
      return Promise.reject(error)
    }
    return body
  },
  (error) => {
    const body = error.response?.data
    const message =
      body?.message ||
      (error.code === 'ECONNABORTED'
        ? '请求超时，请稍后重试'
        : error.message || '请求失败')
    const wrapped = new Error(message)
    wrapped.status = error.response?.status
    wrapped.code = body?.code
    return Promise.reject(wrapped)
  },
)

export default http
