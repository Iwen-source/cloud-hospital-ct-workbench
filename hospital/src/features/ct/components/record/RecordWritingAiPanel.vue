<template>
  <aside class="record-ai-panel">
    <div class="panel-header">
      <div>
        <strong>智慧诊疗AI</strong>
        <span>{{ ai.enabled ? `当前服务：${ai.modelName}` : 'AI 服务暂未启用，仅提供结构化草稿' }}</span>
      </div>
    </div>

    <div class="record-ai-actions">
      <el-button :loading="record.drafting" @click="generateDraft">智慧诊疗AI生成草稿</el-button>
      <el-button @click="insertAnalysis">插入影像 AI 摘要</el-button>
      <el-button @click="polish">优化医学表述</el-button>
      <el-button @click="complete">根据关键词补全</el-button>
    </div>

    <section class="record-ai-card">
      <div class="card-title">常用模板</div>
      <RecordTemplateLibrary :templates="record.templates" @insert="insertTemplate" />
    </section>

    <section class="record-ai-card">
      <div class="card-title">写作提示</div>
      <p>智慧诊疗AI只辅助生成可审核文本，不独立判断疾病，不补造未提供的病史、症状或体征。</p>
      <el-alert type="warning" :closable="false" title="AI 生成内容必须由医生审核后保存。" />
    </section>
  </aside>
</template>

<script setup>
import { ElMessage } from 'element-plus'
import { useAiAssistantStore } from '../../stores/aiAssistant'
import { useMedicalRecordStore } from '../../stores/medicalRecord'
import { useWorkstationStore } from '../../stores/workstation'
import RecordTemplateLibrary from './RecordTemplateLibrary.vue'

const store = useWorkstationStore()
const ai = useAiAssistantStore()
const record = useMedicalRecordStore()

async function generateDraft() {
  await record.generateDraft(store.buildAiPageContext())
  ElMessage.success('病历草稿已生成，保存前请医生审核')
}

function insertAnalysis() {
  record.insertAnalysis(ai.analysis)
  ElMessage.success('已插入影像 AI 摘要')
}

function insertTemplate(template) {
  const target = template.templateType === 'recommendation' ? 'recommendation' : 'imagingFindings'
  record.insertTemplate(template, target)
}

function polish() {
  record.record.note = [record.record.note, '请医生结合当前影像所见进一步规范表述。'].filter(Boolean).join('\n')
}

function complete() {
  record.record.note = [record.record.note, '请医生根据关键词补充主诉、现病史和影像印象。'].filter(Boolean).join('\n')
}
</script>
