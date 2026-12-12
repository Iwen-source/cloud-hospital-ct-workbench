<template>
  <section class="settings-panel">
    <div class="settings-panel-header">
      <div>
        <h2>服务状态</h2>
        <p>查看工作站影像处理、AI 服务和数据保存状态。</p>
      </div>
      <el-button :loading="loading" @click="refresh">刷新</el-button>
    </div>

    <div class="status-grid">
      <article class="status-card">
        <strong>工作站页面</strong>
        <el-tag type="success">当前页面已运行</el-tag>
        <p>医生工作台已加载。</p>
      </article>
      <article class="status-card">
        <strong>业务服务</strong>
        <el-tag :type="tagType(settings.serviceStatus.backend)">{{ statusText(settings.serviceStatus.backend) }}</el-tag>
        <p>负责病历、报告和检查数据。</p>
      </article>
      <article class="status-card">
        <strong>影像处理服务</strong>
        <el-tag :type="tagType(settings.serviceStatus.python)">{{ statusText(settings.serviceStatus.python) }}</el-tag>
        <p>负责切片、重建、分割和伪影分析。</p>
      </article>
      <article class="status-card">
        <strong>AI 服务</strong>
        <el-tag :type="settings.aiStatus?.enabled ? 'success' : 'info'">
          {{ settings.aiStatus?.enabled ? '已配置' : '未配置' }}
        </el-tag>
        <p>当前服务：{{ settings.aiStatus?.provider || '未配置' }}</p>
        <p>当前模型：{{ settings.aiStatus?.model || '暂未启用' }}</p>
      </article>
      <article class="status-card">
        <strong>数据库</strong>
        <el-tag type="success">已用于病历工作台</el-tag>
        <p>用于保存病历、检查和报告工作流。</p>
      </article>
    </div>
  </section>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useSettingsStore } from '../../stores/settings'
import { useWorkstationStore } from '../../stores/workstation'

const settings = useSettingsStore()
const workstation = useWorkstationStore()
const loading = ref(false)

onMounted(refresh)

function tagType(status) {
  if (status === 'online') return 'success'
  if (status === 'offline') return 'danger'
  return 'info'
}

function statusText(status) {
  return status === 'online' ? '在线' : status === 'offline' ? '离线' : '检测中'
}

async function refresh() {
  loading.value = true
  try {
    await settings.refreshServiceStatus()
  } finally {
    loading.value = false
  }
}
</script>
