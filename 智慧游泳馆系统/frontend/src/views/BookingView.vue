<script setup>
import { Calendar } from '@element-plus/icons-vue'
</script>

<template>
  <div class="page-shell">
    <h1 class="page-title">泳池预约</h1>
    <p class="page-subtitle">1—5 号泳池、固定时段、余量查询、预约与取消。</p>

    <el-card class="module-card" shadow="never">
      <div class="placeholder">
        <el-icon class="placeholder-icon"><Calendar /></el-icon>
        <div>
          <h2>公共框架已就绪，预约业务待开发</h2>
          <p>负责人：李德凯。可在此实现泳池列表、余量查询、提交预约、我的预约和取消预约。</p>
          <p class="tip">公共后端已提供 Pool、Booking 实体和 Mapper，前端可使用 /api/pools 与 /api/bookings 系列接口。</p>
        </div>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.module-card {
  margin-top: 22px;
  border-color: #dce9e6;
}

.placeholder {
  display: flex;
  gap: 20px;
  align-items: flex-start;
  padding: 26px 8px;
}

.placeholder-icon {
  width: 48px;
  height: 48px;
  flex: none;
  border-radius: 13px;
  color: #147262;
  font-size: 26px;
  background: #e2f4ef;
}

h2 {
  margin: 0 0 10px;
  color: #1a423e;
  font-size: 20px;
}

p {
  margin: 6px 0;
  color: #5f7c78;
  line-height: 1.75;
}

.tip {
  color: #8a9e9a;
  font-size: 13px;
}
</style>
