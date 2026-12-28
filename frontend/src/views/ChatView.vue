<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ChatDotRound } from '@element-plus/icons-vue'

const messages = ref([])
const input = ref('')
const streaming = ref(false)
const error = ref('')
const models = ref([
  { id: 'glm-5.3-flash', name: 'GLM-5.3 Flash（默认、低价）' },
  { id: 'glm-5.3-flashx', name: 'GLM-5.3 FlashX' },
  { id: 'deepseek-v4.1-flash-1214', name: 'DeepSeek V4.1 Flash 1214' },
  { id: 'deepseek-v4.1-flash-1017', name: 'DeepSeek V4.1 Flash 1017' },
  { id: 'qwen3.7-plus', name: '通义千问 Qwen3.7 Plus' },
  { id: 'qwen3.7-max', name: '通义千问 Qwen3.7 Max' },
  { id: 'qwen3.8-max', name: '通义千问 Qwen3.8 Max' },
  { id: 'qwen4-max', name: '通义千问 Qwen4 Max' },
  { id: 'glm-5.3', name: 'GLM-5.3' },
  { id: 'glm-5.4', name: 'GLM-5.4' },
  { id: 'deepseek-v4-pro', name: 'DeepSeek V4 Pro' },
  { id: 'kimi-k3', name: 'Kimi K3' },
  { id: 'kimi-k3.1-pro', name: 'Kimi K3.1 Pro' },
  { id: 'kimi-k3.1-pro-highspeed', name: 'Kimi K3.1 Pro HighSpeed' },
  { id: 'doubao-seed-2.1-pro', name: '豆包 Seed 2.1 Pro' },
  { id: 'doubao-seed-evolving', name: '豆包 Seed Evolving' },
])
const selectedModel = ref('glm-5.3-flash')

let controller = null

const canSend = computed(() => !streaming.value && input.value.trim().length > 0)
const samples = ['什么是封装？', '用图书借阅举个例子。']

onMounted(async () => {
  try {
    const response = await fetch('/api/chat/models')
    if (!response.ok) {
      return
    }
    const body = await response.json()
    if (Array.isArray(body?.data) && body.data.length) {
      models.value = body.data
      if (!models.value.some((item) => item.id === selectedModel.value)) {
        selectedModel.value = models.value[0].id
      }
    }
  } catch {
    // 获取模型列表失败时保留内置选项
  }
})

function parseSseBlock(block) {
  let event = 'message'
  const dataLines = []
  for (const rawLine of block.split(/\r?\n/)) {
    if (rawLine.startsWith('event:')) {
      event = rawLine.slice(6).trim()
    } else if (rawLine.startsWith('data:')) {
      dataLines.push(rawLine.slice(5).trim())
    }
  }
  let data = null
  if (dataLines.length) {
    try {
      data = JSON.parse(dataLines.join('\n'))
    } catch {
      data = null
    }
  }
  return { event, data }
}

