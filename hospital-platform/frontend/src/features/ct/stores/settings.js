import { defineStore } from 'pinia'
import { ElMessage } from 'element-plus'
import { backend, python } from '../api/client'

const STORAGE_KEY = 'ct-workstation-settings'

const defaultImageDisplaySettings = {
  windowPreset: 'brain',
  customWw: 80,
  customWl: 40,
  filterMode: 'gaussian',
  resultMode: 'normal',
  layoutMode: 'diagnostic',
  viewerMode: 'plotly',
  autoLoad3d: false,
  show3dMaximize: true,
  linkedSlices: true
}

const defaultTemplates = [
  { id: 'normal-findings', name: '未见明显异常', type: 'record_findings', enabled: true, content: '头颅 CT 平扫未见明确急性颅内出血征象，脑室系统形态未见明显异常。' },
  { id: 'suspected-ich', name: '疑似颅内出血', type: 'report_diagnosis', enabled: true, content: '局部高密度影需警惕出血可能，建议结合原始薄层图像、临床表现及必要时复查。' },
  { id: 'artifact-limited', name: '伪影影响判断', type: 'record_impression', enabled: true, content: '图像受伪影影响，局部结构显示受限，相关区域建议结合多平面重建复核。' },
  { id: 'follow-up', name: '建议复查', type: 'record_advice', enabled: true, content: '建议结合临床症状及既往影像资料，必要时短期复查或完善相关检查。' },
  { id: 'ai-disclaimer', name: 'AI 辅助说明', type: 'common_disclaimer', enabled: true, content: '本内容由 AI 辅助生成，仅供医生参考，最终诊断和报告以医生审核为准。' },
  { id: 'normal-report', name: '正常模板', type: 'report_findings', enabled: true, content: '脑实质内未见明确异常密度灶，脑室、脑池及脑沟形态未见明显异常，中线结构居中。' }
]

const defaultDataSecuritySettings = {
  allowExternalAiWithDeidentifiedContext: false,
  anonymizeLocalPathBeforeAiRequest: true,
  saveAiChatHistory: false
}

function readLocalSettings() {
  try {
    return JSON.parse(localStorage.getItem(STORAGE_KEY) || '{}')
  } catch {
    return {}
  }
}

function persistLocalSettings(state) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify({
    imageDisplaySettings: state.imageDisplaySettings,
    templates: state.templates,
    dataSecuritySettings: state.dataSecuritySettings
  }))
}

function errorMessage(error, fallback = '操作失败，请稍后重试') {
  return error?.response?.data?.message
    || error?.response?.data?.data?.message
    || error?.message
    || fallback
}

function apiErrorMessage(error, fallback = '操作失败，请稍后重试') {
  if (!error?.response) {
    return '后端服务未连接，请检查后端是否已启动'
  }
  if (error.response.status === 404) {
    return 'AI服务配置接口不存在，请检查前后端接口路径'
  }
  if (error.response.status === 403) {
    return '保存失败：后端拒绝访问，请检查登录状态或接口权限'
  }
  if (error.response.status >= 500) {
    return fallback
  }
  return errorMessage(error, fallback)
}

const AI_SCOPE_CONFIG = {
  ct: {
    providersPath: '/settings/ai-providers',
    statusPath: '/ai/config/status?scope=ct',
    purposes: ['diagnosis', 'record', 'report', 'chat']
  },
  hospital: {
    providersPath: '/ai/services',
    statusPath: '/ai/config/status?scope=hospital',
    purposes: ['triage', 'schedule', 'prescription', 'hospital_record']
  }
}

function scopeConfig(scope = 'ct') {
  return AI_SCOPE_CONFIG[scope] || AI_SCOPE_CONFIG.ct
}

function unavailableAiStatus(scope = 'ct', message = 'AI 服务状态读取失败') {
  const purposes = scopeConfig(scope).purposes.reduce((result, purpose) => {
    result[purpose] = {
      purpose,
      enabled: false,
      provider: '',
      model: '',
      source: 'local',
      baseUrl: '',
      message
    }
    return result
  }, {})
  return {
    provider: '未配置',
    enabled: false,
    model: '',
    apiKeyConfigured: false,
    source: 'local',
    baseUrl: '',
    purposes,
    warnings: [message]
  }
}

