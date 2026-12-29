import http from './http'

/**
 * 读取 POST /api/chat/stream 的 SSE 事件流。
 * 事件：delta {text} / tool {name, params, result} / confirm {confirmId, type, title, summary, details}
 *      / done {ok} / fault {message, retryable}
 * 用 Fetch 读取响应流，按空行分隔事件；signal 用于“停止生成”（abort 时连接关闭，
 * 后端不会把这轮写入历史）。
 */
export async function streamChat(text, handlers, signal) {
  const res = await fetch('/api/chat/stream', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    credentials: 'same-origin',
    body: JSON.stringify({ text }),
    signal,
  })
  if (!res.ok) {
    let message = `请求失败（${res.status}）`
    try {
      const body = await res.json()
      message = body?.message || message
    } catch {
      // 非 JSON 响应
    }
    throw new Error(message)
  }
  if (!res.body) {
    throw new Error('浏览器不支持流式读取')
  }

  const reader = res.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''

  const dispatch = (block) => {
    let event = 'message'
    const dataLines = []
    for (const line of block.split(/\r?\n/)) {
      if (line.startsWith('event:')) {
        event = line.slice(6).trim()
      } else if (line.startsWith('data:')) {
        dataLines.push(line.slice(5).trimStart())
      }
    }
    if (!dataLines.length) {
      return
    }
    const raw = dataLines.join('\n')
    let data = raw
    try {
      data = JSON.parse(raw)
    } catch {
      // 保留原始文本
    }
    handlers.onEvent?.(event, data)
  }

  try {
    while (true) {
      const { done, value } = await reader.read()
      if (done) {
        break
      }
      buffer += decoder.decode(value, { stream: true })
      const frames = buffer.split(/\r?\n\r?\n/)
      buffer = frames.pop()
      for (const frame of frames) {
        if (frame.trim()) {
          dispatch(frame)
        }
      }
    }
    if (buffer.trim()) {
      dispatch(buffer)
    }
  } finally {
    reader.releaseLock?.()
  }
}

export function clearChat() {
  return http.post('/api/chat/clear')
}

export function confirmAction(confirmId) {
  return http.post('/api/chat/confirm', { confirmId })
}

export function getChatHistory() {
  return http.get('/api/chat/history')
}

export function getMe() {
  return http.get('/api/auth/me')
}
