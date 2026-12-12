<template>
  <aside class="ai-panel smart-assistant-panel" :class="{ visible: store.assistantPanelVisible }">
    <div class="panel-header">
      <div>
        <strong>智能辅助</strong>
        <span>基于当前 CT 影像与结构化数据辅助医生判断和书写</span>
      </div>
      <el-button text :icon="Close" @click="store.closeRightPanel" />
    </div>
    <el-alert
      v-if="ai.configStatus && !ai.enabled"
      class="ai-alert"
      type="warning"
      show-icon
      title="AI 服务暂未启用，当前仅显示结构化分析结果。"
    />
    <el-tabs v-model="store.assistantPanelTab" class="smart-assistant-tabs" stretch>
      <el-tab-pane label="AI诊疗" name="aiDiagnosis">
        <AiAnalysisSummary />
      </el-tab-pane>
      <el-tab-pane label="病历" name="medicalRecord">
        <MedicalRecordTab />
      </el-tab-pane>
      <el-tab-pane label="报告" name="report">
        <ReportDraftTab />
      </el-tab-pane>
      <el-tab-pane label="问答" name="chat">
        <AiChatBox />
      </el-tab-pane>
    </el-tabs>
  </aside>
</template>

<script setup>
import { onMounted } from 'vue'
import { Close } from '@element-plus/icons-vue'
import { useAiAssistantStore } from '../stores/aiAssistant'
import { useWorkstationStore } from '../stores/workstation'
import MedicalRecordTab from './assistant/MedicalRecordTab.vue'
import ReportDraftTab from './assistant/ReportDraftTab.vue'
import AiAnalysisSummary from './AiAnalysisSummary.vue'
import AiChatBox from './AiChatBox.vue'

const store = useWorkstationStore()
const ai = useAiAssistantStore()

onMounted(() => {
  ai.loadConfigStatus().catch(() => {})
})
</script>
