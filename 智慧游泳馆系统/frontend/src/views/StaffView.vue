<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, RefreshLeft, Search } from '@element-plus/icons-vue'
import { listPools } from '../api/pool'
import { createStaff, deleteStaff, listStaff, updateStaff } from '../api/staff'

const STAFF_TYPE_OPTIONS = [
  { value: 'COACH', label: '教练' },
  { value: 'LIFEGUARD', label: '救生员' },
]

const CERT_STATUS_MAP = {
  VALID: { label: '有效', type: 'success' },
  EXPIRING_SOON: { label: '即将到期', type: 'warning' },
  EXPIRED: { label: '已过期', type: 'danger' },
  NONE: { label: '无证书', type: 'info' },
}

const pools = ref([])
const records = ref([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)

const filters = reactive({
  keyword: '',
  staffType: '',
  onDuty: null,
  poolId: null,
})

const page = ref(1)
const size = ref(10)

const dialogVisible = ref(false)
const editingId = ref(null)
const form = reactive({
  name: '',
  staffType: 'COACH',
  phone: '',
  certNo: '',
  certExpiry: '',
  poolId: null,
  onDuty: 1,
})

const formTitle = computed(() => (editingId.value ? '编辑人员' : '新增人员'))

function staffTypeLabel(type) {
  return STAFF_TYPE_OPTIONS.find((item) => item.value === type)?.label || type || '—'
}

function certStatusLabel(status) {
  return CERT_STATUS_MAP[status]?.label || status || '—'
}

function certStatusType(status) {
  return CERT_STATUS_MAP[status]?.type || 'info'
}

function poolText(row) {
  if (row.poolNo == null) return '—'
  return `${row.poolNo} 号池 · ${row.poolName || ''}`
}

async function loadPools() {
  try {
    pools.value = await listPools()
  } catch {
    pools.value = []
  }
}

async function load() {
  loading.value = true
  try {
    const data = await listStaff({
      keyword: filters.keyword || undefined,
      staffType: filters.staffType || undefined,
      onDuty: filters.onDuty ?? undefined,
      poolId: filters.poolId ?? undefined,
      page: page.value,
      size: size.value,
    })
    records.value = data.records || []
    total.value = data.total || 0
  } catch (e) {
    ElMessage.error(e.message || '加载人员列表失败')
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

function resetFilters() {
  filters.keyword = ''
  filters.staffType = ''
  filters.onDuty = null
  filters.poolId = null
  page.value = 1
  load()
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    name: '',
    staffType: 'COACH',
    phone: '',
    certNo: '',
    certExpiry: '',
    poolId: null,
    onDuty: 1,
  })
  dialogVisible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    name: row.name || '',
    staffType: row.staffType || 'COACH',
    phone: row.phone || '',
    certNo: row.certNo || '',
    certExpiry: row.certExpiry || '',
    poolId: row.poolId ?? null,
    onDuty: row.onDuty ?? 0,
  })
  dialogVisible.value = true
}

