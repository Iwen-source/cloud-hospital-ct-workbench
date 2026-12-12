<template>
  <section :class="['settings-panel', `scope-${scope}`]">
    <template v-if="scope === 'hospital'">
      <el-card shadow="hover" class="dashboard-card status-card">
        <div class="status-card-header">
          <div>
            <h3 class="section-title">当前 AI 服务</h3>
            <p class="section-subtitle">按云医院用途查看当前默认服务。</p>
          </div>
          <el-tag :type="settings.aiStatus?.enabled ? 'success' : 'info'" round>
            {{ settings.aiStatus?.enabled ? '已启用' : '未启用' }}
          </el-tag>
        </div>

        <div class="status-grid">
          <article
            v-for="item in purposeStatuses"
            :key="item.purpose"
            :class="['status-item', { configured: item.enabled, unconfigured: !item.enabled }]"
          >
            <div class="status-item-top">
              <span class="status-name">{{ item.label }}</span>
              <el-tag :type="item.enabled ? 'success' : 'info'" effect="light" size="small">
                {{ item.enabled ? '已配置' : '未配置' }}
              </el-tag>
            </div>
            <div class="status-main">
              {{ item.enabled ? item.provider : '当前未配置默认服务' }}
            </div>
            <div class="status-sub">
              {{ item.enabled ? item.model || '未设置模型' : item.message || '请先添加并启用可用 AI 服务。' }}
            </div>
          </article>
        </div>

        <el-alert
          v-if="settings.aiStatus?.warnings?.length"
          class="status-summary-alert"
          type="warning"
          :closable="false"
          show-icon
          :title="settings.aiStatus.warnings[0]"
        />
      </el-card>

      <el-card shadow="hover" class="dashboard-card list-card">
        <template #header>
          <div class="card-header">
            <div>
              <span>AI 服务列表</span>
              <p class="card-subtitle">统一管理导诊、排班、开药、智慧诊疗AI所使用的 AI API。</p>
            </div>
            <div class="header-actions">
              <el-button type="primary" :icon="Plus" @click="openDialog()">添加 AI 服务</el-button>
            </div>
          </div>
        </template>

        <el-table v-loading="settings.loading" :data="settings.aiProviders" class="provider-table" empty-text="暂无 AI 服务，请添加后使用">
          <el-table-column prop="name" label="服务名称" min-width="150" />
          <el-table-column prop="baseUrl" label="服务地址" min-width="230" show-overflow-tooltip />
          <el-table-column prop="model" label="模型名称" min-width="180" show-overflow-tooltip />
          <el-table-column label="用途" min-width="220">
            <template #default="{ row }">
              <div class="scope-tags">
                <el-tag v-for="scope in row.usageScopes" :key="scope" class="scope-tag" size="small" effect="plain">
                  {{ scopeLabel(scope) }}
                </el-tag>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="110" align="center">
            <template #default="{ row }">
              <el-tag :type="row.enabled ? 'success' : 'info'" effect="light">
                {{ row.enabled ? '已启用' : '未启用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="测试状态" width="140" align="center">
            <template #default="{ row }">
              <el-tooltip v-if="row.testMessage" :content="row.testMessage" placement="top">
                <el-tag :type="testStatusType(row)" class="test-status-tag" effect="light">
                  {{ testStatusLabel(row) }}
                </el-tag>
              </el-tooltip>
              <el-tag v-else type="info" class="test-status-tag" effect="light">未测试</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="访问密钥" width="150" align="center">
            <template #default="{ row }">
              <span class="masked-key">{{ row.apiKeyConfigured ? row.apiKeyMasked : '未配置' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="270" fixed="right">
            <template #default="{ row }">
              <div class="table-actions">
                <el-button text type="primary" :loading="testingId === row.id" @click="test(row)">测试</el-button>
                <el-button text @click="openDialog(row)">编辑</el-button>
                <el-button text :type="row.enabled ? 'warning' : 'success'" @click="toggleEnabled(row)">
                  {{ row.enabled ? '停用' : '启用' }}
                </el-button>
                <el-button text type="danger" @click="remove(row)">删除</el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>
      </el-card>

      <el-card shadow="hover" class="dashboard-card note-card">
        <div class="note-content">
          <strong>使用说明</strong>
          <p>每个用途只会启用一个默认 AI 服务；保存后立即生效，无需重启系统。</p>
        </div>
      </el-card>
    </template>

    <template v-else>
      <div class="settings-panel-header">
        <div>
          <h2>AI 服务配置</h2>
          <p>配置 CT 工作台内部使用的 AI 服务，仅用于影像诊疗、病历、报告、问答等 CT 相关用途。</p>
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
            <div class="scope-tags">
              <el-tag v-for="scope in row.usageScopes" :key="scope" class="scope-tag" size="small">
                {{ scopeLabel(scope) }}
              </el-tag>
            </div>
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
    </template>

    <AiProviderDialog v-model="dialogVisible" :provider="editingProvider" :scope="scope" />
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { useSettingsStore } from '../../stores/settings'
import AiProviderDialog from './AiProviderDialog.vue'

const props = defineProps({
  scope: {
    type: String,
    default: 'ct'
  }
})

const settings = useSettingsStore()
const dialogVisible = ref(false)
const editingProvider = ref(null)
const testingId = ref('')

onMounted(() => {
  settings.loadAiProviders({ scope: props.scope })
})

const purposeStatuses = computed(() => {
  const purposes = settings.aiStatus?.purposes || {}
  const visiblePurposes = props.scope === 'hospital'
    ? ['triage', 'schedule', 'prescription', 'hospital_record']
    : ['diagnosis', 'record', 'report', 'chat']
  return visiblePurposes.map((purpose) => ({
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
    chat: '问答',
    triage: '患者 AI 导诊',
    schedule: '管理员 AI 智能排班',
    prescription: '医生 AI 辅助开药',
    hospital_record: '智慧诊疗AI'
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
    const result = await settings.testAiProvider(row.id, props.scope)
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
    await settings.disableAiProvider(row.id, props.scope)
  } else {
    await settings.enableAiProvider(row.id, props.scope)
  }
}

async function remove(row) {
  await ElMessageBox.confirm(`确认删除 AI 服务「${row.name}」？该操作不可撤销。`, '删除确认', {
    confirmButtonText: '删除',
    cancelButtonText: '取消',
    type: 'warning',
    confirmButtonClass: 'el-button--danger'
  })
  await settings.deleteAiProvider(row.id, props.scope)
}
</script>

<style scoped>
.settings-panel {
  display: grid;
  gap: 16px;
}

.scope-hospital {
  gap: 18px;
}

.section-title {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
  color: var(--text-primary);
}

.section-subtitle {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--text-secondary);
}

.status-card-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  margin-bottom: 18px;
}

.status-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 14px;
}

.status-item {
  border: 1px solid var(--border-light);
  border-radius: 12px;
  padding: 16px;
  background: linear-gradient(180deg, #ffffff 0%, #f9fcfd 100%);
  min-height: 132px;
  display: grid;
  align-content: start;
  gap: 10px;
}

.status-item.configured {
  border-color: rgba(56, 161, 105, 0.2);
  background: linear-gradient(180deg, #ffffff 0%, #f4fbf7 100%);
}

.status-item.unconfigured {
  border-color: rgba(214, 158, 46, 0.16);
  background: linear-gradient(180deg, #ffffff 0%, #fffaf1 100%);
}

.status-item-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}

.status-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--text-primary);
}

.status-main {
  font-size: 15px;
  font-weight: 600;
  color: var(--text-primary);
  line-height: 1.5;
  overflow-wrap: anywhere;
}

.status-sub {
  font-size: 13px;
  line-height: 1.6;
  color: var(--text-secondary);
  overflow-wrap: anywhere;
}

.status-summary-alert {
  margin-top: 16px;
}

.list-card :deep(.el-card__body) {
  padding-top: 16px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
}

.card-subtitle {
  margin: 6px 0 0;
  font-size: 13px;
  font-weight: 400;
  color: var(--text-secondary);
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.scope-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.scope-tag {
  margin: 0;
}

.table-actions {
  display: flex;
  align-items: center;
  gap: 2px;
  flex-wrap: wrap;
}

.note-card :deep(.el-card__body) {
  padding: 16px 20px;
}

.note-content {
  display: grid;
  gap: 6px;
}

.note-content strong {
  font-size: 14px;
  color: var(--text-primary);
}

.note-content p {
  margin: 0;
  font-size: 13px;
  line-height: 1.6;
  color: var(--text-secondary);
}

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

@media (max-width: 960px) {
  .status-card-header,
  .card-header,
  .settings-panel-header {
    flex-direction: column;
    align-items: stretch;
  }

  .header-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
