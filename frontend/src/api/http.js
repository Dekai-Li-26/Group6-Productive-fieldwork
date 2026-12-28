import axios from 'axios'

const http = axios.create({
  timeout: 15000,
})

export function errorMessage(error, fallback = '请求失败') {
  if (error?.response?.data?.message) {
    return error.response.data.message
  }
  if (error?.code === 'ECONNABORTED') {
    return '请求超时，请稍后重试'
  }
  return error?.message || fallback
}

export default http
