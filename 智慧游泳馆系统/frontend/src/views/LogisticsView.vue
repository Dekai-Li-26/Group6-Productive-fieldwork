<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, RefreshLeft, Search } from '@element-plus/icons-vue'
import {
  completeCleaningTask,
  createCleaningTask,
  deleteCleaningTask,
  listCleaningTasks,
  updateCleaningTask,
} from '../api/logistics'
import { listPools, updatePoolLight } from '../api/pool'

const CLEANING_STATUS_OPTIONS = [
  { value: 'PENDING', label: '待处理' },
  { value: 'DONE', label: '已完成' },
]

const CLEANING_STATUS_META = {
  PENDING: { label: '待处理', type: 'warning' },
  DONE: { label: '已完成', type: 'success' },
}

const pools = ref([])
const poolsLoading = ref(false)
const lightSavingId = ref(null)

const tasks = ref([])
const total = ref(0)
const tasksLoading = ref(false)
const saving = ref(false)
const completingId = ref(null)

const filters = reactive({
  poolId: null,
  status: '',
})

const page = ref(1)
const size = ref(10)

const dialogVisible = ref(false)
const editingId = ref(null)
const form = reactive({
  poolId: null,
  area: '',
  content: '',
  status: 'PENDING',
})

const openLightCount = computed(() => pools.value.filter((pool) => pool.lightOn === 1).length)
const formTitle = computed(() => (editingId.value ? '编辑保洁任务' : '新增保洁任务'))

function cleaningStatusLabel(status) {
  return CLEANING_STATUS_META[status]?.label || status || '—'
}

function cleaningStatusType(status) {
  return CLEANING_STATUS_META[status]?.type || 'info'
}

function taskPoolText(row) {
  if (row.poolNo == null) return '未知泳池'
  return `${row.poolNo} 号池 · ${row.poolName || ''}`
}

async function loadPools() {
  poolsLoading.value = true
  try {
    pools.value = await listPools()
  } catch (e) {
    pools.value = []
    ElMessage.error(e.message || '加载泳池灯源失败')
  } finally {
    poolsLoading.value = false
  }
}

async function loadTasks() {
  tasksLoading.value = true
  try {
    const data = await listCleaningTasks({
      poolId: filters.poolId ?? undefined,
      status: filters.status || undefined,
      page: page.value,
      size: size.value,
    })
    tasks.value = data.records || []
    total.value = data.total || 0
  } catch (e) {
    ElMessage.error(e.message || '加载保洁任务失败')
  } finally {
    tasksLoading.value = false
  }
}

async function refreshAll() {
  await Promise.all([loadPools(), loadTasks()])
}

function search() {
  page.value = 1
  loadTasks()
}

function resetFilters() {
  filters.poolId = null
  filters.status = ''
  page.value = 1
  loadTasks()
}

async function togglePoolLight(pool, checked) {
  if (lightSavingId.value !== null) return
  const next = Boolean(checked)
  const previous = pool.lightOn
  lightSavingId.value = pool.id
  pool.lightOn = next ? 1 : 0
  try {
    const updated = await updatePoolLight(pool.id, next)
    if (updated && updated.lightOn != null) {
      pool.lightOn = updated.lightOn
    }
    ElMessage.success(`${pool.poolNo} 号池灯源已${next ? '开启' : '关闭'}`)
  } catch (e) {
    pool.lightOn = previous
    ElMessage.error(e.message || '切换灯源失败')
  } finally {
    lightSavingId.value = null
  }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    poolId: null,
    area: '',
    content: '',
    status: 'PENDING',
  })
  dialogVisible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    poolId: row.poolId ?? null,
    area: row.area || '',
    content: row.content || '',
    status: row.status || 'PENDING',
  })
  dialogVisible.value = true
}

