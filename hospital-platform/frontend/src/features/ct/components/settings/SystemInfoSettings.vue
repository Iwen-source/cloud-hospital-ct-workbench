<template>
  <section class="settings-panel narrow">
    <div class="settings-panel-header">
      <div>
        <h2>系统信息</h2>
        <p>查看当前 CT 智能影像工作台运行信息。</p>
      </div>
    </div>

    <dl class="info-list">
      <div><dt>系统名称</dt><dd>CT 智能影像工作台</dd></div>
      <div><dt>页面版本</dt><dd>0.1.0</dd></div>
      <div><dt>业务服务版本</dt><dd>0.1.0</dd></div>
      <div><dt>影像处理服务</dt><dd>{{ workstation.pythonReady ? '正常' : '未连接' }}</dd></div>
      <div><dt>当前影像库</dt><dd>示例影像库</dd></div>
      <div><dt>当前运行模式</dt><dd>{{ mode }}</dd></div>
      <div><dt>接口文档</dt><dd>管理员可在后端服务中查看</dd></div>
      <div><dt>构建时间</dt><dd>{{ buildTime }}</dd></div>
    </dl>
  </section>
</template>

<script setup>
import { computed } from 'vue'
import { useWorkstationStore } from '../../stores/workstation'

const workstation = useWorkstationStore()
const mode = computed(() => import.meta.env.MODE === 'production' ? '正式运行' : '维护模式')
const buildTime = new Date().toLocaleString()
</script>