async function send() {
  if (streaming.value) {
    return
  }
  const text = input.value.trim()
  if (!text) {
    return
  }

  error.value = ''
  messages.value.push({ role: 'user', content: text })
  const assistant = reactive({ role: 'assistant', content: '' })
  messages.value.push(assistant)

  streaming.value = true
  controller = new AbortController()

  let finished = false
  let fault = ''

  try {
    const response = await fetch('/api/chat/stream', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ text, model: selectedModel.value }),
      signal: controller.signal,
    })

    if (!response.ok) {
      let message = `请求失败（HTTP ${response.status}）`
      try {
        const body = await response.json()
        if (body?.message) {
          message = body.message
        }
      } catch {
        // 忽略非 JSON 错误正文
      }
      throw new Error(message)
    }
    if (!response.body) {
      throw new Error('浏览器不支持流式读取')
    }

    const reader = response.body.getReader()
    const decoder = new TextDecoder('utf-8')
    let buffer = ''

    while (true) {
      const { value, done } = await reader.read()
      if (done) {
        break
      }
      buffer += decoder.decode(value, { stream: true })
      const blocks = buffer.split(/\r?\n\r?\n/)
      buffer = blocks.pop()
      for (const block of blocks) {
        const { event, data } = parseSseBlock(block)
        if (event === 'delta') {
          assistant.content += data?.content ?? ''
        } else if (event === 'done') {
          finished = true
        } else if (event === 'fault') {
          fault = data?.message || '生成失败'
        }
        if (fault) {
          break
        }
      }
      if (fault) {
        try {
          await reader.cancel()
        } catch {
          // 忽略取消失败
        }
        break
      }
    }

    buffer += decoder.decode()
    const tail = buffer.trim()
    if (tail && !fault) {
      const { event, data } = parseSseBlock(tail)
      if (event === 'delta') {
        assistant.content += data?.content ?? ''
      } else if (event === 'done') {
        finished = true
      } else if (event === 'fault') {
        fault = data?.message || '生成失败'
      }
    }

    if (fault) {
      error.value = fault
    } else if (!finished) {
      error.value = '连接已中断，请重试'
    } else {
      // 正常生成完成后清空输入框；失败时保留输入原文
      input.value = ''
    }
  } catch (e) {
    if (e?.name === 'AbortError') {
      // 用户点击停止生成：保留已显示内容，不写入历史，保留输入原文
    } else {
      error.value = e?.message || '请求失败'
    }
  } finally {
    streaming.value = false
    controller = null
    if (!assistant.content) {
      const index = messages.value.indexOf(assistant)
      if (index !== -1) {
        messages.value.splice(index, 1)
      }
    }
  }
}

function stop() {
  if (controller) {
    controller.abort()
  }
}

async function clearContext() {
  if (streaming.value) {
    return
  }
  try {
    const response = await fetch('/api/chat/clear', { method: 'POST' })
    if (!response.ok) {
      throw new Error(`清空失败（HTTP ${response.status}）`)
    }
    messages.value = []
    input.value = ''
    error.value = ''
  } catch (e) {
    error.value = e?.message || '清空失败'
  }
}

function askSample(sample) {
  if (streaming.value) {
    return
  }
  input.value = sample
  send()
}
</script>

<template>
  <section class="chat-page">
    <div class="chat-card">
      <div class="chat-head">
        <div>
          <h1>流式对话</h1>
          <small>保留最近三轮完整问答。清空后开始新话题。</small>
        </div>
        <div class="chat-actions">
          <label class="model-picker">
            <span>模型</span>
            <select
              v-model="selectedModel"
              :disabled="streaming"
              aria-label="切换模型"
              title="切换模型不会清空当前对话"
            >
              <option v-for="item in models" :key="item.id" :value="item.id">
                {{ item.name }}
              </option>
            </select>
          </label>
          <button type="button" class="clear-btn" :disabled="streaming" @click="clearContext">
            清空上下文
          </button>
        </div>
      </div>

      <div class="chat-body">
        <div v-if="messages.length === 0" class="chat-empty">
          <el-icon :size="46" color="#0d7f74"><ChatDotRound /></el-icon>
          <h2>今天想了解什么？</h2>
          <p class="hint">输入问题，或选择下方的示例开始对话。</p>
        </div>
        <div v-else class="chat-messages">
          <div v-for="(message, index) in messages" :key="index" :class="['chat-msg', message.role]">
            <div class="bubble">
              <span>{{ message.content }}</span>
              <span v-if="streaming && index === messages.length - 1 && message.role === 'assistant'" class="cursor">▍</span>
            </div>
          </div>
        </div>
      </div>

      <div class="chat-foot">
        <div class="chips">
          <button
            v-for="sample in samples"
            :key="sample"
            type="button"
            class="chip"
            :disabled="streaming"
            @click="askSample(sample)"
          >
            {{ sample }}
          </button>
        </div>
        <div class="input-row">
          <textarea
            v-model="input"
            rows="2"
            maxlength="2000"
            placeholder="输入你的问题，例如：什么是封装？"
            :disabled="streaming"
            @keydown.enter.exact.prevent="send"
          ></textarea>
          <button v-if="streaming" type="button" class="stop-btn" @click="stop">停止</button>
          <button v-else type="button" class="send-btn" :disabled="!canSend" @click="send">发送</button>
        </div>
        <p v-if="error" class="bad">{{ error }}</p>
      </div>
    </div>
  </section>
