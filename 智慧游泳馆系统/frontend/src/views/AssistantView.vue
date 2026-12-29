<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Delete, Promotion, RefreshRight, VideoPause } from '@element-plus/icons-vue'
import { useUserStore } from '../stores/user'
import { SLOT_OPTIONS } from '../constants'
import { clearChat, confirmAction, getChatHistory, streamChat } from '../api/chat'

const store = useUserStore()
const user = computed(() => store.state.user)

const SUGGESTIONS = [
  '明天下午 2 号池还有位置吗？',
  '我预约了哪些？',
  '帮我预约明天下午 2 号池。',
  '取消我明天的预约。',
  '今天有哪些救生员在岗？',
  '游泳前要注意什么？',
]

const messages = ref([]) // {role:'user'|'assistant', content, tools:[], confirms:[], streaming, stopped, error}
const input = ref('')
const busy = ref(false)
const error = ref('')
const listRef = ref(null)
const inputRef = ref(null)
let controller = null

const MAX_LENGTH = 600
const canSend = computed(() => !busy.value && input.value.trim().length > 0)
const charCount = computed(() => input.value.length)

async function scrollToBottom() {
  await nextTick()
  const el = listRef.value
  if (el) {
    el.scrollTop = el.scrollHeight
  }
}

function toolLabel(name) {
  return (
    {
      check_availability: '查询余量',
      list_my_bookings: '查询我的预约',
      create_booking: '发起预约（待确认）',
      cancel_booking: '取消预约（待确认）',
      list_on_duty_staff: '查询在岗人员',
      list_pending_cleaning_tasks: '查询保洁任务',
    }[name] || name
  )
}

function slotLabel(slot) {
  return SLOT_OPTIONS.find((item) => item.value === slot)?.label || slot
}

function toolSummary(tool) {
  try {
    const result = JSON.parse(tool.result || '{}')
    if (tool.name === 'check_availability' && result.ok && Array.isArray(result.pools)) {
      return result.pools
        .map((p) => `${p.poolNo}号池 ${p.name} 剩余 ${p.remaining}/${p.capacity}${p.bookable ? '' : '（时段已开始）'}`)
        .join('；')
    }
    if (tool.name === 'list_my_bookings' && result.ok) {
      if (!result.bookings?.length) return '暂无预约记录'
      return result.bookings
        .map((b) => `#${b.id} ${b.poolName} ${b.bookingDate} ${b.slot}（${b.status === 'BOOKED' ? '已预约' : '已取消'}）`)
        .join('；')
    }
    if (result.message) return result.message
  } catch {
    // 忽略解析错误
  }
  return ''
}

function statusText() {
  if (!user.value) return ''
  return `${user.value.realName || user.value.username}（${user.value.role === 'ADMIN' ? '管理员' : '普通用户'}）`
}

async function loadHistory() {
  try {
    const history = await getChatHistory()
    messages.value = (history || []).map((m) => ({
      role: m.role,
      content: m.content,
      tools: [],
      confirms: [],
      streaming: false,
      stopped: false,
      error: '',
    }))
    if (messages.value.length) {
      await scrollToBottom()
    }
  } catch {
    // 历史加载失败不影响新对话
  }
}

async function send(text) {
  const question = (typeof text === 'string' ? text : input.value).trim()
  if (!question || busy.value) return
  if (question.length > MAX_LENGTH) {
    ElMessage.warning(`问题最多 ${MAX_LENGTH} 个字符`)
    return
  }
  input.value = ''
  error.value = ''
  busy.value = true
  const userMsg = { role: 'user', content: question, tools: [], confirms: [], streaming: false, stopped: false, error: '' }
  const assistant = {
    role: 'assistant',
    content: '',
    tools: [],
    confirms: [],
    streaming: true,
    stopped: false,
    error: '',
  }
  messages.value.push(userMsg, assistant)
  await scrollToBottom()

  controller = new AbortController()
  let finished = false
  try {
    await streamChat(
      question,
      {
        onEvent(event, data) {
          if (event === 'delta') {
            assistant.content += data?.text ?? ''
            scrollToBottom()
          } else if (event === 'tool') {
            assistant.tools.push({ ...data, expanded: false })
            scrollToBottom()
          } else if (event === 'confirm') {
            assistant.confirms.push({
              ...data,
              state: 'pending', // pending | running | done | failed | cancelled
              resultMessage: '',
            })
            scrollToBottom()
          } else if (event === 'fault') {
            assistant.error = data?.message || '助手暂时无法回答'
          } else if (event === 'done') {
            finished = true
          }
        },
      },
      controller.signal,
    )
    if (!finished && !assistant.error) {
      // 流意外结束（例如会话过期）：提示
      assistant.error = '回答没有正常结束，请重试'
    }
  } catch (e) {
    if (e.name === 'AbortError') {
      assistant.stopped = true
    } else {
      assistant.error = e.message || '请求失败，请稍后重试'
    }
  } finally {
    assistant.streaming = false
    busy.value = false
    controller = null
    if (!assistant.content && !assistant.error && !assistant.stopped) {
      assistant.error = '没有收到回答内容，请稍后重试'
    }
    scrollToBottom()
    inputRef.value?.focus()
  }
}

