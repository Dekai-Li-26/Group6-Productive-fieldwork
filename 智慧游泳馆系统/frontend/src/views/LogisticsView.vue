<script setup>
import { Tools } from '@element-plus/icons-vue'
</script>

<template>
  <div class="page-shell">
    <h1 class="page-title">后勤管理</h1>
    <p class="page-subtitle">保洁任务、工作状态和五个泳池的灯源开关。</p>

    <el-card class="module-card" shadow="never">
      <div class="placeholder">
        <el-icon class="placeholder-icon"><Tools /></el-icon>
        <div>
          <h2>公共框架已就绪，后勤模块待开发</h2>
          <p>负责人：XuesongZhang11。请在此实现保洁任务列表、新增/完成/删除和泳池灯源开关。</p>
          <p class="tip">公共后端已提供 CleaningTask、Pool 实体和 Mapper。灯源只保存状态，不连接真实硬件。</p>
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
