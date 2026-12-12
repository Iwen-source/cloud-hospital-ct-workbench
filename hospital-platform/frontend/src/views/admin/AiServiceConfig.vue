<template>
  <section class="admin-ai-page">
    <div class="page-header">
      <div>
        <h2 class="page-title">AI 服务配置</h2>
        <p class="page-subtitle">统一配置云医院系统使用的 AI 服务。</p>
      </div>
    </div>

    <AiProviderSettings scope="hospital" />
  </section>
</template>

<script setup>
import { onMounted } from 'vue'
import AiProviderSettings from '../../features/ct/components/settings/AiProviderSettings.vue'
import { useSettingsStore } from '../../features/ct/stores/settings'

const settings = useSettingsStore()

onMounted(() => {
  settings.setActiveTab('ai')
})
</script>

<style scoped>
.admin-ai-page {
  display: grid;
  gap: 18px;
}

.page-header {
  display: flex;
  align-items: center;
  gap: 12px;
}

.page-title {
  margin: 0;
}

.page-subtitle {
  margin: 10px 0 0;
  font-size: 14px;
  line-height: 1.6;
  color: var(--el-text-color-secondary);
}
</style>
