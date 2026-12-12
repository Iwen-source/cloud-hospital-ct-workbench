<template>
  <nav class="settings-sidebar">
    <button
      v-for="item in items"
      :key="item.key"
      type="button"
      class="settings-nav-item"
      :class="{ active: modelValue === item.key }"
      @click="$emit('update:modelValue', item.key)"
    >
      <el-icon><component :is="item.icon" /></el-icon>
      <span>{{ item.label }}</span>
    </button>
  </nav>
</template>

<script setup>
import { Connection, DataBoard, Files, InfoFilled, Lock, Picture } from '@element-plus/icons-vue'

defineProps({
  modelValue: {
    type: String,
    required: true
  }
})

defineEmits(['update:modelValue'])

const items = [
  { key: 'ai', label: 'AI 服务配置', icon: Connection },
  { key: 'display', label: '影像显示设置', icon: Picture },
  { key: 'status', label: '服务状态', icon: DataBoard },
  { key: 'templates', label: '病历与报告模板', icon: Files },
  { key: 'security', label: '数据与安全', icon: Lock },
  { key: 'system', label: '系统信息', icon: InfoFilled }
]
</script>
