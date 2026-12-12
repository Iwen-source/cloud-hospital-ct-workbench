<template>
  <div class="insight-card toolbox-card">
    <div class="card-title">临床工具</div>
    <div class="clinical-tool-palette">
      <section v-for="group in toolGroups" :key="group.title" class="tool-group">
        <strong>{{ group.title }}</strong>
        <div class="tool-grid">
          <el-button
            v-for="tool in group.tools"
            :key="tool.id"
            size="small"
            :type="toolStore.activeTool === tool.id ? 'primary' : 'default'"
            :plain="toolStore.activeTool !== tool.id"
            @click="toolStore.setActiveTool(tool.id)"
          >
            {{ tool.label }}
          </el-button>
        </div>
      </section>
    </div>
    <div class="tool-grid assistant-shortcuts">
      <el-button :icon="EditPen" @click="store.openAssistantPanel('medicalRecord')">病历</el-button>
      <el-button :icon="Service" @click="store.openAssistantPanel('chat')">问答</el-button>
      <el-button :icon="DataAnalysis" @click="store.openAssistantPanel('aiDiagnosis')">解释</el-button>
      <el-button :icon="Document" @click="store.openAssistantPanel('report')">报告</el-button>
    </div>
    <div class="history-box">
      <strong>工具状态</strong>
      <p>{{ toolStatus }}</p>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { DataAnalysis, Document, EditPen, Service } from '@element-plus/icons-vue'
import { useToolStore } from '../modules/tools/toolStore'
import { useWorkstationStore } from '../stores/workstation'

const store = useWorkstationStore()
const toolStore = useToolStore()

const toolGroups = [
  {
    title: '基础影像',
    tools: [
      { id: 'windowLevel', label: '窗宽窗位' },
      { id: 'panZoom', label: '缩放/平移' }
    ]
  },
  {
    title: '测量标注',
    tools: [
      { id: 'measureDistance', label: '距离' },
      { id: 'measureArea', label: '面积' },
      { id: 'huSampler', label: 'HU采样' },
      { id: 'annotation', label: '标注' }
    ]
  },
  { title: 'AI分析', tools: [{ id: 'aiOverlay', label: 'AI叠加' }] },
  { title: '对比分析', tools: [{ id: 'compare', label: '历史对比' }] },
  { title: 'MPR/3D', tools: [{ id: 'mpr', label: 'MPR/3D' }] },
  { title: '病灶管理', tools: [{ id: 'lesion', label: '病灶' }] }
]

const toolLabels = Object.fromEntries(toolGroups.flatMap((group) => group.tools.map((tool) => [tool.id, tool.label])))
const toolStatus = computed(() => {
  if (toolStore.activeTool) return `当前工具：${toolLabels[toolStore.activeTool] || toolStore.activeTool}`
  return store.statusText || '未激活工具'
})
</script>
