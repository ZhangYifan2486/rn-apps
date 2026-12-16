<script setup>
import { useCounterStore } from '@/stores/counter'

const counter = useCounterStore()
</script>

<template>
  <section class="home">
    <h2>首页</h2>
    <p>项目已初始化完成，基于 Vite + Vue3 + Vue Router + Pinia。</p>
    <div class="card">
      <p>Pinia 计数器示例：{{ counter.count }}（双倍：{{ counter.doubleCount }}）</p>
      <button @click="counter.increment">+1</button>
    </div>
  </section>
</template>

<style scoped>
.home h2 {
  margin-bottom: 12px;
}
.card {
  margin-top: 16px;
  padding: 20px;
  background: #fff;
  border-radius: 8px;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
  max-width: 400px;
}
button {
  margin-top: 12px;
  padding: 6px 16px;
  background: #409eff;
  color: #fff;
  border: none;
  border-radius: 4px;
  cursor: pointer;
}
button:hover {
  background: #66b1ff;
}
</style>
