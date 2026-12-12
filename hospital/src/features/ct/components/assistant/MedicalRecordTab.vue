<template>
  <div class="assistant-record-tab" v-loading="record.loading">
    <div class="record-tab-actions assistant-form-toolbar">
      <el-button size="small" :loading="record.drafting" @click="generateDraft">智慧诊疗AI生成草稿</el-button>
      <el-button size="small" @click="record.restore">恢复</el-button>
      <el-button size="small" @click="record.clear">清空</el-button>
      <el-button size="small">导出</el-button>
    </div>

    <el-form label-position="top" class="assistant-record-form structured-editor-form">
      <section class="form-section-card">
        <div class="form-section-title">
          <span></span>
          患者主诉与病史
          <small>临床背景</small>
        </div>
        <el-form-item label="主诉">
          <el-input v-model="record.record.chiefComplaint" type="textarea" :rows="2" placeholder="暂无真实患者主诉，可由医生补充" />
        </el-form-item>
        <el-form-item label="现病史">
          <el-input v-model="record.record.presentIllness" type="textarea" :rows="2" placeholder="暂无真实病史数据，可由医生补充" />
        </el-form-item>
        <el-form-item label="既往史">
          <el-input v-model="record.record.pastHistory" type="textarea" :rows="2" placeholder="既往史" />
        </el-form-item>
      </section>

      <section class="form-section-card">
        <div class="form-section-title">
          <span></span>
          影像分析内容
          <small>所见与印象</small>
        </div>
        <el-form-item label="影像所见">
          <el-input v-model="record.record.imagingFindings" type="textarea" :rows="4" />
        </el-form-item>
        <el-form-item label="影像诊断 / 初步印象">
          <el-input v-model="record.record.imagingImpression" type="textarea" :rows="3" />
        </el-form-item>
      </section>

      <section class="form-section-card">
        <div class="form-section-title">
          <span></span>
          诊断与处理建议
          <small>医生审核</small>
        </div>
        <el-form-item label="诊断结果">
          <el-input v-model="record.record.diagnosis" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="处理建议">
          <el-input v-model="record.record.recommendation" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="record.record.note" type="textarea" :rows="2" />
        </el-form-item>
      </section>
    </el-form>

    <section class="assistant-card">
      <div class="card-title">智慧诊疗AI</div>
      <div class="record-ai-actions compact">
        <el-button @click="insertAnalysis">插入 AI 诊疗摘要</el-button>
        <el-button @click="insertDisclaimer">插入免责声明</el-button>
        <el-button @click="polish">优化医学表述</el-button>
        <el-button @click="complete">关键词补全</el-button>
      </div>
    </section>

    <section class="assistant-card">
      <div class="card-title">常用模板</div>
      <div class="template-insert-list">
        <div v-for="template in record.templates" :key="template.id" class="template-insert-item">
          <strong>{{ template.templateName }}</strong>
          <span>{{ template.content }}</span>
          <div>
            <el-button size="small" native-type="button" @click="insertTemplate(template, 'imagingFindings')">所见</el-button>
            <el-button size="small" native-type="button" @click="insertTemplate(template, 'imagingImpression')">印象</el-button>
            <el-button size="small" native-type="button" @click="insertTemplate(template, 'recommendation')">建议</el-button>
            <el-button size="small" native-type="button" @click="insertTemplate(template, 'note')">备注</el-button>
          </div>
        </div>
      </div>
    </section>

    <section class="assistant-card">
      <div class="card-title">往期病历</div>
      <p class="muted-text">暂无历史病历</p>
    </section>

    <div class="assistant-sticky-actions assistant-bottom-actions">
      <el-alert type="warning" :closable="false" title="AI 生成内容需医生审核后保存。" />
      <el-button type="primary" :loading="record.saving" @click="save">保存草稿</el-button>
      <el-button :loading="record.saving" @click="submit">提交完成</el-button>
    </div>
  </div>
</template>

<script setup>
import { onMounted, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useAiAssistantStore } from '../../stores/aiAssistant'
import { useMedicalRecordStore } from '../../stores/medicalRecord'
import { useWorkstationStore } from '../../stores/workstation'

const store = useWorkstationStore()
const ai = useAiAssistantStore()
const record = useMedicalRecordStore()

async function loadRecord() {
  if (store.currentRecordContext) {
    record.loadFromWorkbenchContext(store.currentRecordContext)
    await record.loadTemplates()
    return
  }
  if (store.selectedCase?.id) {
    await record.load(store.selectedCase.id)
  }
}

async function generateDraft() {
  await record.generateDraft(store.buildAiPageContext())
  ElMessage.success('病历草稿已生成，保存前请医生审核')
}

async function save() {
  await record.save()
  ElMessage.success('病历草稿已保存')
}

async function submit() {
  await record.submitCompleted()
  ElMessage.success('病历报告已提交完成')
}

function insertAnalysis() {
  record.insertAnalysis(ai.analysis, 'imagingFindings')
}

function insertTemplate(template, target) {
  record.insertTemplate(template, target)
}

function insertDisclaimer() {
  record.record.note = [record.record.note, '以上内容包含 AI 辅助分析结果，仅供医生参考，最终诊断以医生审核为准。'].filter(Boolean).join('\n')
}

function polish() {
  record.record.note = [record.record.note, '智慧诊疗AI：已请求规范化表达，当前服务未配置时请医生手动审核润色。'].filter(Boolean).join('\n')
}

function complete() {
  record.record.note = [record.record.note, '关键词补全功能待接入真实智慧诊疗AI模型。'].filter(Boolean).join('\n')
}

watch(() => store.selectedCase?.id, loadRecord)
watch(() => store.currentRecord?.recordId, loadRecord)
onMounted(loadRecord)
</script>