function stop() {
  if (controller) {
    controller.abort()
  }
}

async function clearContext() {
  if (busy.value) return
  try {
    await clearChat()
    messages.value = []
    error.value = ''
    ElMessage.success('已清空本次会话的上下文')
  } catch (e) {
    error.value = e.message || '清空上下文失败'
  }
}

async function confirm(card) {
  if (card.state !== 'pending') return
  card.state = 'running'
  try {
    const result = await confirmAction(card.confirmId)
    card.state = 'done'
    const slot = slotLabel(result.slot)
    card.resultMessage = card.type === 'CANCEL_BOOKING'
      ? `已取消：${result.poolName} ${result.bookingDate} ${slot}`
      : `预约成功：${result.poolName} ${result.bookingDate} ${slot}`
    ElMessage.success(card.resultMessage)
  } catch (e) {
    card.state = 'failed'
    card.resultMessage = e.message || '执行失败'
    ElMessage.error(card.resultMessage)
  }
}

function cancelCard(card) {
  if (card.state === 'pending') {
    card.state = 'cancelled'
    card.resultMessage = '已忽略，本次操作未执行'
  }
}

function confirmTag(card) {
  if (card.state === 'pending') return '待确认'
  if (card.state === 'running') return '执行中'
  if (card.state === 'done') return '已执行'
  if (card.state === 'cancelled') return '已忽略'
  return '执行失败'
}

function useSuggestion(text) {
  if (busy.value) return
  send(text)
}

onMounted(async () => {
  await store.ensureLoaded()
  await loadHistory()
})

onBeforeUnmount(() => {
  if (controller) {
    controller.abort()
  }
})
</script>

