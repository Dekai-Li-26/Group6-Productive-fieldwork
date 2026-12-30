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
        text-color="#d9e5ee"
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
  color: #dcebf8;
  background:
    radial-gradient(circle at 16% 5%, rgba(123, 200, 245, 0.22), transparent 25%),
    linear-gradient(180deg, #0f3d6b 0%, #0a2747 100%);
  box-shadow: 8px 0 28px rgba(7, 32, 60, 0.1);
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
  color: #0a3358;
  font-size: 22px;
  font-weight: 700;
  background: linear-gradient(135deg, #c9efff 0%, #83c9f1 100%);
  box-shadow: 0 8px 20px rgba(4, 29, 55, 0.3), inset 0 1px 0 rgba(255, 255, 255, 0.58);
}

.brand-name {
  color: #fff;
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 1px;
}

.brand-sub {
  margin-top: 2px;
  color: #9dc8ea;
  font-size: 12px;
  letter-spacing: 0.6px;
}

.menu-caption {
  padding: 0 14px 10px;
  color: #82a6c6;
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
  transition: background-color 0.2s ease, box-shadow 0.2s ease, color 0.2s ease;
}

.menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.08);
}

.menu :deep(.el-menu-item.is-active) {
  background: linear-gradient(90deg, rgba(32, 118, 188, 0.98), rgba(21, 87, 148, 0.92));
  box-shadow: inset 3px 0 0 #8ed8fa, 0 8px 18px rgba(3, 20, 38, 0.18);
  font-weight: 600;
}

.aside-footer {
  margin: auto 4px 0;
  padding: 14px 14px 13px;
  border: 1px solid rgba(163, 205, 238, 0.18);
  border-radius: 13px;
  background: rgba(255, 255, 255, 0.045);
  color: #8faac5;
  font-size: 12px;
  line-height: 1.8;
}

.aside-footer-title {
  color: #bdd6eb;
  font-size: 13px;
}

.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 70px;
  border-bottom: 1px solid rgba(205, 223, 240, 0.9);
  background: rgba(255, 255, 255, 0.88);
  box-shadow: 0 6px 22px rgba(14, 47, 82, 0.05);
  backdrop-filter: blur(12px);
}

.topbar-title {
  color: #153852;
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
  border: 1px solid #c4ddf2;
  border-radius: 999px;
  color: #2a679d;
  font-size: 11px;
  background: #eff7fe;
}

.portal-chip.admin {
  border-color: #a8c7e6;
  color: #1b4f84;
  background: #e3effb;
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
  background: linear-gradient(135deg, #2b8ccf, #155a93);
  box-shadow: 0 5px 12px rgba(15, 55, 96, 0.2);
}

.user-meta {
  min-width: 88px;
  line-height: 1.35;
}

.user-name {
  color: #15344f;
  font-size: 14px;
  font-weight: 600;
}

.user-role {
  color: #70889d;
  font-size: 12px;
}

.main-content {
  min-height: calc(100vh - 70px);
  padding: 28px 30px 40px;
  background:
    radial-gradient(circle at 12% 0%, rgba(129, 200, 238, 0.2), transparent 28%),
    radial-gradient(circle at 88% 10%, rgba(122, 169, 219, 0.1), transparent 25%),
    linear-gradient(180deg, #f4f9fe 0%, #eef6fd 60%, #e9f3fb 100%);
}
</style>
