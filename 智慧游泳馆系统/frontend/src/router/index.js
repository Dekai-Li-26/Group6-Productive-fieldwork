import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '../stores/user'
import { homePathForRole } from '../constants'
import LoginView from '../views/LoginView.vue'
import MainLayout from '../layouts/MainLayout.vue'
import AdminHomeView from '../views/AdminHomeView.vue'
import BookingView from '../views/BookingView.vue'
import StaffView from '../views/StaffView.vue'
import LogisticsView from '../views/LogisticsView.vue'
import AssistantView from '../views/AssistantView.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'Login',
      component: LoginView,
      meta: { public: true, title: '登录' },
    },
    {
      path: '/',
      component: MainLayout,
      redirect: '/login',
      children: [
        {
          path: 'admin',
          name: 'AdminHome',
          component: AdminHomeView,
          meta: { title: '管理首页', requiresAdmin: true },
        },
        {
          path: 'booking',
          name: 'Booking',
          component: BookingView,
          meta: { title: '泳池预约' },
        },
        {
          path: 'staff',
          name: 'Staff',
          component: StaffView,
          meta: { title: '教练/救生员', requiresAdmin: true },
        },
        {
          path: 'logistics',
          name: 'Logistics',
          component: LogisticsView,
          meta: { title: '后勤管理', requiresAdmin: true },
        },
        {
          path: 'assistant',
          name: 'Assistant',
          component: AssistantView,
          meta: { title: 'AI 助手' },
        },
      ],
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/',
    },
  ],
})

router.beforeEach(async (to) => {
  const store = useUserStore()
  const user = await store.ensureLoaded()

  if (to.meta.public) {
    if (to.name === 'Login' && user) {
      return homePathForRole(user.role)
    }
    return true
  }

  if (!user) {
    return { name: 'Login', query: { redirect: to.fullPath } }
  }

  if (to.meta.requiresAdmin && user.role !== 'ADMIN') {
    ElMessage.warning('该功能仅管理员可用')
    return homePathForRole(user.role)
  }

  return true
})

export default router
