<script setup>
import { computed, onMounted, ref } from 'vue'
import http, { errorMessage } from '../api/http'

const todos = ref([])
const newTitle = ref('')
const statusFilter = ref('all')
const error = ref('')
const loading = ref(false)
const adding = ref(false)
const busyId = ref(null)

const total = computed(() => todos.value.length)
const doneCount = computed(() => todos.value.filter((item) => item.done).length)
const filteredTodos = computed(() => {
  if (statusFilter.value === 'done') {
    return todos.value.filter((item) => item.done)
  }
  if (statusFilter.value === 'active') {
    return todos.value.filter((item) => !item.done)
  }
  return todos.value
})

async function load() {
  loading.value = true
  try {
    const { data } = await http.get('/api/todos')
    todos.value = data
    error.value = ''
  } catch (e) {
    error.value = errorMessage(e, '加载待办失败')
  } finally {
    loading.value = false
  }
}

async function add() {
  const title = newTitle.value.trim()
  if (!title) {
    error.value = '请输入待办事项'
    return
  }
  if (title.length > 80) {
    error.value = '标题最多 80 个字符'
    return
  }
  adding.value = true
  try {
    await http.post('/api/todos', { title })
    newTitle.value = ''
    error.value = ''
    await load()
  } catch (e) {
    error.value = errorMessage(e, '新增失败')
  } finally {
    adding.value = false
  }
}

async function toggle(item) {
  const nextDone = !item.done
  busyId.value = item.id
  try {
    // PUT 请求正文必须包含 title 和布尔值 done
    await http.put(`/api/todos/${item.id}`, {
      title: item.title,
      done: nextDone,
    })
    item.done = nextDone
    error.value = ''
  } catch (e) {
    error.value = errorMessage(e, '更新失败')
    await load()
  } finally {
    busyId.value = null
  }
}

async function remove(item) {
  busyId.value = item.id
  try {
    await http.delete(`/api/todos/${item.id}`)
    error.value = ''
    await load()
  } catch (e) {
    error.value = errorMessage(e, '删除失败')
    await load()
  } finally {
    busyId.value = null
  }
}

onMounted(load)
</script>

<template>
  <section class="todo-page">
    <div class="line">
      <h1>我的待办</h1>
      <div class="line-tools">
        <small>已完成 {{ doneCount }} / {{ total }}</small>
        <select v-model="statusFilter" class="filter-select" aria-label="按完成状态筛选">
          <option value="all">全部</option>
          <option value="active">未完成</option>
          <option value="done">已完成</option>
        </select>
      </div>
    </div>

    <form @submit.prevent="add">
      <input
        v-model="newTitle"
        type="text"
        maxlength="80"
        placeholder="输入新的待办事项"
        :disabled="adding"
        aria-label="新的待办事项"
      />
      <button type="submit" :disabled="adding || !newTitle.trim()">
        {{ adding ? '添加中…' : '添加' }}
      </button>
    </form>

    <p v-if="error" class="bad">{{ error }}</p>

    <ul v-if="filteredTodos.length">
      <li v-for="item in filteredTodos" :key="item.id">
        <input
          type="checkbox"
          :checked="item.done"
          :disabled="busyId === item.id"
          :aria-label="`标记 ${item.title}`"
          @change="toggle(item)"
        />
        <span :class="{ done: item.done }">{{ item.title }}</span>
        <button
          type="button"
          class="text"
          :disabled="busyId === item.id"
          @click="remove(item)"
        >
          删除
        </button>
      </li>
    </ul>
    <p v-else-if="!loading" class="hint empty-tip">
      {{ statusFilter === 'all' ? '暂无待办事项' : '没有符合条件的待办事项' }}
    </p>

    <p class="hint">数据保存在本次后端进程中，重启服务后重置。</p>
  </section>
</template>

<style scoped>
.todo-page {
  margin-top: 0;
}
.line-tools {
  display: flex;
  align-items: center;
  gap: 12px;
}
.filter-select {
  padding: 6px 10px;
  border-radius: 8px;
  border: 1px solid #c5d6d3;
  background: white;
  color: #103937;
  font: inherit;
  font-size: 15px;
}
.empty-tip {
  margin-top: 16px;
}
</style>
