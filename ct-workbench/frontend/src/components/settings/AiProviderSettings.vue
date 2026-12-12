<template>
  <section class="settings-panel">
    <div class="settings-panel-header">
      <div>
        <h2>AI 服务配置</h2>
        <p>配置 AI 服务，用于辅助诊断、病历书写和报告生成。</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="openDialog()">添加 AI 服务</el-button>
    </div>

    <div class="source-strip purpose-source-strip">
      <div class="source-title">
        <strong>当前 AI 服务</strong>
        <el-tag :type="settings.aiStatus?.enabled ? 'success' : 'info'" round>
          {{ settings.aiStatus?.enabled ? '已启用' : '未启用' }}
        </el-tag>
      </div>
      <div class="purpose-source-grid">
        <div v-for="item in purposeStatuses" :key="item.purpose" class="purpose-source-item">
          <span class="purpose-label">{{ item.label }}</span>
          <span class="purpose-provider">{{ item.enabled ? `${item.provider} / ${item.model}` : item.message || '未配置' }}</span>
        </div>
      </div>
    </div>

    <el-alert
      v-for="warning in settings.aiStatus?.warnings || []"
      :key="warning"
      class="provider-warning"
      type="warning"
      :title="warning"
      show-icon
      :closable="false"
    />

    <el-table v-loading="settings.loading" :data="settings.aiProviders" class="provider-table" empty-text="暂无 AI 服务，请添加后使用">
      <el-table-column prop="name" label="服务名称" min-width="150" />
      <el-table-column prop="baseUrl" label="服务地址" min-width="230" show-overflow-tooltip />
      <el-table-column prop="model" label="模型名称" min-width="180" show-overflow-tooltip />
      <el-table-column label="用途" min-width="190">
        <template #default="{ row }">
          <el-tag v-for="scope in row.usageScopes" :key="scope" class="scope-tag" size="small">
            {{ scopeLabel(scope) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="130">
        <template #default="{ row }">
          <el-tag :type="row.enabled ? 'success' : 'info'">{{ row.enabled ? '已启用' : '未启用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="测试状态" width="160">
        <template #default="{ row }">
          <el-tooltip v-if="row.testMessage" :content="row.testMessage" placement="top">
            <el-tag :type="testStatusType(row)" class="test-status-tag">
              {{ testStatusLabel(row) }}
            </el-tag>
          </el-tooltip>
          <el-tag v-else type="info" class="test-status-tag">未测试</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="访问密钥" width="140">
        <template #default="{ row }">
          <span class="masked-key">{{ row.apiKeyConfigured ? row.apiKeyMasked : '未配置' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="260" fixed="right">
        <template #default="{ row }">
          <el-button text type="primary" :loading="testingId === row.id" @click="test(row)">测试</el-button>
          <el-button text @click="openDialog(row)">编辑</el-button>
          <el-button text :type="row.enabled ? 'warning' : 'success'" @click="toggleEnabled(row)">
            {{ row.enabled ? '停用' : '启用' }}
          </el-button>
          <el-button text type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="settings-note">
      <strong>使用说明</strong>
      <p>每个用途只会启用一个默认 AI 服务；保存后立即生效，无需重启系统。</p>
    </div>

    <AiProviderDialog v-model="dialogVisible" :provider="editingProvider" />
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { useSettingsStore } from '../../stores/settings'
import AiProviderDialog from './AiProviderDialog.vue'

const settings = useSettingsStore()
const dialogVisible = ref(false)
const editingProvider = ref(null)
const testingId = ref('')

onMounted(() => {
  settings.loadAiProviders()
})

const purposeStatuses = computed(() => {
  const purposes = settings.aiStatus?.purposes || {}
  return ['diagnosis', 'chat', 'record', 'report'].map((purpose) => ({
    purpose,
    label: scopeLabel(purpose),
    enabled: Boolean(purposes[purpose]?.enabled),
    provider: purposes[purpose]?.provider || '',
    model: purposes[purpose]?.model || '',
    message: purposes[purpose]?.message || ''
  }))
})

function openDialog(provider = null) {
  editingProvider.value = provider
  dialogVisible.value = true
}

function scopeLabel(scope) {
  return {
    diagnosis: 'AI诊疗',
    record: '病历',
    report: '报告',
    chat: '问答'
  }[scope] || scope
}

function testStatusLabel(row) {
  if (row.testStatus === 'SUCCESS') return '测试成功'
  if (row.testStatus === 'FAILED') return row.testStatusCode ? `失败 ${row.testStatusCode}` : '测试失败'
  return '未测试'
}

function testStatusType(row) {
  if (row.testStatus === 'SUCCESS') return 'success'
  if (row.testStatus === 'FAILED') return 'danger'
  return 'info'
}

async function test(row) {
  if (testingId.value) return
  testingId.value = row.id
  try {
    const result = await settings.testAiProvider(row.id)
    if (result.success) {
      ElMessage.success(result.durationMs ? `${result.message}（${result.durationMs} ms）` : result.message)
    } else {
      ElMessage.error(result.message)
    }
  } finally {
    testingId.value = ''
  }
}

async function toggleEnabled(row) {
  if (row.enabled) {
    await settings.disableAiProvider(row.id)
  } else {
    await settings.enableAiProvider(row.id)
  }
}

async function remove(row) {
  await ElMessageBox.confirm(`确认删除 AI 服务「${row.name}」？该操作不可撤销。`, '删除确认', {
    confirmButtonText: '删除',
    cancelButtonText: '取消',
    type: 'warning',
    confirmButtonClass: 'el-button--danger'
  })
  await settings.deleteAiProvider(row.id)
}
</script>

<style scoped>
.purpose-source-strip {
  display: grid;
  gap: 10px;
}

.source-title {
  display: flex;
  align-items: center;
  gap: 10px;
}

.purpose-source-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 8px;
}

.purpose-source-item {
  display: grid;
  gap: 2px;
}

.purpose-label {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}

.purpose-provider {
  color: var(--el-text-color-primary);
  font-size: 13px;
  overflow-wrap: anywhere;
}

.provider-warning {
  margin-bottom: 12px;
}

.test-status-tag {
  max-width: 120px;
}
</style>