export const useSettingsStore = defineStore('settings', {
  state: () => {
    const saved = readLocalSettings()
    return {
      activeSettingsTab: 'ai',
      aiProviders: [],
      aiStatus: null,
      serviceStatus: {
        backend: 'unknown',
        python: 'unknown'
      },
      imageDisplaySettings: { ...defaultImageDisplaySettings, ...(saved.imageDisplaySettings || {}) },
      templates: saved.templates || defaultTemplates,
      dataSecuritySettings: { ...defaultDataSecuritySettings, ...(saved.dataSecuritySettings || {}) },
      loading: false,
      error: ''
    }
  },
  getters: {
    currentProvider: (state) => state.aiProviders.find((item) => item.enabled) || null
  },
  actions: {
    setActiveTab(tab) {
      this.activeSettingsTab = tab
    },
    async loadAiProviders(options = {}) {
      const { scope = 'ct', includeStatus = true, notifyOnError = true } = options
      const config = scopeConfig(scope)
      this.loading = true
      try {
        const res = await backend.get(config.providersPath)
        this.aiProviders = res.data.data || []
        if (includeStatus) {
          await this.loadAiStatus(scope).catch((error) => {
            this.aiStatus = unavailableAiStatus(scope, errorMessage(error, 'AI 服务状态读取失败'))
          })
        }
      } catch (error) {
        this.error = errorMessage(error, 'AI 服务配置读取失败')
        if (notifyOnError) {
          ElMessage.error(this.error)
        }
        throw error
      } finally {
        this.loading = false
      }
    },
    async loadAiStatus(scope = 'ct') {
      const res = await backend.get(scopeConfig(scope).statusPath)
      this.aiStatus = res.data.data
    },
    async saveAiProvider(payload, id = '', scope = 'ct') {
      const config = scopeConfig(scope)
      const body = { ...payload }
      if (!body.replaceApiKey && !body.apiKey) {
        delete body.apiKey
      }
      try {
        let res
        if (id) {
          res = await backend.put(`${config.providersPath}/${id}`, body)
        } else {
          res = await backend.post(config.providersPath, body)
        }
        const savedProvider = res.data.data
        if (savedProvider) {
          const existingIndex = this.aiProviders.findIndex((item) => item.id === savedProvider.id)
          if (existingIndex >= 0) {
            this.aiProviders.splice(existingIndex, 1, savedProvider)
          } else {
            this.aiProviders.unshift(savedProvider)
          }
        }
        await this.loadAiProviders({ scope, notifyOnError: false }).catch(() => {})
        ElMessage.success('AI 服务配置已保存')
      } catch (error) {
        const message = apiErrorMessage(error, 'AI服务配置保存失败，请查看后端日志')
        ElMessage.error(message)
        throw error
      }
    },
    async deleteAiProvider(id, scope = 'ct') {
      const config = scopeConfig(scope)
      try {
        await backend.delete(`${config.providersPath}/${id}`)
        await this.loadAiProviders({ scope, notifyOnError: false }).catch(() => {})
        ElMessage.success('AI 服务配置已删除')
      } catch (error) {
        const message = errorMessage(error, 'AI 服务配置删除失败')
        ElMessage.error(message)
        throw error
      }
    },
    async enableAiProvider(id, scope = 'ct') {
      const config = scopeConfig(scope)
      try {
        await backend.put(`${config.providersPath}/${id}/default`)
        await this.loadAiProviders({ scope, notifyOnError: false }).catch(() => {})
        ElMessage.success('已设为默认 AI 服务')
      } catch (error) {
        const message = errorMessage(error, 'AI 服务启用失败')
        ElMessage.error(message)
        throw error
      }
    },
    async disableAiProvider(id, scope = 'ct') {
      const config = scopeConfig(scope)
      try {
        await backend.post(`${config.providersPath}/${id}/disable`)
        await this.loadAiProviders({ scope, notifyOnError: false }).catch(() => {})
        ElMessage.success('AI 服务已停用')
      } catch (error) {
        const message = errorMessage(error, 'AI 服务停用失败')
        ElMessage.error(message)
        throw error
      }
    },
    async testAiProvider(id, scope = 'ct') {
      const config = scopeConfig(scope)
      try {
        const res = await backend.post(`${config.providersPath}/${id}/test`)
        this.updateProviderTestStatus(id, res.data.data)
        return res.data.data
      } catch (error) {
        return {
          success: false,
          message: apiErrorMessage(error, '第三方 API 连接测试失败，请检查 Base URL、API Key 或模型名称')
        }
      }
    },
    async testAiProviderConfig(payload, scope = 'ct') {
      const config = scopeConfig(scope)
      try {
        const res = await backend.post(`${config.providersPath}/test`, payload)
        return res.data.data
      } catch (error) {
        return {
          success: false,
          message: apiErrorMessage(error, '第三方 API 连接测试失败，请检查 Base URL、API Key 或模型名称')
        }
      }
    },
    updateProviderTestStatus(id, result) {
      const provider = this.aiProviders.find((item) => item.id === id)
      if (!provider || !result) return
      provider.testStatus = result.success ? 'SUCCESS' : 'FAILED'
      provider.testStatusCode = result.statusCode || null
      provider.testMessage = result.message || (result.success ? '连接成功' : '测试失败')
    },
    saveImageDisplaySettings(settings) {
      this.imageDisplaySettings = { ...this.imageDisplaySettings, ...settings }
      persistLocalSettings(this)
      ElMessage.success('影像显示设置已保存')
    },
    saveTemplates(templates) {
      this.templates = templates
      persistLocalSettings(this)
      ElMessage.success('模板设置已保存')
    },
    saveDataSecuritySettings(settings) {
      this.dataSecuritySettings = {
        ...this.dataSecuritySettings,
        ...settings,
        anonymizeLocalPathBeforeAiRequest: true
      }
      persistLocalSettings(this)
      ElMessage.success('数据与安全设置已保存')
    },
    clearAiChatCache() {
      localStorage.removeItem('ct-ai-chat-cache')
      ElMessage.success('本地 AI 对话缓存已清空')
    },
    clearRecordDraftCache() {
      localStorage.removeItem('ct-record-draft-cache')
      ElMessage.success('病历草稿缓存已清空')
    },
    async refreshServiceStatus() {
      const backendCheck = backend.get('/health').then(() => 'online').catch(() => 'offline')
      const pythonCheck = python.get('/health').then(() => 'online').catch(() => 'offline')
      const [backendStatus, pythonStatus] = await Promise.all([backendCheck, pythonCheck])
      this.serviceStatus.backend = backendStatus
      this.serviceStatus.python = pythonStatus
      await this.loadAiStatus('ct').catch(() => {
        this.aiStatus = { enabled: false, source: 'local', model: '', provider: '未配置' }
      })
    }
  }
})