async function submit() {
  if (!form.name.trim()) {
    ElMessage.warning('请输入姓名')
    return
  }
  saving.value = true
  try {
    const payload = {
      name: form.name.trim(),
      staffType: form.staffType,
      phone: form.phone.trim() || null,
      certNo: form.certNo.trim() || null,
      certExpiry: form.certExpiry || null,
      poolId: form.poolId ?? null,
      onDuty: form.onDuty,
    }
    if (editingId.value) {
      await updateStaff(editingId.value, payload)
      ElMessage.success('人员已更新')
    } else {
      await createStaff(payload)
      ElMessage.success('人员已新增')
    }
    dialogVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  const confirmed = window.confirm(`确定删除「${row.name}」吗？删除后不可恢复。`)
  if (!confirmed) return
  try {
    await deleteStaff(row.id)
    ElMessage.success('人员已删除')
    if (records.value.length === 1 && page.value > 1) {
      page.value -= 1
    }
    await load()
  } catch (e) {
    ElMessage.error(e.message || '删除失败')
  }
}

onMounted(async () => {
  await loadPools()
  await load()
})
</script>

<template>
  <div class="page-shell staff-page">
    <div class="staff-heading">
      <div>
        <span class="eyebrow">STAFF MANAGEMENT</span>
        <h1 class="page-title">教练 / 救生员</h1>
        <p class="page-subtitle">登记教练与安全员信息，维护证书有效期、负责泳池和在岗状态。</p>
      </div>
      <div class="heading-actions">
        <span class="total-badge">共 {{ total }} 名人员</span>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增人员</el-button>
      </div>
    </div>

    <el-card class="filter-card" shadow="never">
      <div class="filter-row">
        <div class="filter-field">
          <span class="field-label">姓名</span>
          <el-input
            v-model="filters.keyword"
            placeholder="输入姓名搜索"
            clearable
            style="width: 180px"
            @keyup.enter="search"
          />
        </div>
        <div class="filter-field">
          <span class="field-label">类型</span>
          <el-select v-model="filters.staffType" placeholder="全部" clearable style="width: 130px">
            <el-option
              v-for="item in STAFF_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </div>
        <div class="filter-field">
          <span class="field-label">在岗状态</span>
          <el-select v-model="filters.onDuty" placeholder="全部" clearable style="width: 130px">
            <el-option label="在岗" :value="1" />
            <el-option label="不在岗" :value="0" />
          </el-select>
        </div>
        <div class="filter-field">
          <span class="field-label">负责泳池</span>
          <el-select v-model="filters.poolId" placeholder="全部" clearable style="width: 190px">
            <el-option
              v-for="pool in pools"
              :key="pool.id"
              :label="`${pool.poolNo} 号池 · ${pool.name}`"
              :value="pool.id"
            />
          </el-select>
        </div>
        <el-button type="primary" :icon="Search" @click="search">查询</el-button>
        <el-button :icon="RefreshLeft" @click="resetFilters">重置</el-button>
      </div>
    </el-card>

    <el-card class="table-card" shadow="never">
      <el-table
        v-loading="loading"
        :data="records"
        empty-text="暂无人员记录"
        class="staff-table"
      >
        <el-table-column prop="name" label="姓名" min-width="100" />
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag
              :type="row.staffType === 'COACH' ? 'primary' : 'success'"
              effect="light"
              size="small"
            >
              {{ staffTypeLabel(row.staffType) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="联系电话" min-width="130">
          <template #default="{ row }">{{ row.phone || '—' }}</template>
        </el-table-column>
        <el-table-column label="证书编号" min-width="150">
          <template #default="{ row }">{{ row.certNo || '—' }}</template>
        </el-table-column>
        <el-table-column label="证书有效期" width="120">
          <template #default="{ row }">{{ row.certExpiry || '—' }}</template>
        </el-table-column>
        <el-table-column label="负责泳池" min-width="150">
          <template #default="{ row }">{{ poolText(row) }}</template>
        </el-table-column>
        <el-table-column label="在岗状态" width="92">
          <template #default="{ row }">
            <el-tag :type="row.onDuty === 1 ? 'success' : 'info'" effect="light" size="small">
              {{ row.onDuty === 1 ? '在岗' : '不在岗' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="证书状态" width="108">
          <template #default="{ row }">
            <el-tag :type="certStatusType(row.certStatus)" effect="dark" size="small">
              {{ certStatusLabel(row.certStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="openEdit(row)">编辑</el-button>
            <el-button type="danger" link @click="remove(row)">删除</el-button>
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
          @current-change="load"
          @size-change="search"
        />
      </div>
    </el-card>

    <el-dialog
      v-model="dialogVisible"
      :title="formTitle"
      width="480px"
      :close-on-click-modal="false"
    >
      <el-form label-width="92px">
        <el-form-item label="姓名" required>
          <el-input v-model="form.name" placeholder="请输入姓名" />
        </el-form-item>
        <el-form-item label="类型" required>
          <el-radio-group v-model="form.staffType">
            <el-radio-button
              v-for="item in STAFF_TYPE_OPTIONS"
              :key="item.value"
              :value="item.value"
            >
              {{ item.label }}
            </el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="联系电话">
          <el-input v-model="form.phone" placeholder="请输入联系电话" />
        </el-form-item>
        <el-form-item label="证书编号">
          <el-input v-model="form.certNo" placeholder="请输入证书编号" />
        </el-form-item>
        <el-form-item label="证书有效期">
          <el-date-picker
            v-model="form.certExpiry"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择有效期"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="负责泳池">
          <el-select v-model="form.poolId" placeholder="请选择负责泳池" clearable style="width: 100%">
            <el-option
              v-for="pool in pools"
              :key="pool.id"
              :label="`${pool.poolNo} 号池 · ${pool.name}`"
              :value="pool.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="是否在岗">
          <el-switch
            v-model="form.onDuty"
            :active-value="1"
            :inactive-value="0"
            active-text="在岗"
            inactive-text="不在岗"
          />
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
.staff-page {
  padding-bottom: 10px;
}

.staff-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
}

.eyebrow {
  color: #7e9993;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 1.8px;
}

.staff-heading .page-title {
  margin-top: 5px;
}

.heading-actions {
  display: flex;
  align-items: center;
  gap: 14px;
}

.total-badge {
  padding: 8px 14px;
  border: 1px solid #d5e8e3;
  border-radius: 10px;
  color: #6d8882;
  font-size: 13px;
  background: rgba(255, 255, 255, 0.78);
  white-space: nowrap;
}

.filter-card {
  margin-top: 20px;
  border-color: #dce9e6;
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
  color: #7b9590;
  font-size: 12px;
}

.table-card {
  margin-top: 18px;
  border-color: #dce9e6;
  border-radius: 12px;
}

.table-card :deep(.el-card__body) {
  padding: 0;
}

.staff-table {
  --el-table-border-color: #edf3f1;
  --el-table-header-bg-color: #f4faf8;
  --el-table-header-text-color: #426760;
  --el-table-text-color: #315650;
  --el-table-row-hover-bg-color: #f7fbfa;
  font-size: 13px;
}

.staff-table :deep(.el-table__header th) {
  font-weight: 600;
}

.pagination-row {
  display: flex;
  justify-content: flex-end;
  padding: 14px 20px;
}
</style>
