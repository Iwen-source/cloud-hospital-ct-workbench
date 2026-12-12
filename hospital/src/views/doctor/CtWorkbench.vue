<template>
  <main class="ct-fullscreen-page">
    <CtWorkbenchApp>
      <template #header-context-action>
        <el-button class="ct-return-button" :icon="Back" @click="returnToHospital">
          返回云医院
        </el-button>
      </template>
    </CtWorkbenchApp>
  </main>
</template>

<script setup lang="ts">
import { Back } from '@element-plus/icons-vue'
import { useRoute, useRouter } from 'vue-router'
import CtWorkbenchApp from '@/features/ct/App.vue'
import '@/features/ct/style.css'
import '@/features/ct/styles/hospital-theme.css'

const route = useRoute()
const router = useRouter()

function returnToHospital() {
  const from = typeof route.query.from === 'string' ? route.query.from : ''
  if (from) {
    router.push(from)
    return
  }
  if (window.history.length > 1) {
    router.back()
    return
  }
  router.push('/check/manage')
}
</script>

<style scoped>
.ct-fullscreen-page {
  width: 100vw;
  height: 100vh;
  overflow: hidden;
  background: #f5f9fb;
}

.ct-return-button {
  height: 34px;
  padding: 0 12px;
  border-radius: 6px;
  font-size: 14px;
  font-weight: 500;
  --el-button-bg-color: #f0f9ff;
  --el-button-border-color: #90e0ef;
  --el-button-text-color: #0077b6;
  --el-button-hover-bg-color: #e0f7fc;
  --el-button-hover-border-color: #48cae4;
  --el-button-hover-text-color: #023e8a;
  --el-button-active-bg-color: #caf0f8;
  --el-button-active-border-color: #00b4d8;
  --el-button-active-text-color: #023e8a;
}
</style>