<template>
  <div class="page-shell assistant-page">
    <div class="assistant-heading">
      <div>
        <span class="eyebrow">AI ASSISTANT</span>
        <h1 class="page-title">AI 助手</h1>
        <p class="page-subtitle">
          可以正常聊天，也可以查询泳池余量和我的预约；预约、取消会先生成待确认卡片，确认后才由后端执行。
        </p>
      </div>
      <el-button :icon="Delete" :disabled="busy || messages.length === 0" @click="clearContext">
        清空上下文
      </el-button>
    </div>

    <div class="assistant-body">
      <section class="chat-card pale-card">
        <div class="chat-top">
          <div class="chat-identity">
            <div class="avatar">{{ (user?.realName || user?.username || '?').slice(0, 1) }}</div>
            <div>
              <div class="identity-name">当前登录：{{ statusText() }}</div>
              <div class="identity-note">回答由模型生成，业务数据来自后端工具；写操作需你点击确认后由后端校验并执行。</div>
            </div>
          </div>
        </div>

        <div ref="listRef" class="chat-list" aria-live="polite">
          <div v-if="messages.length === 0" class="chat-empty">
            <div class="empty-title">你好，我是智慧游泳馆的 AI 助手</div>
            <div class="empty-note">可以问我余量、我的预约、在岗人员，也可以让我帮你预约或取消预约（会先提示确认）。</div>
            <div class="chips">
              <button
                v-for="item in SUGGESTIONS"
                :key="item"
                type="button"
                class="chip"
                :disabled="busy"
                @click="useSuggestion(item)"
              >
                {{ item }}
              </button>
            </div>
          </div>

          <div v-for="(m, idx) in messages" :key="idx" class="message-row" :class="m.role">
            <div v-if="m.role === 'assistant'" class="msg-avatar">AI</div>
            <div class="bubble" :class="{ 'is-user': m.role === 'user' }">
              <template v-if="m.role === 'assistant'">
                <div class="bubble-text">
                  {{ m.content }}<span v-if="m.streaming" class="cursor">▍</span>
                </div>

                <el-alert
                  v-if="m.error"
                  :title="m.error"
                  type="error"
                  show-icon
                  :closable="false"
                  class="bubble-alert"
                />
                <div v-if="m.stopped" class="stopped-note">已停止生成，本轮内容未保存到上下文。</div>

                <div v-for="(t, ti) in m.tools" :key="ti" class="tool-box">
                  <button type="button" class="tool-toggle" @click="t.expanded = !t.expanded">
                    <span class="tool-dot"></span>
                    工具调用：{{ toolLabel(t.name) }}
                    <span class="tool-more">{{ t.expanded ? '收起' : '查看详情' }}</span>
                  </button>
                  <div v-if="toolSummary(t)" class="tool-summary">{{ toolSummary(t) }}</div>
                  <div v-if="t.expanded" class="tool-detail">
                    <div class="detail-line"><b>工具</b><code>{{ t.name }}</code></div>
                    <div class="detail-line"><b>参数</b><code>{{ t.params }}</code></div>
                    <div class="detail-line"><b>结果</b><code>{{ t.result }}</code></div>
                  </div>
                </div>

                <div
                  v-for="c in m.confirms"
                  :key="c.confirmId"
                  class="confirm-card"
                  :class="c.state"
                >
                  <div class="confirm-head">
                    <span class="confirm-tag">{{ confirmTag(c) }}</span>
                    <span class="confirm-title">{{ c.title }}</span>
                  </div>
                  <div class="confirm-summary">{{ c.summary }}</div>
                  <div class="confirm-details">
                    <div v-for="(d, di) in c.details" :key="di" class="confirm-detail">
                      <span>{{ d.label }}</span><b>{{ d.value }}</b>
                    </div>
                  </div>
                  <div v-if="c.state === 'pending' || c.state === 'running'" class="confirm-actions">
                    <el-button
                      type="primary"
                      :loading="c.state === 'running'"
                      @click="confirm(c)"
                    >
                      确认执行
                    </el-button>
                    <el-button :disabled="c.state === 'running'" @click="cancelCard(c)">取消</el-button>
                  </div>
                  <div v-else class="confirm-result" :class="c.state">
                    <el-icon v-if="c.state === 'done'"><RefreshRight /></el-icon>
                    {{ c.resultMessage }}
                  </div>
                </div>
              </template>
              <template v-else>
                <div class="bubble-text">{{ m.content }}</div>
              </template>
            </div>
          </div>

          <div v-if="busy && messages[messages.length - 1]?.streaming && !messages[messages.length - 1]?.content && !messages[messages.length - 1]?.tools?.length" class="thinking">
            <span class="thinking-dot"></span><span class="thinking-dot"></span><span class="thinking-dot"></span>
            正在思考…
          </div>
        </div>

        <p v-if="error" class="chat-error">{{ error }}</p>

        <form class="chat-input" @submit.prevent="send()">
          <el-input
            ref="inputRef"
            v-model="input"
            type="textarea"
            :rows="2"
            resize="none"
            :maxlength="MAX_LENGTH"
            placeholder="输入你的问题，例如：明天下午 2 号池还有位置吗？（Enter 发送，Shift+Enter 换行）"
            :disabled="busy"
            @keydown.enter.exact.prevent="send()"
          />
          <div class="chat-input-bar">
            <span class="char-count">{{ charCount }} / {{ MAX_LENGTH }}</span>
            <el-button
              v-if="busy"
              type="warning"
              :icon="VideoPause"
              @click="stop"
            >
              停止生成
            </el-button>
            <el-button v-else type="primary" :icon="Promotion" :disabled="!canSend" @click="send()">
              发送
            </el-button>
          </div>
        </form>
      </section>

      <aside class="side">
        <div class="side-card pale-card">
          <h3>快捷提问</h3>
          <button
            v-for="item in SUGGESTIONS"
            :key="item"
            type="button"
            class="side-question"
            :disabled="busy"
            @click="useSuggestion(item)"
          >
            {{ item }}
          </button>
        </div>
        <div class="side-card pale-card">
          <h3>AI 能做什么</h3>
          <ul class="side-list">
            <li><b>普通聊天</b>：游泳常识、热身建议等一般问题。</li>
            <li><b>查询余量</b>：某泳池某日期某时段的剩余名额。</li>
            <li><b>我的预约</b>：当前登录用户自己的预约记录。</li>
            <li><b>预约 / 取消预约</b>：先生成确认卡片，点击“确认执行”后后端重新校验并办理。</li>
            <li v-if="user?.role === 'ADMIN'"><b>管理员</b>：还可以查询在岗人员和待处理保洁任务。</li>
          </ul>
        </div>
        <div class="side-card pale-card side-tip">
          <h3>安全说明</h3>
          <p>AI 只调用后端业务方法，不直接修改数据库；身份和权限来自登录会话；未确认的操作不会提交。</p>
        </div>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.assistant-page {
  padding-bottom: 10px;
}

