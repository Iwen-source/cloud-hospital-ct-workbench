<template>
  <div class="medical-record" v-loading="record.loading">
    <div class="record-status">
      <el-tag :type="record.record.aiGenerated ? 'warning' : 'info'">
        {{ record.record.aiGenerated ? '待医生审核' : '医生草稿' }}
      </el-tag>
      <el-button size="small" :loading="record.drafting" @click="generateDraft">智慧诊疗AI生成草稿</el-button>
    </div>

    <RecordTemplateButtons :templates="record.templates" @insert="(template) => record.insertTemplate(template)" />

    <el-form label-position="top" class="record-form">
      <el-form-item label="主诉">
        <el-input v-model="record.record.chiefComplaint" type="textarea" :rows="2" />
      </el-form-item>
      <el-form-item label="现病史">
        <el-input v-model="record.record.presentIllness" type="textarea" :rows="2" />
      </el-form-item>
      <el-form-item label="影像所见">
        <el-input v-model="record.record.imagingFindings" type="textarea" :rows="4" />
      </el-form-item>
      <el-form-item label="影像诊断 / 初步印象">
        <el-input v-model="record.record.imagingImpression" type="textarea" :rows="3" />
      </el-form-item>
      <el-form-item label="处理建议">
        <el-input v-model="record.record.recommendation" type="textarea" :rows="3" />
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="record.record.note" type="textarea" :rows="2" />
      </el-form-item>
    </el-form>

    <div class="record-actions">
      <el-button @click="record.restore">恢复</el-button>
      <el-button @click="record.clear">清空</el-button>
      <el-button type="primary" :loading="record.saving" @click="save">保存草稿</el-button>
    </div>
  </div>
</template>

<script setup>
import { onMounted, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useMedicalRecordStore } from '../stores/medicalRecord'
import { useWorkstationStore } from '../stores/workstation'
import RecordTemplateButtons from './RecordTemplateButtons.vue'

const store = useWorkstationStore()
const record = useMedicalRecordStore()

async function loadCurrent() {
  if (store.selectedCase?.id) {
    await record.load(store.selectedCase.id)
  }
}

async function generateDraft() {
  await record.generateDraft(store.buildAiPageContext())
  ElMessage.success('智慧诊疗AI草稿已生成，保存前请医生审核')
}

async function save() {
  await record.save()
  ElMessage.success('病历草稿已保存')
}

watch(() => store.selectedCase?.id, loadCurrent)
onMounted(loadCurrent)
</script>
