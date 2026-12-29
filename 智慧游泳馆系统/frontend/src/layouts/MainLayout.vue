<script setup>
import { computed } from 'vue'
import { useRoute, useRouter, RouterView } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Calendar, ChatDotRound, HomeFilled, SwitchButton, Tools, UserFilled } from '@element-plus/icons-vue'
import { ROLE_LABELS } from '../constants'
import { useUserStore } from '../stores/user'

const route = useRoute()
const router = useRouter()
const store = useUserStore()
const user = computed(() => store.state.user)
const isAdmin = computed(() => user.value?.role === 'ADMIN')
const activePath = computed(() => route.path)

async function handleLogout() {
  await store.logout()
  ElMessage.success('已退出登录')
  router.push({ name: 'Login' })
}
</script>

<template>
  <el-container class="app-layout">
    <el-aside width="228px" class="aside">
      <div class="brand">
        <div class="brand-mark">泳</div>
        <div>
          <div class="brand-name">智慧游泳馆</div>
          <div class="brand-sub">运营管理系统</div>
        </div>
      </div>

      <div class="menu-caption">{{ isAdmin ? '管理菜单' : '用户菜单' }}</div>
      <el-menu
        :default-active="activePath"
        router
        class="menu"
        background-color="transparent"
        text-color="#d9eeea"
        active-text-color="#ffffff"
      >
        <el-menu-item v-if="isAdmin" index="/admin">
          <el-icon><HomeFilled /></el-icon>
          <span>管理首页</span>
        </el-menu-item>
        <el-menu-item index="/booking">
          <el-icon><Calendar /></el-icon>
          <span>泳池预约</span>
        </el-menu-item>
        <el-menu-item v-if="isAdmin" index="/staff">
          <el-icon><UserFilled /></el-icon>
          <span>教练 / 救生员</span>
        </el-menu-item>
        <el-menu-item v-if="isAdmin" index="/logistics">
          <el-icon><Tools /></el-icon>
          <span>后勤管理</span>
        </el-menu-item>
        <el-menu-item index="/assistant">
          <el-icon><ChatDotRound /></el-icon>
          <span>AI 助手</span>
        </el-menu-item>
      </el-menu>

      <div class="aside-footer">
        <div class="aside-footer-title">生产实习第六组</div>
        <div>{{ isAdmin ? '管理员视图' : '普通用户视图' }}</div>
      </div>
    </el-aside>

    <el-container>
      <el-header class="topbar">
        <div class="topbar-left">
          <div class="topbar-title">{{ route.meta.title || '智慧游泳馆' }}</div>
          <span class="portal-chip" :class="{ admin: isAdmin }">
            {{ isAdmin ? '管理端' : '用户端' }}
          </span>
        </div>
        <div v-if="user" class="user-area">
          <div class="user-avatar">{{ (user.realName || user.username || '?').slice(0, 1) }}</div>
          <div class="user-meta">
            <div class="user-name">{{ user.realName || user.username }}</div>
            <div class="user-role">{{ ROLE_LABELS[user.role] || user.role }}</div>
          </div>
          <el-button text type="primary" :icon="SwitchButton" @click="handleLogout">
            退出
          </el-button>
        </div>
      </el-header>

      <el-main class="main-content">
        <RouterView />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.app-layout {
  min-height: 100vh;
}

.aside {
  display: flex;
  flex-direction: column;
  padding: 24px 14px 18px;
  color: #d9eeea;
  background: linear-gradient(180deg, #123f3b 0%, #0d302d 100%);
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 0 10px 32px;
}

.brand-mark {
  display: grid;
  width: 42px;
  height: 42px;
  place-items: center;
  border-radius: 12px;
  color: #0f3935;
  font-size: 22px;
  font-weight: 700;
  background: #9ce6cf;
}

.brand-name {
  color: #fff;
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 1px;
}

.brand-sub {
  margin-top: 2px;
  color: #9abcd0;
  font-size: 12px;
  letter-spacing: 0.6px;
}

.menu-caption {
  padding: 0 14px 10px;
  color: #82aaa3;
  font-size: 12px;
  letter-spacing: 1px;
}

.menu {
  border-right: 0;
}

.menu :deep(.el-menu-item) {
  height: 46px;
  margin-bottom: 6px;
  border-radius: 9px;
  font-size: 15px;
}

.menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.08);
}

.menu :deep(.el-menu-item.is-active) {
  background: #1c6e62;
  font-weight: 600;
}

.aside-footer {
  margin-top: auto;
  padding: 18px 12px 0;
  border-top: 1px solid rgba(181, 223, 213, 0.18);
  color: #8ebdb6;
  font-size: 12px;
  line-height: 1.8;
}

.aside-footer-title {
  color: #b9dbd4;
  font-size: 13px;
}

.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 70px;
  border-bottom: 1px solid #e0ece9;
  background: rgba(255, 255, 255, 0.92);
}

.topbar-title {
  color: #18423e;
  font-size: 18px;
  font-weight: 600;
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.portal-chip {
  padding: 3px 9px;
  border: 1px solid #cfe2de;
  border-radius: 999px;
  color: #2c6e62;
  font-size: 11px;
  background: #eff8f6;
}

.portal-chip.admin {
  border-color: #d5c9a8;
  color: #806527;
  background: #fbf5e5;
}

.user-area {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-avatar {
  display: grid;
  width: 34px;
  height: 34px;
  place-items: center;
  border-radius: 50%;
  color: #fff;
  font-weight: 700;
  background: #1c7467;
}

.user-meta {
  min-width: 88px;
  line-height: 1.35;
}

.user-name {
  color: #1c413e;
  font-size: 14px;
  font-weight: 600;
}

.user-role {
  color: #7a9591;
  font-size: 12px;
}

.main-content {
  padding: 26px 30px 36px;
  background: #f2f7f6;
}
</style>
