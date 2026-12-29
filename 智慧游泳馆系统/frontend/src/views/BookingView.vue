<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { SLOT_OPTIONS } from '../constants'
import { useUserStore } from '../stores/user'
import { getAllAvailability } from '../api/pool'
import {
  cancelBooking,
  createBooking,
  getAllBookings,
  getMyBookings,
} from '../api/booking'

function formatDate(date) {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

const store = useUserStore()
const user = computed(() => store.state.user)
const currentUserId = computed(() => user.value?.id)
const isAdmin = computed(() => user.value?.role === 'ADMIN')

const today = formatDate(new Date())
const tomorrowDate = new Date()
tomorrowDate.setDate(tomorrowDate.getDate() + 1)

const selectedDate = ref(formatDate(tomorrowDate))
const selectedSlot = ref('MORNING')
const slotLabels = Object.fromEntries(SLOT_OPTIONS.map((item) => [item.value, item.label]))

const availabilities = ref([])
const myBookings = ref([])
const allBookings = ref([])
const bookingTab = ref('my')
const availabilityLoading = ref(false)
const bookingsLoading = ref(false)
const busyPoolId = ref(null)
const cancellingId = ref(null)
const error = ref('')

const visibleBookings = computed(() =>
  isAdmin.value && bookingTab.value === 'all' ? allBookings.value : myBookings.value,
)
const showUserColumn = computed(() => isAdmin.value && bookingTab.value === 'all')
const totalRemaining = computed(() =>
  availabilities.value.reduce((sum, item) => sum + item.remaining, 0),
)

function slotLabel(slot) {
  return slotLabels[slot] || slot
}

function disabledDate(date) {
  return formatDate(date) < today
}

async function loadAvailability() {
  if (!selectedDate.value) {
    return
  }
  availabilityLoading.value = true
  error.value = ''
  try {
    availabilities.value = await getAllAvailability(selectedDate.value, selectedSlot.value)
  } catch (e) {
    availabilities.value = []
    error.value = e.message || '查询余量失败'
  } finally {
    availabilityLoading.value = false
  }
}

async function loadBookings() {
  bookingsLoading.value = true
  try {
    const [my, all] = await Promise.all([
      getMyBookings(),
      isAdmin.value ? getAllBookings() : Promise.resolve([]),
    ])
    myBookings.value = my
    allBookings.value = all
  } catch (e) {
    error.value = e.message || '加载预约记录失败'
  } finally {
    bookingsLoading.value = false
  }
}

async function reloadAll() {
  await Promise.all([loadAvailability(), loadBookings()])
}

function canBook(item) {
  return item.bookable && item.remaining > 0 && busyPoolId.value === null
}

function reserveButtonLabel(item) {
  if (busyPoolId.value === item.poolId) {
    return '预约中'
  }
  if (!item.bookable) {
    return '时段已开始'
  }
  if (item.remaining <= 0) {
    return '名额已满'
  }
  return '立即预约'
}

async function reserve(item) {
  if (busyPoolId.value !== null) {
    return
  }
  busyPoolId.value = item.poolId
  error.value = ''
  try {
    await createBooking({
      poolId: item.poolId,
      date: selectedDate.value,
      slot: selectedSlot.value,
    })
    ElMessage.success(`预约成功：${item.name}，${selectedDate.value}，${slotLabel(selectedSlot.value)}`)
    await reloadAll()
  } catch (e) {
    error.value = e.message || '预约失败'
    ElMessage.error(error.value)
  } finally {
    busyPoolId.value = null
  }
}

function canCancel(item) {
  return item.cancellable && item.userId === currentUserId.value
}

async function cancel(item) {
  if (!canCancel(item) || cancellingId.value !== null) {
    return
  }
  const confirmed = window.confirm(
    `确定取消 ${item.poolName} ${item.bookingDate} ${slotLabel(item.slot)} 的预约吗？`,
  )
  if (!confirmed) {
    return
  }
  cancellingId.value = item.id
  error.value = ''
  try {
    await cancelBooking(item.id)
    ElMessage.success('预约已取消，名额已经释放')
    await reloadAll()
  } catch (e) {
    error.value = e.message || '取消预约失败'
    ElMessage.error(error.value)
  } finally {
    cancellingId.value = null
  }
}

function statusText(status) {
  return status === 'BOOKED' ? '已预约' : status === 'CANCELLED' ? '已取消' : status
}

function statusTagType(status) {
  return status === 'BOOKED' ? 'success' : 'info'
}

watch([selectedDate, selectedSlot], () => {
  if (selectedDate.value) {
    loadAvailability()
  }
})

onMounted(reloadAll)
</script>

<template>
  <div class="page-shell booking-page">
    <div class="booking-heading">
      <div>
        <span class="eyebrow">POOL BOOKING</span>
        <h1 class="page-title">泳池预约</h1>
        <p class="page-subtitle">选择日期和时段查看 1—5 号泳池剩余名额，完成预约或取消自己的预约。</p>
      </div>
      <div class="capacity-badge">
        <span>当前时段总剩余</span>
        <strong>{{ totalRemaining }}</strong>
        <span>个名额</span>
      </div>
    </div>

    <el-card class="filter-card" shadow="never">
      <div class="filter-row">
        <div class="filter-field">
          <span class="field-label">预约日期</span>
          <el-date-picker
            v-model="selectedDate"
            type="date"
            value-format="YYYY-MM-DD"
            format="YYYY年MM月DD日"
            :clearable="false"
            :disabled-date="disabledDate"
            style="width: 178px"
          />
        </div>
        <div class="filter-field">
          <span class="field-label">预约时段</span>
          <el-select v-model="selectedSlot" style="width: 195px">
            <el-option
              v-for="item in SLOT_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </div>
        <el-button :icon="Refresh" :loading="availabilityLoading" @click="loadAvailability">
          刷新余量
        </el-button>
        <span class="filter-tip">一次预约占 1 个名额；同一时段不能重复预约；取消后立即释放名额。</span>
      </div>
    </el-card>

    <el-alert
      v-if="error"
      :title="error"
      type="error"
      show-icon
      :closable="false"
      class="booking-error"
    />

    <section class="availability-section">
      <div class="section-heading">
        <div>
          <h2>{{ selectedDate }}　{{ slotLabel(selectedSlot) }}</h2>
          <p>余量每 1 人占 1 个名额，预约和取消后会实时刷新。</p>
        </div>
        <span class="section-note">共 5 个泳池</span>
      </div>

      <div v-loading="availabilityLoading" class="pool-grid">
        <article
          v-for="item in availabilities"
          :key="item.poolId"
          class="pool-card"
          :class="{ 'is-full': item.remaining <= 0, 'is-started': !item.bookable }"
        >
          <div class="pool-card-head">
            <div>
              <span class="pool-number">{{ item.poolNo }} 号池</span>
              <h3>{{ item.name }}</h3>
            </div>
            <el-tag
              :type="!item.bookable ? 'info' : item.remaining > 0 ? 'success' : 'danger'"
              effect="light"
              round
            >
              {{ !item.bookable ? '时段已开始' : item.remaining > 0 ? '可预约' : '名额已满' }}
            </el-tag>
          </div>
          <div class="remaining-row">
            <strong>{{ item.remaining }}</strong>
            <span>/ {{ item.capacity }} 剩余</span>
          </div>
          <div class="pool-meta">
            <span>已预约 {{ item.booked }} 人</span>
            <span>灯源{{ item.lightOn === 1 ? '开启' : '关闭' }}</span>
          </div>
          <el-button
            class="reserve-button"
            type="primary"
            :disabled="!canBook(item)"
            :loading="busyPoolId === item.poolId"
            @click="reserve(item)"
          >
            {{ reserveButtonLabel(item) }}
          </el-button>
        </article>
        <el-empty
          v-if="!availabilityLoading && availabilities.length === 0"
          description="暂无泳池余量数据"
          class="empty-block"
        />
      </div>
    </section>

    <section class="records-section">
      <div class="section-heading">
        <div>
          <h2>预约记录</h2>
          <p>查看预约状态并取消自己尚未开始的预约。</p>
        </div>
        <div v-if="isAdmin" class="record-tabs">
          <button
            type="button"
            :class="{ active: bookingTab === 'my' }"
            @click="bookingTab = 'my'"
          >我的预约</button>
          <button
            type="button"
            :class="{ active: bookingTab === 'all' }"
            @click="bookingTab = 'all'"
          >全部预约</button>
        </div>
      </div>

      <el-card class="table-card" shadow="never">
        <el-table
          v-loading="bookingsLoading"
          :data="visibleBookings"
          empty-text="暂无预约记录"
          class="booking-table"
        >
          <el-table-column prop="poolName" label="泳池" min-width="100" />
          <el-table-column v-if="showUserColumn" prop="userName" label="预约用户" min-width="105" />
          <el-table-column prop="bookingDate" label="日期" min-width="115" />
          <el-table-column label="时段" min-width="150">
            <template #default="{ row }">{{ slotLabel(row.slot) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="92">
            <template #default="{ row }">
              <el-tag :type="statusTagType(row.status)" effect="light" size="small">
                {{ statusText(row.status) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createdAt" label="创建时间" min-width="155" />
          <el-table-column label="操作" width="115" fixed="right">
            <template #default="{ row }">
              <el-button
                v-if="canCancel(row)"
                type="danger"
                link
                :loading="cancellingId === row.id"
                @click="cancel(row)"
              >取消预约</el-button>
              <span v-else class="muted-action">
                {{ row.status === 'CANCELLED' ? '已取消' : row.cancellable ? '—' : '已开始' }}
              </span>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </section>
  </div>
</template>

<style scoped>
.booking-page {
  padding-bottom: 10px;
}

.booking-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 24px;
}

.eyebrow {
  color: #7e9993;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 1.8px;
}

.booking-heading .page-title {
  margin-top: 5px;
}

.capacity-badge {
  display: flex;
  align-items: baseline;
  gap: 5px;
  padding: 11px 16px;
  border: 1px solid #d5e8e3;
  border-radius: 12px;
  color: #6d8882;
  font-size: 12px;
  background: rgba(255, 255, 255, 0.78);
  white-space: nowrap;
}

.capacity-badge strong {
  color: #0c6a5c;
  font-size: 24px;
  line-height: 1;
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

.filter-tip {
  flex: 1;
  min-width: 280px;
  margin-left: 6px;
  padding-bottom: 9px;
  color: #819994;
  font-size: 12px;
  line-height: 1.6;
}

.booking-error {
  margin-top: 14px;
}

.availability-section,
.records-section {
  margin-top: 26px;
}

.section-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
  margin-bottom: 12px;
}

.section-heading h2 {
  margin: 0;
  color: #1a423d;
  font-size: 18px;
  font-weight: 700;
}

.section-heading p {
  margin: 5px 0 0;
  color: #839a95;
  font-size: 12px;
}

.section-note {
  color: #859d98;
  font-size: 12px;
}

.pool-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 13px;
  min-height: 188px;
}

.pool-card {
  display: flex;
  flex-direction: column;
  padding: 17px 16px 15px;
  border: 1px solid #dce9e6;
  border-radius: 13px;
  background: #fff;
  box-shadow: 0 6px 16px rgba(30, 79, 69, 0.04);
}

.pool-card.is-full,
.pool-card.is-started {
  background: #fafcfc;
}

.pool-card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 6px;
}

