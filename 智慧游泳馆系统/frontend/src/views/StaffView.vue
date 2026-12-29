<script setup>
import { UserFilled } from '@element-plus/icons-vue'
</script>

<template>
  <div class="page-shell">
    <h1 class="page-title">教练 / 救生员</h1>
    <p class="page-subtitle">人员登记、证书有效期、负责泳池和在岗状态。</p>

    <el-card class="module-card" shadow="never">
      <div class="placeholder">
        <el-icon class="placeholder-icon"><UserFilled /></el-icon>
        <div>
          <h2>公共框架已就绪，人员登记模块待开发</h2>
          <p>负责人：WeihePing-09。请在此实现教练/救生员的新增、编辑、删除、查询和证书到期提示。</p>
          <p class="tip">公共后端已提供 Staff 实体和 StaffMapper。管理员接口请使用 @AdminOnly。</p>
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
