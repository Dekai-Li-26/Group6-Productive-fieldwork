<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login } from '../api/auth'
import { useUserStore } from '../stores/user'
import { homePathForRole } from '../constants'

const route = useRoute()
const router = useRouter()
const store = useUserStore()
const loading = ref(false)
const form = reactive({
  username: '',
  password: '',
})

async function handleLogin() {
  if (!form.username.trim() || !form.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    const user = await login({
      username: form.username.trim(),
      password: form.password,
    })
    store.setUser(user)
    const redirect = typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/')
      ? route.query.redirect
      : homePathForRole(user.role)
    ElMessage.success('登录成功')
    await router.replace(redirect)
  } catch (error) {
    ElMessage.error(error.message || '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-panel">
      <div class="login-intro">
        <div class="login-badge">SMART POOL</div>
        <h1>智慧游泳馆<br />运营管理系统</h1>
        <p>预约 · 人员登记 · 后勤管理 · AI 助手</p>
        <div class="wave-lines" aria-hidden="true">
          <span></span><span></span><span></span>
        </div>
      </div>

      <el-card class="login-card" shadow="never">
        <template #header>
          <div class="card-heading">
            <div class="card-title">登录系统</div>
            <div class="card-subtitle">管理员与普通用户使用各自账号登录</div>
          </div>
        </template>

        <el-form label-position="top" @submit.prevent="handleLogin">
          <el-form-item label="用户名">
            <el-input
              v-model="form.username"
              size="large"
              placeholder="请输入用户名"
              autocomplete="username"
              @keyup.enter="handleLogin"
            />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="form.password"
              size="large"
              type="password"
              show-password
              placeholder="请输入密码"
              autocomplete="current-password"
              @keyup.enter="handleLogin"
            />
          </el-form-item>
          <el-button
            class="login-button"
            type="primary"
            size="large"
            :loading="loading"
            @click="handleLogin"
          >
            登录
          </el-button>
        </el-form>

        <div class="demo-accounts">
          <div class="demo-title">演示账号</div>
          <div>管理员：admin / admin123</div>
          <div>普通用户：user / user123</div>
          <div class="demo-hint">管理员登录后进入管理首页，普通用户登录后进入泳池预约。</div>
        </div>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  display: grid;
  min-height: 100vh;
  place-items: center;
  padding: 40px 24px;
  background:
    radial-gradient(circle at 15% 15%, rgba(131, 217, 194, 0.35), transparent 35%),
    radial-gradient(circle at 85% 85%, rgba(79, 164, 183, 0.22), transparent 32%),
    #eef6f4;
}

.login-panel {
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  width: min(980px, 100%);
  overflow: hidden;
  border: 1px solid #d7e8e4;
  border-radius: 22px;
  background: #fff;
  box-shadow: 0 22px 56px rgba(15, 62, 57, 0.14);
}

.login-intro {
  position: relative;
  min-height: 500px;
  padding: 58px 54px;
  color: #eaf9f5;
  background: linear-gradient(145deg, #0f4c45 0%, #0b3734 100%);
}

.login-badge {
  display: inline-block;
  padding: 5px 12px;
  border: 1px solid rgba(166, 235, 216, 0.5);
  border-radius: 999px;
  color: #a6ebd8;
  font-size: 11px;
  letter-spacing: 2px;
}

.login-intro h1 {
  margin: 26px 0 14px;
  color: #fff;
  font-size: 37px;
  line-height: 1.35;
  letter-spacing: 1px;
}

.login-intro p {
  margin: 0;
  color: #a7d4cb;
  font-size: 15px;
  letter-spacing: 0.5px;
}

.wave-lines {
  position: absolute;
  right: 42px;
  bottom: 44px;
  left: 54px;
}

.wave-lines span {
  display: block;
  height: 1px;
  margin-top: 13px;
  background: linear-gradient(90deg, #79d8c2, transparent);
  opacity: 0.75;
}

.wave-lines span:nth-child(2) {
  margin-left: 38px;
  opacity: 0.5;
}

.wave-lines span:nth-child(3) {
  margin-left: 76px;
  opacity: 0.28;
}

.login-card {
  display: flex;
  flex-direction: column;
  justify-content: center;
  margin: 0;
  border: 0;
  border-radius: 0;
}

.login-card :deep(.el-card__header) {
  padding: 46px 44px 8px;
  border-bottom: 0;
}

.login-card :deep(.el-card__body) {
  padding: 18px 44px 40px;
}

.card-title {
  color: #173f3b;
  font-size: 26px;
  font-weight: 700;
}

.card-subtitle {
  margin-top: 5px;
  color: #7d9692;
  font-size: 14px;
}

.login-button {
  width: 100%;
  margin-top: 8px;
  background: #146b5e;
  border-color: #146b5e;
}

.login-button:hover {
  background: #0e5b50;
  border-color: #0e5b50;
}

.demo-accounts {
  margin-top: 24px;
  padding: 12px 14px;
  border-radius: 9px;
  background: #f3f8f7;
  color: #627c78;
  font-size: 13px;
  line-height: 1.8;
}

.demo-title {
  color: #3e615d;
  font-weight: 600;
}

.demo-hint {
  margin-top: 4px;
  color: #8a9d99;
  font-size: 12px;
}

@media (max-width: 760px) {
  .login-panel {
    grid-template-columns: 1fr;
  }

  .login-intro {
    min-height: 260px;
    padding: 38px 32px;
  }

  .login-intro h1 {
    font-size: 29px;
  }

  .wave-lines {
    display: none;
  }
}
</style>
