import { createRouter, createWebHistory } from 'vue-router'
import TodoView from '../views/TodoView.vue'
import BookView from '../views/BookView.vue'
import ChatView from '../views/ChatView.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/todos' },
    { path: '/todos', component: TodoView, meta: { title: '待办事项' } },
    { path: '/books', component: BookView, meta: { title: '图书管理' } },
    { path: '/chat', component: ChatView, meta: { title: '课程问答' } },
  ],
})

export default router
