<template>
  <div class="medical-record-editor" v-loading="record.loading">
    <div class="record-editor-header">
      <div>
        <h2>病历工作台</h2>
        <p>编辑影像所见、初步印象和处理建议，保存前请医生审核 AI 生成内容。</p>
      </div>
      <div class="record-actions">
        <el-button @click="record.restore">恢复</el-button>
        <el-button @click="record.clear">清空</el-button>
        <el-button>导出</el-button>
        <el-button type="primary" :loading="record.saving" @click="save">保存草稿</el-button>
        <el-button :loading="record.saving" @click="submit">提交完成</el-button>
      </div>
    </div>

    <el-form label-position="top" class="record-form-grid">
      <el-form-item label="主诉">
        <el-input v-model="record.record.chiefComplaint" type="textarea" :rows="2" placeholder="暂无真实患者主诉，可由医生补充" />
      </el-form-item>
      <el-form-item label="现病史">
        <el-input v-model="record.record.presentIllness" type="textarea" :rows="2" placeholder="暂无真实病史数据，可由医生补充" />
      </el-form-item>
      <el-form-item label="既往史">
        <el-input v-model="record.record.pastHistory" type="textarea" :rows="2" />
      </el-form-item>
      <el-form-item label="影像所见">
        <el-input v-model="record.record.imagingFindings" type="textarea" :rows="7" />
      </el-form-item>
      <el-form-item label="影像诊断 / 初步印象">
        <el-input v-model="record.record.imagingImpression" type="textarea" :rows="5" />
      </el-form-item>
      <el-form-item label="诊断结果">
        <el-input v-model="record.record.diagnosis" type="textarea" :rows="3" />
      </el-form-item>
      <el-form-item label="处理建议">
        <el-input v-model="record.record.recommendation" type="textarea" :rows="4" />
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="record.record.note" type="textarea" :rows="3" />
      </el-form-item>
    </el-form>
  </div>
</template>

<script setup>
import { ElMessage } from 'element-plus'
import { useMedicalRecordStore } from '../../stores/medicalRecord'

const record = useMedicalRecordStore()

async function save() {
  await record.save()
  ElMessage.success('病历草稿已保存')
}

async function submit() {
  await record.submitCompleted()
  ElMessage.success('病历报告已提交完成')
}
</script>
