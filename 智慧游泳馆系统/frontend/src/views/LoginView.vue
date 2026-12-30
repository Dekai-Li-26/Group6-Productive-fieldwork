<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login, register } from '../api/auth'
import { useUserStore } from '../stores/user'
import { homePathForRole } from '../constants'

const USERNAME_PATTERN = /^[A-Za-z][A-Za-z0-9_]{2,19}$/
const PASSWORD_PATTERN = /^(?=.*[A-Za-z])(?=.*\d)\S{6,32}$/

const route = useRoute()
const router = useRouter()
const store = useUserStore()
const loading = ref(false)
const mode = ref('login')
const form = reactive({
  username: '',
  realName: '',
  password: '',
  confirmPassword: '',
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

async function handleRegister() {
  const username = form.username.trim()
  const realName = form.realName.trim()
  if (!USERNAME_PATTERN.test(username)) {
    ElMessage.warning('用户名需为 3-20 位字母、数字或下划线，且以字母开头')
    return
  }
  if (realName.length < 2 || realName.length > 20) {
    ElMessage.warning('姓名长度需为 2-20 个字符')
    return
  }
  if (!PASSWORD_PATTERN.test(form.password)) {
    ElMessage.warning('密码需为 6-32 位，且同时包含字母和数字')
    return
  }
  if (form.password !== form.confirmPassword) {
    ElMessage.warning('两次输入的密码不一致')
    return
  }
  loading.value = true
  try {
    const created = await register({
      username,
      realName,
      password: form.password,
    })
    form.username = created?.username || username.toLowerCase()
    form.realName = ''
    form.password = ''
    form.confirmPassword = ''
    mode.value = 'login'
    ElMessage.success('注册成功，请使用新账号登录')
  } catch (error) {
    ElMessage.error(error.message || '注册失败')
  } finally {
    loading.value = false
  }
}

function switchMode(nextMode) {
  if (loading.value || mode.value === nextMode) return
  mode.value = nextMode
  form.password = ''
  form.confirmPassword = ''
  if (nextMode === 'register') {
    form.realName = ''
  }
}

function handleSubmit() {
  if (loading.value) return
  if (mode.value === 'login') {
    handleLogin()
  } else {
    handleRegister()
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
            <div class="card-title">{{ mode === 'login' ? '登录系统' : '创建账号' }}</div>
            <div class="card-subtitle">
              {{ mode === 'login' ? '管理员与普通用户使用各自账号登录' : '注册普通用户账号，注册成功后使用账号登录' }}
            </div>
          </div>
        </template>

        <el-form label-position="top" @submit.prevent="handleSubmit">
          <el-form-item label="用户名">
            <el-input
              v-model="form.username"
              size="large"
              placeholder="请输入用户名"
              autocomplete="username"
              @keyup.enter="handleSubmit"
            />
            <div v-if="mode === 'register'" class="form-hint">
              3-20 位字母、数字或下划线，以字母开头
            </div>
          </el-form-item>
          <el-form-item v-if="mode === 'register'" label="姓名 / 昵称">
            <el-input
              v-model="form.realName"
              size="large"
              placeholder="请输入姓名或昵称"
              autocomplete="name"
              @keyup.enter="handleSubmit"
            />
            <div class="form-hint">2-20 个字符，会显示在页面右上角</div>
          </el-form-item>
          <el-form-item :label="mode === 'login' ? '密码' : '设置密码'">
            <el-input
              v-model="form.password"
              size="large"
              type="password"
              show-password
              :placeholder="mode === 'login' ? '请输入密码' : '请设置密码'"
              :autocomplete="mode === 'login' ? 'current-password' : 'new-password'"
              @keyup.enter="handleSubmit"
            />
            <div v-if="mode === 'register'" class="form-hint">
              6-32 位，同时包含字母和数字
            </div>
          </el-form-item>
          <el-form-item v-if="mode === 'register'" label="确认密码">
            <el-input
              v-model="form.confirmPassword"
              size="large"
              type="password"
              show-password
              placeholder="请再次输入密码"
              autocomplete="new-password"
              @keyup.enter="handleSubmit"
            />
          </el-form-item>
          <el-button
            class="login-button"
            type="primary"
            size="large"
            :loading="loading"
            @click="handleSubmit"
          >
            {{ mode === 'login' ? '登录' : '注册并返回登录' }}
          </el-button>
        </el-form>

        <div class="auth-switch">
          <template v-if="mode === 'login'">
            还没有账号？
            <button type="button" class="switch-link" @click="switchMode('register')">立即注册</button>
          </template>
          <template v-else>
            已有账号？
            <button type="button" class="switch-link" @click="switchMode('login')">返回登录</button>
          </template>
        </div>

        <div v-if="mode === 'login'" class="demo-accounts">
          <div class="demo-title">演示账号</div>
          <div>管理员：admin / admin123</div>
          <div>普通用户：user / user123</div>
          <div class="demo-hint">管理员登录后进入管理首页，普通用户登录后进入泳池预约。</div>
        </div>
        <div v-else class="demo-accounts register-accounts">
          <div class="demo-title">注册说明</div>
          <div>注册后默认是普通用户，可预约泳池并使用 AI 助手。</div>
          <div class="demo-hint">管理员账号由系统初始化数据提供，不开放自助注册。</div>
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
    radial-gradient(circle at 15% 15%, rgba(130, 178, 218, 0.35), transparent 35%),
    radial-gradient(circle at 85% 85%, rgba(77, 136, 185, 0.22), transparent 32%),
    #eef2f6;
}

.login-panel {
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  width: min(980px, 100%);
  overflow: hidden;
  border: 1px solid #d7e0e8;
  border-radius: 22px;
  background: #fff;
  box-shadow: 0 22px 56px rgba(15, 37, 62, 0.14);
}

.login-intro {
  position: relative;
  min-height: 500px;
  padding: 58px 54px;
  color: #eaf2f9;
  background:
    radial-gradient(circle at 18% 18%, rgba(113, 192, 239, 0.26), transparent 34%),
    linear-gradient(145deg, #0c3e73 0%, #082646 100%);
}

.login-badge {
  display: inline-block;
  padding: 5px 12px;
  border: 1px solid rgba(165, 204, 236, 0.5);
  border-radius: 999px;
  color: #b8e1ff;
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
  color: #b6d6f0;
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
  background: linear-gradient(90deg, #78add9, transparent);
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
  color: #172a3f;
  font-size: 26px;
  font-weight: 700;
}

.card-subtitle {
  margin-top: 5px;
  color: #7d8a96;
  font-size: 14px;
}

.login-button {
  width: 100%;
  margin-top: 8px;
  background: #1a6fb0;
  border-color: #1a6fb0;
}

.login-button:hover {
  background: #135d98;
  border-color: #135d98;
}

.form-hint {
  width: 100%;
  margin-top: 5px;
  color: #8a9bac;
  font-size: 11.5px;
  line-height: 1.5;
}

.auth-switch {
  margin-top: 16px;
  color: #6d8498;
  font-size: 13px;
  text-align: center;
}

.switch-link {
  padding: 0;
  border: 0;
  margin-left: 4px;
  color: #1a6fb0;
  background: none;
  font: inherit;
  font-weight: 600;
  cursor: pointer;
}

.switch-link:hover {
  color: #135d98;
  text-decoration: underline;
}

.demo-accounts {
  margin-top: 24px;
  padding: 12px 14px;
  border-radius: 9px;
  background: #f3f5f8;
  color: #626f7c;
  font-size: 13px;
  line-height: 1.8;
}

.demo-title {
  color: #3e4f61;
  font-weight: 600;
}

.demo-hint {
  margin-top: 4px;
  color: #8a939d;
  font-size: 12px;
}

.register-accounts {
  margin-top: 18px;
  background: #eef7ff;
  color: #385b79;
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
