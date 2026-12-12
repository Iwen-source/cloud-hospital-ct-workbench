<template>
  <el-dialog
    :model-value="modelValue"
    :title="provider ? '编辑 AI 服务' : '添加 AI 服务'"
    width="680px"
    class="ai-provider-dialog"
    @close="emit('update:modelValue', false)"
  >
    <div class="template-row">
      <el-button size="small" @click="applyTemplate('openaiCompatible')">OpenAI Compatible</el-button>
      <el-button size="small" @click="applyTemplate('ollama')">本机服务</el-button>
      <el-button size="small" @click="applyTemplate('custom')">自定义服务</el-button>
    </div>

    <el-form label-position="top" :model="form" class="settings-form">
      <el-form-item label="服务类型">
        <el-select v-model="form.type">
          <el-option label="OpenAI Compatible" value="openai-compatible" />
          <el-option label="OpenAI" value="openai" />
          <el-option label="本机服务" value="ollama-local" />
          <el-option label="其他服务" value="other" />
        </el-select>
      </el-form-item>

      <div class="form-grid two">
        <el-form-item label="服务名称">
          <el-input v-model="form.name" placeholder="OpenAI Compatible" />
        </el-form-item>
        <el-form-item label="模型名称">
          <el-input v-model="form.model" placeholder="gpt-4o-mini" />
        </el-form-item>
      </div>

      <el-form-item label="服务地址">
        <el-input v-model="form.baseUrl" placeholder="https://api.openai.com/v1" />
        <p class="form-help">填写服务入口地址即可。</p>
      </el-form-item>

      <el-form-item label="访问密钥">
        <div v-if="provider && !replaceApiKey" class="masked-key-row">
          <el-input :model-value="provider.apiKeyMasked || '未配置'" disabled />
          <el-button @click="replaceApiKey = true">替换密钥</el-button>
        </div>
        <el-input
          v-else
          v-model="form.apiKey"
          :type="showKey ? 'text' : 'password'"
          placeholder="请输入访问密钥"
          autocomplete="new-password"
        >
          <template #append>
            <el-button @click="showKey = !showKey">{{ showKey ? '隐藏' : '显示' }}</el-button>
          </template>
        </el-input>
      </el-form-item>

      <el-form-item label="用途">
        <el-checkbox-group v-model="form.usageScopes">
          <template v-if="scope === 'hospital'">
            <el-checkbox label="triage">患者 AI 导诊</el-checkbox>
            <el-checkbox label="schedule">管理员 AI 智能排班</el-checkbox>
            <el-checkbox label="prescription">医生 AI 辅助开药</el-checkbox>
            <el-checkbox label="hospital_record">智慧诊疗AI</el-checkbox>
          </template>
          <template v-else>
            <el-checkbox label="diagnosis">AI诊疗</el-checkbox>
            <el-checkbox label="record">病历</el-checkbox>
            <el-checkbox label="report">报告</el-checkbox>
            <el-checkbox label="chat">问答</el-checkbox>
          </template>
        </el-checkbox-group>
        <p class="form-help">同一用途只保留一个默认 AI 服务，启用后会自动更新默认关系。</p>
      </el-form-item>

      <div class="form-grid two">
        <el-form-item label="生成稳定性">
          <el-input-number v-model="form.temperature" :min="0" :max="1" :step="0.1" />
          <p class="form-help">医疗辅助建议使用 0.1 - 0.3。</p>
        </el-form-item>
        <el-form-item label="响应等待时间">
          <el-input-number v-model="form.timeoutSeconds" :min="5" :max="600" :step="5" />
          <span class="unit-text">秒</span>
        </el-form-item>
      </div>

      <el-form-item label="启用状态">
        <el-switch v-model="form.enabled" active-text="设为所选用途默认" inactive-text="停用" />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
      <el-button :loading="testing" :disabled="saving" @click="testCurrent">测试连接</el-button>
      <el-button type="primary" :loading="saving" :disabled="saving || testing" @click="save">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useSettingsStore } from '../../stores/settings'

