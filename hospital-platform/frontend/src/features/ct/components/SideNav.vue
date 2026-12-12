<template>
  <aside class="side-nav" :class="{ collapsed: store.navCollapsed }">
    <el-tooltip
      v-for="item in items"
      :key="item.key"
      :content="item.label"
      placement="right"
      :disabled="!store.navCollapsed"
    >
      <button
        class="nav-item"
        :class="{
          active: item.module && store.activeModule === item.module,
          opened: item.panelTab && store.assistantPanelVisible && store.assistantPanelTab === item.panelTab
        }"
        type="button"
        @click="handleClick(item)"
      >
        <el-icon><component :is="item.icon" /></el-icon>
        <span>{{ item.label }}</span>
        <i v-if="item.panelTab && store.assistantPanelVisible && store.assistantPanelTab === item.panelTab" class="opened-dot"></i>
      </button>
    </el-tooltip>
    <button class="nav-item nav-collapse" type="button" @click="store.toggleNavCollapsed">
      <el-icon><Fold /></el-icon>
      <span>{{ store.navCollapsed ? '展开' : '收起' }}</span>
    </button>
  </aside>
</template>

<script setup>
import { ref } from 'vue'
import {
  Cpu,
  DataAnalysis,
  Document,
  Files,
  Fold,
  Histogram,
  Monitor,
  Setting,
  Tools,
  User
} from '@element-plus/icons-vue'
import { useWorkstationStore } from '../stores/workstation'

const store = useWorkstationStore()
const switching = ref(false)

const items = [
  { key: 'workbench', module: 'workspace', label: '工作台', icon: Monitor },
  { key: 'imaging', module: 'imaging', label: '影像', icon: Histogram },
  { key: 'patient', module: 'patient', label: '患者', icon: User },
  { key: 'study', module: 'study', label: '检查', icon: Files },
  { key: 'record', label: '病历', icon: Document, panelTab: 'medicalRecord' },
  { key: 'ai', label: 'AI诊疗', icon: Cpu, panelTab: 'aiDiagnosis' },
  { key: 'tools', module: 'tools', label: '工具', icon: Tools },
  { key: 'stats', module: 'stats', label: '统计', icon: DataAnalysis },
  { key: 'settings', module: 'settings', label: '设置', icon: Setting }
]

function handleClick(item) {
  if (switching.value) return
  if (item.panelTab && store.assistantPanelVisible && store.assistantPanelTab === item.panelTab) {
    store.toggleAssistantPanel(item.panelTab)
    return
  }
  if (item.module && store.activeModule === item.module) return
  switching.value = true
  window.setTimeout(() => {
    switching.value = false
  }, 180)
  if (item.panelTab) {
    store.toggleAssistantPanel(item.panelTab)
    return
  }
  if (item.module) {
    store.setActiveModule(item.module)
  }
}
</script>