</template>

<style scoped>
.chat-page {
  margin-top: 18px;
}
.chat-card {
  background: white;
  border: 1px solid #d5e0dc;
  border-radius: 16px;
  overflow: hidden;
  box-shadow: 0 8px 28px rgba(17, 62, 60, 0.07);
  display: flex;
  flex-direction: column;
  min-height: 620px;
}
.chat-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 22px 26px 16px;
  border-bottom: 1px solid #e8efed;
}
.chat-head h1 {
  font-size: 24px;
}
.chat-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  justify-content: flex-end;
}
.model-picker {
  display: flex;
  align-items: center;
  gap: 6px;
  color: #486966;
  font-size: 14px;
  white-space: nowrap;
}
.model-picker select {
  max-width: 230px;
  padding: 8px 10px;
  border: 1px solid #c5d6d3;
  border-radius: 8px;
  background: white;
  color: #103937;
  font: inherit;
}
.model-picker select:disabled {
  opacity: .65;
  cursor: default;
}
.clear-btn {
  background: white;
  color: #0f5f56;
  border: 1px solid #c5d6d3;
  padding: 10px 18px;
  border-radius: 10px;
  white-space: nowrap;
}
.clear-btn:hover:not(:disabled) {
  background: #f1f8f6;
}
.chat-body {
  flex: 1;
  padding: 18px 26px;
  display: flex;
  flex-direction: column;
  min-height: 300px;
}
.chat-empty {
  margin: auto;
  text-align: center;
  padding: 30px 0;
}
.chat-empty h2 {
  font-size: 26px;
  margin: 14px 0 8px;
  color: #0b3240;
}
.chat-empty p {
  margin: 0;
}
.chat-messages {
  display: flex;
  flex-direction: column;
  gap: 14px;
  overflow-y: auto;
  max-height: 420px;
  padding: 4px 2px;
}
.chat-msg {
  display: flex;
}
.chat-msg.user {
  justify-content: flex-end;
}
.chat-msg.assistant {
  justify-content: flex-start;
}
.bubble {
  max-width: 82%;
  padding: 12px 16px;
  border-radius: 14px;
  line-height: 1.75;
  white-space: pre-wrap;
  word-break: break-word;
}
.chat-msg.user .bubble {
  background: #0a6a5c;
  color: white;
  border-bottom-right-radius: 4px;
}
.chat-msg.assistant .bubble {
  background: #f1f7f5;
  color: #123936;
  border: 1px solid #deece7;
  border-bottom-left-radius: 4px;
}
.cursor {
  animation: blink 1s infinite;
  margin-left: 2px;
  color: #0d7f74;
}
@keyframes blink {
  50% {
    opacity: 0;
  }
}
.chat-foot {
  padding: 12px 26px 20px;
}
.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 10px;
}
.chip {
  background: white;
  color: #0d7f74;
  border: 1px solid #9fcfc8;
  border-radius: 999px;
  padding: 7px 16px;
  font-size: 14px;
}
.chip:hover:not(:disabled) {
  background: #eef9f6;
}
.input-row {
  display: flex;
  gap: 10px;
  align-items: stretch;
}
.input-row textarea {
  flex: 1;
  min-height: 58px;
  resize: vertical;
  padding: 12px 14px;
  border: 1.5px solid #0a6a5c;
  border-radius: 10px;
  font: inherit;
  color: inherit;
  background: white;
}
.input-row textarea:disabled {
  background: #f5f9f8;
}
.input-row .send-btn,
.input-row .stop-btn {
  min-width: 92px;
  border-radius: 10px;
  font-size: 16px;
  padding: 8px 18px;
}
.input-row .send-btn {
  background: #076b5c;
  align-self: center;
  height: 48px;
}
.input-row .stop-btn {
  background: #b23a2a;
  align-self: center;
  height: 48px;
}
@media (max-width: 700px) {
  .chat-head {
    flex-wrap: wrap;
    padding: 16px;
  }
  .chat-body,
  .chat-foot {
    padding: 14px 16px;
  }
  .bubble {
    max-width: 92%;
  }
}
</style>
