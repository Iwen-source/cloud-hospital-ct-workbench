<template>
  <main class="workspace record-workspace">
    <section class="record-summary-panel">
      <div class="record-case-card">
        <div class="patient-avatar compact">
          <el-icon><Document /></el-icon>
        </div>
        <div>
          <strong>{{ store.selectedCase?.id || '未选择病例' }}</strong>
          <p>{{ store.selectedCase?.category || '-' }} / 头颅 CT</p>
        </div>
        <el-tag :type="record.record.aiGenerated ? 'warning' : 'info'">
          {{ record.record.aiGenerated ? '待医生审核' : '医生草稿' }}
        </el-tag>
      </div>

      <div class="record-left-card">
        <div class="card-title">当前影像 AI 摘要</div>
        <p>{{ ai.analysis?.summary || '暂无影像 AI 分析，返回影像工作台后可刷新分析。' }}</p>
        <div class="mini-findings">
          <span v-for="item in ai.analysis?.findings || []" :key="item.name">{{ item.name }}</span>
          <em v-if="!(ai.analysis?.findings || []).length">暂无结构化阳性发现</em>
        </div>
      </div>

      <HistoryRecordPanel />
    </section>

    <section class="record-editor-shell">
      <MedicalRecordEditor />
    </section>

    <RecordWritingAiPanel />
  </main>
</template>

<script setup>
import { onMounted, watch } from 'vue'
import { Document } from '@element-plus/icons-vue'
import { useAiAssistantStore } from '../../stores/aiAssistant'
import { useMedicalRecordStore } from '../../stores/medicalRecord'
import { useWorkstationStore } from '../../stores/workstation'
import MedicalRecordEditor from './MedicalRecordEditor.vue'
import HistoryRecordPanel from './HistoryRecordPanel.vue'
import RecordWritingAiPanel from './RecordWritingAiPanel.vue'

const store = useWorkstationStore()
const ai = useAiAssistantStore()
const record = useMedicalRecordStore()

async function loadRecord() {
  if (store.currentRecordContext) {
    record.loadFromWorkbenchContext(store.currentRecordContext)
    return
  }
  if (store.selectedCase?.id) {
    await record.load(store.selectedCase.id)
  }
}

watch(() => store.selectedCase?.id, loadRecord)
watch(() => store.currentRecord?.recordId, loadRecord)
onMounted(loadRecord)
</script>