.assistant-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
}

.eyebrow {
  color: #7e9993;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 1.8px;
}

.assistant-heading .page-title {
  margin-top: 5px;
}

.assistant-body {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 280px;
  gap: 18px;
  margin-top: 18px;
  align-items: start;
}

.chat-card {
  display: flex;
  flex-direction: column;
  min-height: 640px;
  overflow: hidden;
}

.chat-top {
  padding: 14px 18px;
  border-bottom: 1px solid #e7f0ee;
  background: #f8fbfa;
}

.chat-identity {
  display: flex;
  align-items: center;
  gap: 12px;
}

.avatar {
  display: grid;
  width: 38px;
  height: 38px;
  place-items: center;
  border-radius: 11px;
  color: #fff;
  font-weight: 700;
  background: linear-gradient(135deg, #1c7467, #0d4a43);
}

.identity-name {
  color: #1b433e;
  font-size: 14px;
  font-weight: 600;
}

.identity-note {
  margin-top: 3px;
  color: #7f9893;
  font-size: 12px;
  line-height: 1.6;
}

.chat-list {
  flex: 1;
  height: 440px;
  padding: 18px 20px;
  overflow-y: auto;
}

.chat-empty {
  padding: 28px 10px;
  text-align: center;
}

.empty-title {
  color: #1b433e;
  font-size: 18px;
  font-weight: 700;
}

.empty-note {
  margin: 8px auto 16px;
  max-width: 520px;
  color: #7a938e;
  font-size: 13px;
  line-height: 1.7;
}

.chips {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
}

.chip {
  padding: 6px 12px;
  border: 1px solid #cfe2de;
  border-radius: 999px;
  color: #28695e;
  font-size: 12px;
  background: #f3faf8;
  cursor: pointer;
}

.chip:hover:not(:disabled) {
  border-color: #79bfb1;
  background: #e9f6f3;
}

.chip:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.message-row {
  display: flex;
  gap: 10px;
  margin-bottom: 14px;
}

.message-row.user {
  justify-content: flex-end;
}

.msg-avatar {
  display: grid;
  width: 30px;
  height: 30px;
  flex: none;
  place-items: center;
  border-radius: 50%;
  color: #0f5a50;
  font-size: 12px;
  font-weight: 700;
  background: #dcf3ed;
}

.bubble {
  max-width: 82%;
  padding: 11px 14px;
  border: 1px solid #e0ece9;
  border-radius: 4px 14px 14px 14px;
  background: #fff;
}

.bubble.is-user {
  border: 0;
  border-radius: 14px 4px 14px 14px;
  color: #fff;
  background: #126d5f;
}

.bubble-text {
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 14px;
  line-height: 1.75;
}

.cursor {
  color: #0d6b5d;
  animation: blink 1s step-end infinite;
}

@keyframes blink {
  50% {
    opacity: 0;
  }
}

.bubble-alert {
  margin-top: 8px;
}

.stopped-note {
  margin-top: 8px;
  color: #a1741f;
  font-size: 12px;
}

.tool-box {
  margin-top: 10px;
  padding: 8px 10px;
  border-left: 3px solid #2a8c7d;
  border-radius: 0 8px 8px 0;
  background: #f4faf8;
}

.tool-toggle {
  display: flex;
  align-items: center;
  gap: 6px;
  width: 100%;
  padding: 0;
  border: 0;
  color: #1c5f55;
  font-size: 12px;
  font-weight: 600;
  text-align: left;
  background: none;
  cursor: pointer;
}

.tool-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #2a8c7d;
}

.tool-more {
  margin-left: auto;
  color: #7d9893;
  font-weight: 400;
}

