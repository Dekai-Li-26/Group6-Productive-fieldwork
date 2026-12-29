<script setup>
import { ChatDotRound } from '@element-plus/icons-vue'
</script>

<template>
  <div class="page-shell">
    <h1 class="page-title">AI 助手</h1>
    <p class="page-subtitle">聊天、业务查询和确认后办理预约。</p>

    <el-card class="module-card" shadow="never">
      <div class="placeholder">
        <el-icon class="placeholder-icon"><ChatDotRound /></el-icon>
        <div>
          <h2>公共框架已就绪，AI 助手模块待开发</h2>
          <p>负责人：封越珩。可复用之前的流式对话页面，对接预约查询、预约、取消等业务工具。</p>
          <p class="tip">写操作需要确认；用户身份从后端 Session 获取，不能让 AI 直接修改数据库。</p>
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
