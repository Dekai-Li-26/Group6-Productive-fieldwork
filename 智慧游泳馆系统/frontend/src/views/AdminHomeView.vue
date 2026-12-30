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
    title: '教练与救生员',
    description: '登记教练与救生员信息，维护证书有效期、负责泳池和在岗状态。',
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
    description: '查询实时余量与预约记录，选择日期、时段和泳池进行预约。',
    path: '/booking',
    icon: Calendar,
    tag: '预约业务',
  },
  {
    title: 'AI 助手',
    description: '通过智能助手查询余量、预约、在岗人员和保洁信息；预约与取消需确认后执行。',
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
  position: relative;
  isolation: isolate;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 28px;
  padding: 34px 38px;
  overflow: hidden;
  border-radius: 18px;
  color: #eaf6ff;
  background:
    radial-gradient(circle at 88% 18%, rgba(125, 206, 247, 0.32), transparent 32%),
    linear-gradient(125deg, #0e4b88 0%, #092e57 100%);
  box-shadow: 0 16px 34px rgba(11, 48, 88, 0.16), inset 0 1px 0 rgba(255, 255, 255, 0.09);
}

.welcome-banner::after {
  position: absolute;
  right: -96px;
  bottom: -170px;
  width: 370px;
  height: 370px;
  border: 1px solid rgba(165, 218, 252, 0.18);
  border-radius: 50%;
  box-shadow: 0 0 0 28px rgba(165, 218, 252, 0.04), 0 0 0 58px rgba(165, 218, 252, 0.028);
  content: "";
  pointer-events: none;
}

.welcome-copy,
.welcome-mark {
  position: relative;
  z-index: 1;
}

.welcome-label {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  color: #a9dbff;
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
  color: #c5def4;
  font-size: 14px;
  line-height: 1.8;
}

.welcome-mark {
  display: grid;
  width: 84px;
  height: 84px;
  flex: none;
  place-items: center;
  border: 1px solid rgba(165, 215, 249, 0.32);
  border-radius: 24px;
  color: #bfe4ff;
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
  display: flex;
  align-items: center;
  gap: 9px;
  margin: 0;
  color: #172a3f;
  font-size: 20px;
}

.section-heading h2::before {
  width: 4px;
  height: 19px;
  border-radius: 999px;
  background: linear-gradient(180deg, #1a7ac2, #8fcff5);
  box-shadow: 0 2px 6px rgba(26, 111, 176, 0.2);
  content: "";
}

.section-heading p {
  margin: 4px 0 0;
  color: #7d8a96;
  font-size: 13px;
}

.module-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.module-card {
  position: relative;
  display: block;
  padding: 22px 22px 18px;
  overflow: hidden;
  border: 1px solid #d7e6f3;
  border-radius: 14px;
  color: inherit;
  background: linear-gradient(180deg, #fff 0%, #fcfdfe 100%);
  box-shadow: 0 8px 24px rgba(14, 47, 82, 0.05);
  transition: border-color 0.2s, transform 0.2s, box-shadow 0.2s;
}

.module-card::before {
  position: absolute;
  top: 0;
  right: 22px;
  left: 22px;
  height: 2px;
  background: linear-gradient(90deg, rgba(26, 111, 176, 0.55), rgba(143, 207, 245, 0));
  content: "";
  pointer-events: none;
}

.module-card:hover {
  border-color: #93b9da;
  transform: translateY(-2px);
  box-shadow: 0 14px 30px rgba(25, 82, 132, 0.12);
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
  color: #0e67aa;
  font-size: 22px;
  background: linear-gradient(145deg, #eaf6ff, #d7ebfb);
  box-shadow: inset 0 0 0 1px rgba(26, 111, 176, 0.09);
}

.module-tag {
  padding: 4px 9px;
  border-radius: 999px;
  color: #798693;
  font-size: 11px;
  background: #f1f7fc;
}

.module-card h3 {
  margin: 15px 0 7px;
  color: #1b2e43;
  font-size: 18px;
}

.module-card p {
  min-height: 48px;
  margin: 0;
  color: #717d89;
  font-size: 13px;
  line-height: 1.8;
}

.module-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-top: 14px;
  color: #1468a8;
  font-size: 13px;
  font-weight: 600;
}

.info-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  margin-top: 24px;
  padding: 20px 8px;
  border: 1px solid #d7e6f3;
  border-radius: 14px;
  background: linear-gradient(180deg, #fff 0%, #fcfdfe 100%);
  box-shadow: 0 8px 24px rgba(14, 47, 82, 0.05);
}

.info-item {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 0 22px;
  border-left: 1px solid #edf0f3;
}

.info-item:first-child {
  border-left: 0;
}

.info-item span {
  color: #8b95a0;
  font-size: 12px;
}

.info-item strong {
  color: #1f3649;
  font-size: 17px;
}

.admin-text {
  color: #1a6fb0 !important;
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