async function submit() {
  if (form.poolId == null) {
    ElMessage.warning('请选择所属泳池')
    return
  }
  if (!form.area.trim()) {
    ElMessage.warning('请输入保洁区域')
    return
  }
  if (!form.content.trim()) {
    ElMessage.warning('请输入保洁内容')
    return
  }

  saving.value = true
  try {
    const payload = {
      poolId: form.poolId,
      area: form.area.trim(),
      content: form.content.trim(),
      status: editingId.value ? form.status : 'PENDING',
    }
    if (editingId.value) {
      await updateCleaningTask(editingId.value, payload)
      ElMessage.success('保洁任务已更新')
    } else {
      await createCleaningTask(payload)
      ElMessage.success('保洁任务已新增')
    }
    dialogVisible.value = false
    await loadTasks()
  } catch (e) {
    ElMessage.error(e.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function markDone(row) {
  const confirmed = window.confirm(
    `确定将「${taskPoolText(row)} · ${row.area}」的保洁任务标记为已完成吗？`,
  )
  if (!confirmed) return
  completingId.value = row.id
  try {
    await completeCleaningTask(row.id)
    ElMessage.success('保洁任务已完成')
    if (tasks.value.length === 1 && page.value > 1) {
      page.value -= 1
    }
    await loadTasks()
  } catch (e) {
    ElMessage.error(e.message || '标记完成失败')
  } finally {
    completingId.value = null
  }
}

async function removeTask(row) {
  const confirmed = window.confirm(
    `确定删除「${taskPoolText(row)} · ${row.area}」的保洁任务吗？删除后不可恢复。`,
  )
  if (!confirmed) return
  try {
    await deleteCleaningTask(row.id)
    ElMessage.success('保洁任务已删除')
    if (tasks.value.length === 1 && page.value > 1) {
      page.value -= 1
    }
    await loadTasks()
  } catch (e) {
    ElMessage.error(e.message || '删除失败')
  }
}

onMounted(refreshAll)
</script>

<template>
  <div class="page-shell logistics-page">
    <div class="logistics-heading">
      <div>
        <span class="eyebrow">LOGISTICS MANAGEMENT</span>
        <h1 class="page-title">后勤管理</h1>
        <p class="page-subtitle">维护保洁任务，查看并切换五个泳池的灯源状态。</p>
      </div>
      <div class="heading-actions">
        <span class="total-badge">灯源开启 {{ openLightCount }} / {{ pools.length }}</span>
        <el-button :icon="RefreshLeft" @click="refreshAll">刷新状态</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增保洁任务</el-button>
      </div>
    </div>

    <section class="light-section">
      <div class="section-heading">
        <div>
          <h2>泳池灯源</h2>
          <p>灯源仅更新系统内开关状态，不连接真实硬件设备。</p>
        </div>
        <span class="section-chip">5 个泳池</span>
      </div>

      <div v-loading="poolsLoading" class="pool-grid">
        <article
          v-for="pool in pools"
          :key="pool.id"
          class="pool-card"
          :class="{ 'is-on': pool.lightOn === 1 }"
        >
          <div class="pool-card-top">
            <div class="pool-number">{{ pool.poolNo }}</div>
            <span class="light-state">
              <i class="state-dot" />
              {{ pool.lightOn === 1 ? '已开启' : '已关闭' }}
            </span>
          </div>
          <div class="pool-info">
            <h3>{{ pool.poolNo }} 号池</h3>
            <p>{{ pool.name }} · 容量 {{ pool.capacity }} 人</p>
          </div>
          <div class="pool-switch-row">
            <span>灯源开关</span>
            <el-switch
              :model-value="pool.lightOn === 1"
              :loading="lightSavingId === pool.id"
              :disabled="lightSavingId !== null && lightSavingId !== pool.id"
              inline-prompt
              active-text="开"
              inactive-text="关"
              @change="togglePoolLight(pool, $event)"
            />
          </div>
        </article>
        <el-empty v-if="!poolsLoading && pools.length === 0" description="暂无泳池数据" :image-size="72" />
      </div>
    </section>

    <section class="task-section">
      <div class="section-heading task-heading">
        <div>
          <h2>保洁任务</h2>
          <p>按泳池和处理状态筛选，支持新增、编辑、完成和删除。</p>
        </div>
        <span class="total-badge">共 {{ total }} 条任务</span>
      </div>

      <el-card class="filter-card" shadow="never">
        <div class="filter-row">
          <div class="filter-field">
            <span class="field-label">所属泳池</span>
            <el-select v-model="filters.poolId" placeholder="全部泳池" clearable style="width: 190px">
              <el-option
                v-for="pool in pools"
                :key="pool.id"
                :label="`${pool.poolNo} 号池 · ${pool.name}`"
                :value="pool.id"
              />
            </el-select>
          </div>
          <div class="filter-field">
            <span class="field-label">处理状态</span>
            <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 140px">
              <el-option
                v-for="item in CLEANING_STATUS_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </div>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="RefreshLeft" @click="resetFilters">重置</el-button>
        </div>
      </el-card>

      <el-card class="table-card" shadow="never">
        <el-table
          v-loading="tasksLoading"
          :data="tasks"
          empty-text="暂无保洁任务"
          class="task-table"
        >
          <el-table-column prop="id" label="编号" width="72" />
          <el-table-column label="所属泳池" min-width="145">
            <template #default="{ row }">{{ taskPoolText(row) }}</template>
          </el-table-column>
          <el-table-column prop="area" label="保洁区域" min-width="120" show-overflow-tooltip />
          <el-table-column prop="content" label="保洁内容" min-width="230" show-overflow-tooltip />
          <el-table-column label="状态" width="96">
            <template #default="{ row }">
              <el-tag :type="cleaningStatusType(row.status)" effect="light" size="small">
                {{ cleaningStatusLabel(row.status) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createdAt" label="创建时间" width="160">
            <template #default="{ row }">{{ row.createdAt || '—' }}</template>
          </el-table-column>
          <el-table-column prop="completedAt" label="完成时间" width="160">
            <template #default="{ row }">{{ row.completedAt || '—' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="170" fixed="right">
            <template #default="{ row }">
              <el-button
                v-if="row.status === 'PENDING'"
                type="success"
                link
                :loading="completingId === row.id"
                @click="markDone(row)"
              >
                完成
              </el-button>
              <el-button type="primary" link @click="openEdit(row)">编辑</el-button>
              <el-button type="danger" link @click="removeTask(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="pagination-row">
          <el-pagination
            v-model:current-page="page"
            v-model:page-size="size"
            :total="total"
            :page-sizes="[10, 20, 50]"
            layout="total, sizes, prev, pager, next, jumper"
            background
            @current-change="loadTasks"
            @size-change="search"
          />
        </div>
      </el-card>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="formTitle"
      width="520px"
      :close-on-click-modal="false"
    >
      <el-form label-width="92px">
        <el-form-item label="所属泳池" required>
          <el-select v-model="form.poolId" placeholder="请选择泳池" style="width: 100%">
            <el-option
              v-for="pool in pools"
              :key="pool.id"
              :label="`${pool.poolNo} 号池 · ${pool.name}`"
              :value="pool.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="保洁区域" required>
          <el-input
            v-model="form.area"
            maxlength="50"
            show-word-limit
            placeholder="例如：更衣室、池边通道、淋浴区"
          />
        </el-form-item>
        <el-form-item label="保洁内容" required>
          <el-input
            v-model="form.content"
            type="textarea"
            :rows="4"
            maxlength="255"
            show-word-limit
            resize="none"
            placeholder="请输入具体保洁内容和要求"
          />
        </el-form-item>
        <el-form-item v-if="editingId" label="处理状态">
          <el-radio-group v-model="form.status">
            <el-radio-button
              v-for="item in CLEANING_STATUS_OPTIONS"
              :key="item.value"
              :value="item.value"
            >
              {{ item.label }}
            </el-radio-button>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.logistics-page {
  padding-bottom: 10px;
}

.logistics-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
}

.eyebrow {
  color: #7e8c99;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 1.8px;
}

.logistics-heading .page-title {
  margin-top: 5px;
}

.heading-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.total-badge {
  padding: 8px 14px;
  border: 1px solid #d5dee8;
  border-radius: 10px;
  color: #6d7a88;
  font-size: 13px;
  background: rgba(255, 255, 255, 0.78);
  white-space: nowrap;
}

.light-section,
.task-section {
  margin-top: 24px;
}

.section-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
  margin-bottom: 13px;
}

.section-heading h2 {
  margin: 0;
  color: #172a3f;
  font-size: 20px;
}

.section-heading p {
  margin: 4px 0 0;
  color: #7d8a96;
  font-size: 13px;
}

.section-chip {
  padding: 4px 10px;
  border-radius: 999px;
  color: #2b506f;
  font-size: 12px;
  background: #e7eff5;
  white-space: nowrap;
}

.pool-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 12px;
  min-height: 164px;
}

.pool-card {
  display: flex;
  min-width: 0;
  flex-direction: column;
  padding: 16px;
  border: 1px solid #dce2e7;
  border-radius: 14px;
  background: #fff;
  transition: border-color 0.2s, box-shadow 0.2s, transform 0.2s;
}

.pool-card.is-on {
  border-color: #e7d49e;
  background: linear-gradient(180deg, #fffdf6 0%, #ffffff 70%);
  box-shadow: 0 10px 22px rgba(150, 118, 42, 0.09);
}

.pool-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.pool-number {
  display: grid;
  width: 34px;
  height: 34px;
  place-items: center;
  border-radius: 10px;
  color: #1c619a;
  font-size: 16px;
  font-weight: 700;
  background: #e7eff5;
}

.is-on .pool-number {
  color: #8a6515;
  background: #fff0c9;
}

.light-state {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: #808a94;
  font-size: 12px;
  white-space: nowrap;
}

.state-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #a9b2ba;
}

.is-on .light-state {
  color: #8b6818;
}

.is-on .state-dot {
  background: #e2a922;
  box-shadow: 0 0 0 3px rgba(226, 169, 34, 0.16);
}

.pool-info {
  margin-top: 13px;
}

.pool-info h3 {
  margin: 0;
  color: #1b2e43;
  font-size: 16px;
}

.pool-info p {
  margin: 4px 0 0;
  overflow: hidden;
  color: #7e8a96;
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pool-switch-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 15px;
  padding-top: 12px;
  border-top: 1px solid #edf0f3;
  color: #65727f;
  font-size: 12px;
}

.filter-card {
  border-color: #dce2e9;
  border-radius: 12px;
}

.filter-card :deep(.el-card__body) {
  padding: 18px 20px;
}

.filter-row {
  display: flex;
  align-items: flex-end;
  flex-wrap: wrap;
  gap: 14px 18px;
}

.filter-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.field-label {
  color: #7b8895;
  font-size: 12px;
}

.table-card {
  margin-top: 16px;
  border-color: #dce2e9;
  border-radius: 12px;
}

.table-card :deep(.el-card__body) {
  padding: 0;
}

.task-table {
  --el-table-border-color: #edf0f3;
  --el-table-header-bg-color: #f4f7fa;
  --el-table-header-text-color: #425467;
  --el-table-text-color: #314356;
  --el-table-row-hover-bg-color: #f7f9fb;
  font-size: 13px;
}

.task-table :deep(.el-table__header th) {
  font-weight: 600;
}

.pagination-row {
  display: flex;
  justify-content: flex-end;
  padding: 14px 20px;
}

@media (max-width: 1080px) {
  .pool-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
</style>