.tool-summary {
  margin-top: 5px;
  color: #4d6d68;
  font-size: 12px;
  line-height: 1.65;
  word-break: break-word;
}

.tool-detail {
  margin-top: 6px;
  padding-top: 6px;
  border-top: 1px dashed #cfe2de;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.detail-line {
  display: flex;
  gap: 6px;
  font-size: 12px;
  color: #5d7a75;
}

.detail-line b {
  flex: none;
  color: #365c56;
}

.detail-line code {
  word-break: break-all;
  white-space: pre-wrap;
  font-family: Consolas, "Microsoft YaHei", monospace;
  font-size: 11px;
}

.confirm-card {
  margin-top: 10px;
  padding: 12px 14px;
  border: 1px solid #e3cd9a;
  border-radius: 10px;
  background: #fffbf0;
}

.confirm-card.done {
  border-color: #b7dccf;
  background: #f3fbf8;
}

.confirm-card.failed {
  border-color: #e7b7b0;
  background: #fff6f4;
}

.confirm-card.cancelled {
  border-color: #d7e0de;
  background: #f7f9f9;
}

.confirm-head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.confirm-tag {
  padding: 2px 8px;
  border-radius: 999px;
  color: #865f10;
  font-size: 11px;
  font-weight: 700;
  background: #f6e3b8;
}

.confirm-title {
  color: #533f12;
  font-size: 14px;
  font-weight: 700;
}

.confirm-summary {
  margin-top: 7px;
  color: #5c4a1f;
  font-size: 13px;
  line-height: 1.6;
}

.confirm-details {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 5px 14px;
  margin-top: 8px;
}

.confirm-detail {
  display: flex;
  gap: 6px;
  font-size: 12px;
  color: #756132;
}

.confirm-detail b {
  color: #463614;
}

.confirm-actions {
  display: flex;
  gap: 8px;
  margin-top: 10px;
}

.confirm-result {
  display: flex;
  align-items: center;
  gap: 5px;
  margin-top: 9px;
  font-size: 12px;
  font-weight: 600;
}

.confirm-result.done {
  color: #1c6f5f;
}

.confirm-result.failed {
  color: #a3392a;
}

.confirm-result.cancelled {
  color: #7d918d;
}

.thinking {
  display: flex;
  align-items: center;
  gap: 4px;
  margin: 4px 0 10px 40px;
  color: #7c9590;
  font-size: 12px;
}

.thinking-dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #7c9590;
  animation: bounce 1s infinite ease-in-out;
}

.thinking-dot:nth-child(2) {
  animation-delay: 0.15s;
}

.thinking-dot:nth-child(3) {
  animation-delay: 0.3s;
}

@keyframes bounce {
  0%,
  100% {
    transform: translateY(0);
    opacity: 0.5;
  }
  50% {
    transform: translateY(-3px);
    opacity: 1;
  }
}

.chat-error {
  margin: 0;
  padding: 8px 18px;
  color: #a3392a;
  font-size: 12px;
  background: #fff4f2;
}

.chat-input {
  padding: 12px 16px 14px;
  border-top: 1px solid #e7f0ee;
  background: #fbfdfd;
}

.chat-input-bar {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 8px;
}

.char-count {
  margin-right: auto;
  color: #9aa9a6;
  font-size: 12px;
}

.side {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.side-card {
  padding: 16px 16px 14px;
}

.side-card h3 {
  margin: 0 0 10px;
  color: #1b433e;
  font-size: 15px;
}

.side-question {
  display: block;
  width: 100%;
  margin-bottom: 7px;
  padding: 8px 10px;
  border: 1px solid #e0ece9;
  border-radius: 9px;
  color: #2f655d;
  font-size: 12px;
  line-height: 1.5;
  text-align: left;
  background: #f8fbfa;
  cursor: pointer;
}

.side-question:hover:not(:disabled) {
  border-color: #9acfc2;
  background: #eef8f5;
}

.side-question:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.side-list {
  margin: 0;
  padding-left: 16px;
  color: #56716d;
  font-size: 12px;
  line-height: 1.85;
}

.side-list b {
  color: #2f5a54;
}

.side-tip p {
  margin: 0;
  color: #6f8a85;
  font-size: 12px;
  line-height: 1.75;
}

@media (max-width: 1280px) {
  .assistant-body {
    grid-template-columns: 1fr;
  }

  .side {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
