<template>
  <header class="app-header">
    <div class="header-left">
      <div class="header-brand">
        <span class="logo-mark">CT</span>
        <div>
          <strong>CT 智能影像工作台</strong>
          <small>{{ store.pythonReady ? '影像服务正常' : '影像服务未连接' }}</small>
        </div>
      </div>

      <div v-if="$slots.contextAction" class="header-context-action">
        <slot name="contextAction" />
      </div>
    </div>

    <div class="current-record-strip">
      <template v-if="store.currentRecord">
        <span
          v-for="item in caseSummaryItems"
          :key="item.key"
          :class="['case-summary__item', `case-summary__item--${item.key}`, { 'case-summary__item--primary': item.primary }]"
        >
          <span class="case-summary__label">{{ item.label }}：</span>
          <el-tooltip :content="item.value" placement="bottom" :disabled="!item.tooltip">
            <span class="case-summary__value" :title="item.value">{{ item.value }}</span>
          </el-tooltip>
        </span>
        <el-tag size="small">{{ store.currentRecord.status }}</el-tag>
      </template>
      <el-select
        v-else
        class="case-select"
        :model-value="store.selectedCase?.id"
        filterable
        placeholder="选择检查号"
        @change="selectCase"
      >
        <el-option v-for="item in store.cases" :key="item.id" :label="item.id" :value="item.id" />
      </el-select>
    </div>

    <div class="header-actions">
      <el-button :type="store.assistantPanelVisible && store.assistantPanelTab === 'aiDiagnosis' ? 'primary' : 'default'" :icon="Service" title="AI诊疗" @click="store.toggleAssistantPanel('aiDiagnosis')">
        <span class="action-label">AI诊疗</span>
      </el-button>
      <el-button text :icon="Bell" title="消息"><span class="action-label">消息</span></el-button>
      <el-button text :icon="QuestionFilled" title="帮助"><span class="action-label">帮助</span></el-button>
      <el-button text :icon="Setting" title="设置" @click="store.setActiveModule('settings')"><span class="action-label">设置</span></el-button>
      <div class="doctor-profile">
        <span>张医生</span>
        <i></i>
      </div>
    </div>
  </header>
</template>

<script setup>
import { computed } from 'vue'
import { Bell, QuestionFilled, Service, Setting } from '@element-plus/icons-vue'
import { ElMessageBox } from 'element-plus'
import { useMedicalRecordStore } from '../stores/medicalRecord'
import { useWorkstationStore } from '../stores/workstation'

const store = useWorkstationStore()
const record = useMedicalRecordStore()

const caseSummaryItems = computed(() => {
  if (!store.currentRecord) return []
  return [
    { key: 'record', label: '病历号', value: `MR${store.currentRecord.recordId || '-'}`, primary: true },
    { key: 'patient', label: '患者', value: safeText(store.currentRecord.patientName) },
    { key: 'exam', label: '检查', value: safeText(store.currentExamOrder?.itemName || store.currentStudy?.studyDescription) },
    { key: 'part', label: '部位', value: safeText(store.currentStudy?.bodyPart || store.currentExamOrder?.examPosition) },
    { key: 'time', label: '时间', value: safeText(store.currentStudy?.studyDate) }
  ].map(item => ({
    ...item,
    tooltip: String(item.value || '').length > (item.primary ? 18 : 8)
  }))
})

function safeText(value) {
  const text = String(value || '').trim()
  return text && text !== 'null' && text !== 'undefined' ? text : '未填写'
}

async function selectCase(caseId) {
  if (record.isDirty) {
    await ElMessageBox.confirm('当前病历草稿有未保存内容，切换病例前请确认是否继续。', '切换病例', {
      type: 'warning',
      confirmButtonText: '继续切换',
      cancelButtonText: '取消'
    })
  }
  await store.selectCaseDebounced(caseId)
}
</script>
