<script setup>
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import {
  Calendar,
  ChatDotRound,
  HomeFilled,
  Right,
  Tools,
  UserFilled,
} from '@element-plus/icons-vue'
import { useUserStore } from '../stores/user'

const store = useUserStore()
const user = computed(() => store.state.user)

const modules = [
  {
    title: '教练与安全员',
    description: '登记教练与安全员信息，维护证书有效期、负责泳池和在岗状态。',
    path: '/staff',
    icon: UserFilled,
    tag: '人员管理',
  },
  {
    title: '后勤管理',
    description: '管理保洁任务，查看并切换五个泳池的灯源状态。',
    path: '/logistics',
    icon: Tools,
    tag: '场馆运维',
  },
  {
    title: '泳池预约',
    description: '查看泳池预约入口和预约业务页面。',
    path: '/booking',
    icon: Calendar,
    tag: '预约业务',
  },
  {
    title: 'AI 助手',
    description: '使用智能助手了解场馆业务，后续可查询和处理预约、人员与保洁信息。',
    path: '/assistant',
    icon: ChatDotRound,
    tag: '智能服务',
  },
]
</script>

<template>
  <div class="admin-home">
    <section class="welcome-banner">
      <div class="welcome-copy">
        <div class="welcome-label">
          <el-icon><HomeFilled /></el-icon>
          <span>管理员后台</span>
        </div>
        <h1>管理首页</h1>
        <p>
          欢迎回来，{{ user?.realName || user?.username || '管理员' }}。
          这里是场馆运营的管理入口，可以进入人员登记、后勤管理和泳池预约，也可以使用 AI 助手。
        </p>
      </div>
      <div class="welcome-mark">
        <el-icon><HomeFilled /></el-icon>
      </div>
    </section>

    <section class="module-section">
      <div class="section-heading">
        <div>
          <h2>管理功能入口</h2>
          <p>选择要进入的场馆管理模块</p>
        </div>
      </div>

      <div class="module-grid">
        <RouterLink
          v-for="item in modules"
          :key="item.path"
          :to="item.path"
          class="module-card"
        >
          <div class="module-top">
            <div class="module-icon">
              <el-icon><component :is="item.icon" /></el-icon>
            </div>
            <span class="module-tag">{{ item.tag }}</span>
          </div>
          <h3>{{ item.title }}</h3>
          <p>{{ item.description }}</p>
          <div class="module-link">
            进入模块
            <el-icon><Right /></el-icon>
          </div>
        </RouterLink>
      </div>
    </section>

    <section class="info-strip">
      <div class="info-item">
        <span>场馆泳池</span>
        <strong>5 个</strong>
      </div>
      <div class="info-item">
        <span>预约时段</span>
        <strong>3 个</strong>
      </div>
      <div class="info-item">
        <span>账号角色</span>
        <strong>普通用户 / 管理员</strong>
      </div>
      <div class="info-item">
        <span>当前视图</span>
        <strong class="admin-text">管理端</strong>
      </div>
    </section>
  </div>
</template>

<style scoped>
.admin-home {
  max-width: 1180px;
  margin: 0 auto;
}

.welcome-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 28px;
  padding: 34px 38px;
  overflow: hidden;
  border-radius: 18px;
  color: #ecfbf7;
  background:
    radial-gradient(circle at 88% 18%, rgba(147, 227, 205, 0.28), transparent 32%),
    linear-gradient(125deg, #114b44 0%, #0c3532 100%);
  box-shadow: 0 16px 34px rgba(14, 62, 56, 0.14);
}

.welcome-label {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  color: #a9e6d5;
  font-size: 12px;
  letter-spacing: 1px;
}

.welcome-copy h1 {
  margin: 12px 0 10px;
  color: #fff;
  font-size: 34px;
  letter-spacing: 1px;
}

.welcome-copy p {
  max-width: 720px;
  margin: 0;
  color: #b8d9d1;
  font-size: 14px;
  line-height: 1.8;
}

.welcome-mark {
  display: grid;
  width: 84px;
  height: 84px;
  flex: none;
  place-items: center;
  border: 1px solid rgba(171, 230, 214, 0.28);
  border-radius: 24px;
  color: #b5eedf;
  font-size: 42px;
  background: rgba(255, 255, 255, 0.07);
}

.module-section {
  margin-top: 26px;
}

.section-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.section-heading h2 {
  margin: 0;
  color: #173f3b;
  font-size: 20px;
}

.section-heading p {
  margin: 4px 0 0;
  color: #7d9692;
  font-size: 13px;
}

.module-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.module-card {
  display: block;
  padding: 22px 22px 18px;
  border: 1px solid #dce9e6;
  border-radius: 14px;
  color: inherit;
  background: #fff;
  transition: border-color 0.2s, transform 0.2s, box-shadow 0.2s;
}

.module-card:hover {
  border-color: #9dcfc2;
  transform: translateY(-2px);
  box-shadow: 0 10px 24px rgba(26, 81, 70, 0.09);
}

.module-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.module-icon {
  display: grid;
  width: 42px;
  height: 42px;
  place-items: center;
  border-radius: 11px;
  color: #116c5d;
  font-size: 22px;
  background: #e7f5f1;
}

.module-tag {
  padding: 4px 9px;
  border-radius: 999px;
  color: #79938e;
  font-size: 11px;
  background: #f4f9f8;
}

.module-card h3 {
  margin: 15px 0 7px;
  color: #1b433e;
  font-size: 18px;
}

.module-card p {
  min-height: 48px;
  margin: 0;
  color: #718984;
  font-size: 13px;
  line-height: 1.8;
}

.module-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-top: 14px;
  color: #0d6b5d;
  font-size: 13px;
  font-weight: 600;
}

.info-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  margin-top: 24px;
  padding: 20px 8px;
  border: 1px solid #dce9e6;
  border-radius: 14px;
  background: #fff;
}

.info-item {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 0 22px;
  border-left: 1px solid #edf3f1;
}

.info-item:first-child {
  border-left: 0;
}

.info-item span {
  color: #8ba09c;
  font-size: 12px;
}

.info-item strong {
  color: #204843;
  font-size: 17px;
}

.admin-text {
  color: #8b6a20 !important;
}

@media (max-width: 860px) {
  .module-grid {
    grid-template-columns: 1fr;
  }

  .info-strip {
    grid-template-columns: repeat(2, 1fr);
    row-gap: 16px;
  }

  .info-item:nth-child(3) {
    border-left: 0;
  }
}
</style>