const props = defineProps({
  modelValue: Boolean,
  provider: {
    type: Object,
    default: null
  },
  scope: {
    type: String,
    default: 'ct'
  }
})

const emit = defineEmits(['update:modelValue', 'saved'])
const settings = useSettingsStore()
const saving = ref(false)
const testing = ref(false)
const showKey = ref(false)
const replaceApiKey = ref(false)

const form = reactive(defaultForm())

function defaultForm() {
  return {
    type: 'openai-compatible',
    name: 'OpenAI Compatible',
    baseUrl: 'https://api.openai.com/v1',
    apiKey: '',
    model: 'gpt-4o-mini',
    usageScopes: defaultUsageScopes(),
    temperature: 0.2,
    timeoutSeconds: 120,
    enabled: true
  }
}

function defaultUsageScopes() {
  return props.scope === 'hospital'
    ? ['triage', 'schedule', 'prescription', 'hospital_record']
    : ['diagnosis', 'record', 'report', 'chat']
}

function resetForm(provider) {
  Object.assign(form, defaultForm(), provider ? {
    type: provider.type,
    name: provider.name,
    baseUrl: provider.baseUrl,
    apiKey: '',
    model: provider.model,
    usageScopes: provider.usageScopes || [],
    temperature: provider.temperature,
    timeoutSeconds: provider.timeoutSeconds,
    enabled: provider.enabled
  } : {})
  replaceApiKey.value = false
  showKey.value = false
}

watch(() => props.modelValue, (visible) => {
  if (visible) resetForm(props.provider)
})

function applyTemplate(type) {
  const templates = {
    openaiCompatible: {
      type: 'openai-compatible',
      name: 'OpenAI Compatible',
      baseUrl: 'https://api.openai.com/v1',
      model: 'gpt-4o-mini',
      temperature: 0.2,
      timeoutSeconds: 120,
      usageScopes: defaultUsageScopes()
    },
    ollama: {
      type: 'ollama-local',
      name: '本机 AI 服务',
      baseUrl: 'http://127.0.0.1:11434/v1',
      model: 'qwen2.5',
      temperature: 0.2,
      timeoutSeconds: 120,
      usageScopes: defaultUsageScopes()
    },
    custom: defaultForm()
  }
  Object.assign(form, templates[type], { enabled: form.enabled })
}

async function save() {
  if (saving.value) return
  const validationMessage = validateForm()
  if (validationMessage) {
    ElMessage.warning(validationMessage)
    return
  }
  saving.value = true
  try {
    const payload = {
      ...form,
      replaceApiKey: !props.provider || replaceApiKey.value
    }
    if (props.provider && !replaceApiKey.value) {
      payload.apiKey = ''
    }
    await settings.saveAiProvider(payload, props.provider?.id, props.scope)
    emit('saved')
    emit('update:modelValue', false)
  } catch {
    // Store action has shown the user-facing message.
  } finally {
    saving.value = false
  }
}

function validateForm() {
  if (!form.name?.trim()) return '请填写 AI 服务名称'
  if (!form.model?.trim()) return '请填写模型名称'
  if (!form.baseUrl?.trim()) return '请填写服务地址'
  if (!props.provider && !form.apiKey?.trim()) return '请填写访问密钥'
  if (!form.usageScopes?.length) return '请至少选择一个用途'
  return ''
}

async function testCurrent() {
  if (testing.value) return
  const validationMessage = validateForm()
  if (validationMessage) {
    ElMessage.warning(validationMessage)
    return
  }
  testing.value = true
  try {
    const result = await settings.testAiProviderConfig({
      ...form,
      replaceApiKey: !props.provider || replaceApiKey.value
    }, props.scope)
    if (result.success) {
      ElMessage.success(result.durationMs ? `${result.message}（${result.durationMs} ms）` : result.message)
    } else {
      ElMessage.error(result.message)
    }
  } finally {
    testing.value = false
  }
}
</script>
