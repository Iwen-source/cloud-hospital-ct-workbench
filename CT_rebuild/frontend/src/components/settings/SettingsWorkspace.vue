<template>
  <main class="workspace settings-workspace">
    <section class="settings-hero">
      <div>
        <h1>系统设置</h1>
        <p>管理 CT 工作台、AI 服务、影像显示和模板配置。</p>
      </div>
    </section>

    <section class="settings-layout">
      <SettingsSidebar v-model="settings.activeSettingsTab" />
      <div class="settings-content">
        <AiProviderSettings v-if="settings.activeSettingsTab === 'ai'" />
        <ImageDisplaySettings v-else-if="settings.activeSettingsTab === 'display'" />
        <ServiceStatusSettings v-else-if="settings.activeSettingsTab === 'status'" />
        <TemplateSettings v-else-if="settings.activeSettingsTab === 'templates'" />
        <DataSecuritySettings v-else-if="settings.activeSettingsTab === 'security'" />
        <SystemInfoSettings v-else />
      </div>
    </section>
  </main>
</template>

<script setup>
import { useSettingsStore } from '../../stores/settings'
import AiProviderSettings from './AiProviderSettings.vue'
import DataSecuritySettings from './DataSecuritySettings.vue'
import ImageDisplaySettings from './ImageDisplaySettings.vue'
import ServiceStatusSettings from './ServiceStatusSettings.vue'
import SettingsSidebar from './SettingsSidebar.vue'
import SystemInfoSettings from './SystemInfoSettings.vue'
import TemplateSettings from './TemplateSettings.vue'

const settings = useSettingsStore()
</script>