.pool-number {
  color: #77938d;
  font-size: 12px;
}

.pool-card h3 {
  margin: 3px 0 0;
  color: #1d443f;
  font-size: 16px;
}

.pool-card :deep(.el-tag) {
  font-size: 11px;
}

.remaining-row {
  display: flex;
  align-items: baseline;
  gap: 5px;
  margin: 17px 0 6px;
}

.remaining-row strong {
  color: #0c6a5c;
  font-size: 35px;
  line-height: 1;
}

.remaining-row span {
  color: #7d9691;
  font-size: 12px;
}

.pool-meta {
  display: flex;
  flex-direction: column;
  gap: 3px;
  margin-bottom: 14px;
  color: #8a9f9b;
  font-size: 11px;
}

.reserve-button {
  width: 100%;
  margin-top: auto;
  border-color: #126d5f;
  background: #126d5f;
}

.reserve-button:hover:not(.is-disabled) {
  border-color: #0b574d;
  background: #0b574d;
}

.empty-block {
  grid-column: 1 / -1;
}

.record-tabs {
  display: flex;
  gap: 3px;
  padding: 3px;
  border-radius: 8px;
  background: #e8f2ef;
}

.record-tabs button {
  padding: 6px 12px;
  border: 0;
  border-radius: 6px;
  color: #67837d;
  font-size: 12px;
  background: transparent;
}

.record-tabs button.active {
  color: #0d6558;
  font-weight: 600;
  background: #fff;
  box-shadow: 0 1px 4px rgba(29, 82, 70, 0.1);
}

.table-card {
  border-color: #dce9e6;
  border-radius: 12px;
}

.table-card :deep(.el-card__body) {
  padding: 0;
}

.booking-table {
  --el-table-border-color: #edf3f1;
  --el-table-header-bg-color: #f4faf8;
  --el-table-header-text-color: #426760;
  --el-table-text-color: #315650;
  --el-table-row-hover-bg-color: #f7fbfa;
  font-size: 13px;
}

.booking-table :deep(.el-table__header th) {
  font-weight: 600;
}

.muted-action {
  color: #9aacaa;
  font-size: 12px;
}

@media (max-width: 1260px) {
  .pool-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 900px) {
  .pool-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
