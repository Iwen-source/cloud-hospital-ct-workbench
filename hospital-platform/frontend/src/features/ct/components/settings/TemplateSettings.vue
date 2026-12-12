<template>
  <section class="settings-panel">
    <div class="settings-panel-header">
      <div>
        <h2>病历与报告模板</h2>
        <p>维护常用病历和报告片段，便于医生快速插入并审核。</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="editTemplate()">新增模板</el-button>
    </div>

    <el-table :data="templates" empty-text="暂无模板">
      <el-table-column prop="name" label="模板名称" min-width="160" />
      <el-table-column label="类型" min-width="150">
        <template #default="{ row }">{{ typeLabel(row.type) }}</template>
      </el-table-column>
      <el-table-column prop="content" label="内容" min-width="320" show-overflow-tooltip />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-switch v-model="row.enabled" @change="persist" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="150">
        <template #default="{ row }">
          <el-button text type="primary" @click="editTemplate(row)">编辑</el-button>
          <el-button text type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" title="模板编辑" width="620px">
      <el-form label-position="top" :model="form">
        <el-form-item label="模板名称">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="模板类型">
          <el-select v-model="form.type">
            <el-option v-for="item in typeOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="模板内容">
          <el-input v-model="form.content" type="textarea" :rows="5" />
        </el-form-item>
        <el-form-item label="启用状态">
          <el-switch v-model="form.enabled" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveTemplate">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { useSettingsStore } from '../../stores/settings'

const settings = useSettingsStore()
const templates = ref(settings.templates.map((item) => ({ ...item })))
const dialogVisible = ref(false)
const editingId = ref('')
const form = reactive({ id: '', name: '', type: 'record_findings', content: '', enabled: true })

const typeOptions = [
  { value: 'record_findings', label: '病历：影像所见' },
  { value: 'record_impression', label: '病历：初步印象' },
  { value: 'record_advice', label: '病历：处理建议' },
  { value: 'report_method', label: '报告：检查方式' },
  { value: 'report_findings', label: '报告：影像所见' },
  { value: 'report_diagnosis', label: '报告：影像诊断' },
  { value: 'common_disclaimer', label: '通用：免责声明' }
]

function typeLabel(value) {
  return typeOptions.find((item) => item.value === value)?.label || value
}

function editTemplate(row) {
  editingId.value = row?.id || ''
  Object.assign(form, row ? { ...row } : {
    id: '',
    name: '',
    type: 'record_findings',
    content: '',
    enabled: true
  })
  dialogVisible.value = true
}

function saveTemplate() {
  const item = { ...form, id: editingId.value || `template-${Date.now()}` }
  if (editingId.value) {
    templates.value = templates.value.map((template) => template.id === editingId.value ? item : template)
  } else {
    templates.value = [item, ...templates.value]
  }
  persist()
  dialogVisible.value = false
}

async function remove(row) {
  await ElMessageBox.confirm(`确认删除模板「${row.name}」？`, '删除确认', {
    confirmButtonText: '删除',
    cancelButtonText: '取消',
    type: 'warning',
    confirmButtonClass: 'el-button--danger'
  })
  templates.value = templates.value.filter((item) => item.id !== row.id)
  persist()
}

function persist() {
  settings.saveTemplates(templates.value)
}
</script>
