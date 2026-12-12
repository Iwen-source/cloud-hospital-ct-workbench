import { defineStore } from 'pinia'
import { backend } from '../api/client'

const fallbackDisclaimer = 'AI 分析仅供医生参考，不能作为最终诊断依据。'

export const useAiAssistantStore = defineStore('aiAssistant', {
  state: () => ({
    configStatus: null,
    models: [],
    selectedModel: localStorage.getItem('ct_ai_model') || '',
    defaultModel: '',
    sessionId: null,
    currentRecordId: null,
    currentStudyId: null,
    currentPatientId: null,
    context: null,
    analysis: null,
    lastVisionContextKey: '',
    messages: [],
    loading: false,
    analyzing: false,
    error: ''
  }),
  getters: {
    enabled: (state) => Boolean(state.configStatus?.enabled),
    modelName: (state) => state.configStatus?.model || '未配置'
  },
  actions: {
    async loadModels() {
      try {
        const res = await backend.get('/ai/models')
        this.models = res.data.models || []
        this.defaultModel = res.data.defaultModel || this.models[0]?.id || ''
        if (!this.selectedModel) {
          this.selectedModel = this.defaultModel
          if (this.selectedModel) localStorage.setItem('ct_ai_model', this.selectedModel)
        }
        return res.data
      } catch {
        const fallback = this.configStatus?.model || 'gpt-4o-mini'
        this.models = [{ id: fallback, name: fallback }]
        this.defaultModel = fallback
        if (!this.selectedModel) this.selectedModel = fallback
        return { success: false, models: this.models, defaultModel: fallback, message: '当前 AI 服务暂不支持模型列表读取，已使用默认模型' }
      }
    },
    setModel(model) {
      this.selectedModel = model
      if (model) localStorage.setItem('ct_ai_model', model)
    },
    async loadConfigStatus() {
      const res = await backend.get('/ai/config/status')
      this.configStatus = res.data.data
      return this.configStatus
    },
    async analyzeCase(pageContext, visionImages = []) {
      if (!pageContext?.caseId) return null
      this.analyzing = true
      this.error = ''
      try {
        const res = await backend.post('/ai/diagnosis/analyze', {
          caseId: pageContext.caseId,
          contextKey: pageContext.contextKey || '',
          recordId: pageContext.recordId || null,
          studyId: pageContext.studyId || null,
          model: this.selectedModel || this.defaultModel || undefined,
          visionImages,
          pageContext
        }, { timeout: 120000 })
        this.analysis = {
          disclaimer: fallbackDisclaimer,
          ...res.data.data
        }
        this.lastVisionContextKey = this.analysis.contextKey || pageContext.contextKey || ''
        return this.analysis
      } catch (error) {
        this.error = error?.response?.data?.message || 'AI 分析服务暂不可用'
        throw error
      } finally {
        this.analyzing = false
      }
    },
    async sendMessage(pageContext, content) {
      const text = content?.trim()
      if (!text) return null
      const userMessage = { role: 'user', content: text }
      this.messages.push(userMessage)
      this.loading = true
      this.error = ''
      try {
        const payload = {
          caseId: pageContext?.caseId || '',
          recordId: pageContext?.recordId || this.currentRecordId || null,
          studyId: pageContext?.studyId || this.currentStudyId || null,
          sessionId: this.sessionId,
          model: this.selectedModel || this.defaultModel || undefined,
          message: text,
          messages: this.messages.filter((item) => item.role === 'user' || item.role === 'assistant'),
          pageContext: {
            ...pageContext,
            priorVisionAnalysis: this.analysis ? {
              contextKey: this.analysis.contextKey,
              analysisMode: this.analysis.analysisMode,
              imagesAnalyzed: this.analysis.imagesAnalyzed,
              imageQuality: this.analysis.imageQuality,
              riskLevel: this.analysis.riskLevel,
              riskReason: this.analysis.riskReason,
              summary: this.analysis.summary,
              findings: this.analysis.findings,
              keyEvidence: this.analysis.keyEvidence,
              limitations: this.analysis.limitations
            } : null
          }
        }
        const res = payload.recordId || payload.studyId
          ? await backend.post('/workbench/ai/chat', payload)
          : await backend.post('/ai/diagnosis/chat', payload)
        const data = res.data.data?.reply || res.data.data
        if (res.data.data?.sessionId) {
          this.sessionId = res.data.data.sessionId
        }
        const assistantMessage = {
          role: 'assistant',
          content: data.content || '',
          mock: data.mock
        }
        this.messages.push(assistantMessage)
        return assistantMessage
      } catch (error) {
        this.error = error?.response?.data?.message || 'AI 问答服务暂不可用'
        this.messages.pop()
        return null
      } finally {
        this.loading = false
      }
    },
    clearMessages() {
      this.messages = []
      this.error = ''
    },
    resetAiSessionForRecord(recordContext) {
      const record = recordContext?.record || recordContext || {}
      const study = recordContext?.imagingStudies?.[0] || {}
      this.messages = []
      this.analysis = null
      this.lastVisionContextKey = ''
      this.error = ''
      this.sessionId = null
      this.currentRecordId = record.recordId || null
      this.currentStudyId = study.studyId || record.studyId || null
      this.currentPatientId = record.patientId || null
      this.context = recordContext || null
      if (record.recordId) {
        this.messages.push({
          role: 'system_notice',
          content: `已切换到病历 MR${record.recordId}，AI 会话已重置。本次对话仅基于当前病历、当前影像和当前报告内容。`
        })
      }
    }
  }
})
