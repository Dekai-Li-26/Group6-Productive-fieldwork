<script setup>
import { RouterLink, RouterView } from 'vue-router'
</script>

<template>
  <header>
    <nav>
      <b>课堂工作台</b>
      <RouterLink to="/todos" active-class="on">待办事项</RouterLink>
      <RouterLink to="/books" active-class="on">图书管理</RouterLink>
      <RouterLink to="/chat" active-class="on">课程问答</RouterLink>
    </nav>
  </header>
  <main>
    <RouterView />
  </main>
</template>
