import { defineStore } from 'pinia'
import { ElMessage, ElMessageBox } from 'element-plus'
import { backend, isRequestCanceled } from '../api/client'

const emptyRecord = () => ({
  recordId: null,
  caseId: '',
  studyId: null,
  chiefComplaint: '',
  presentIllness: '',
  pastHistory: '',
  diagnosis: '',
  imagingFindings: '',
  imagingImpression: '',
  recommendation: '',
  note: '',
  aiGenerated: false
})

const templateTargetAliases = {
  finding: 'imagingFindings',
  findings: 'imagingFindings',
  imagingFinding: 'imagingFindings',
  imagingFindings: 'imagingFindings',
  impression: 'imagingImpression',
  diagnosis: 'imagingImpression',
  imagingImpression: 'imagingImpression',
  suggestion: 'recommendation',
  advice: 'recommendation',
  recommendation: 'recommendation',
  note: 'note',
  remark: 'note'
}

const templateContentFields = {
  imagingFindings: ['finding', 'findings', 'imagingFinding', 'imagingFindings', 'content', 'templateContent', 'text'],
  imagingImpression: ['impression', 'diagnosis', 'imagingImpression', 'content', 'templateContent', 'text'],
  recommendation: ['recommendation', 'suggestion', 'advice', 'content', 'templateContent', 'text'],
  note: ['note', 'remark', 'content', 'templateContent', 'text']
}

function resolveTemplateTarget(target) {
  return templateTargetAliases[target] || 'imagingFindings'
}

function normalizeTemplateText(template, target) {
  const fields = templateContentFields[target] || templateContentFields.imagingFindings
  const value = fields.map((field) => template?.[field]).find((item) => item !== undefined && item !== null && String(item).trim())
  return value === undefined || value === null ? '' : String(value).trim()
}

export const useMedicalRecordStore = defineStore('medicalRecord', {
  state: () => ({
    record: emptyRecord(),
    savedRecord: emptyRecord(),
    templates: [],
    loading: false,
    saving: false,
    drafting: false
  }),
  getters: {
    isDirty: (state) => JSON.stringify(state.record) !== JSON.stringify(state.savedRecord)
  },
  actions: {
    async load(caseId) {
      if (!caseId) return
      this.loading = true
      try {
        const [recordRes, templateRes] = await Promise.all([
          backend.get(`/medical-records/${caseId}`),
          backend.get('/medical-record-templates')
        ])
        this.record = { ...emptyRecord(), ...recordRes.data.data, caseId }
        this.savedRecord = JSON.parse(JSON.stringify(this.record))
        this.templates = templateRes.data.data || []
      } catch (error) {
        if (isRequestCanceled(error)) return null
        throw error
      } finally {
        this.loading = false
      }
    },
    async loadTemplates() {
      try {
        const templateRes = await backend.get('/medical-record-templates')
        this.templates = templateRes.data.data || []
      } catch (error) {
        if (isRequestCanceled(error)) return null
        throw error
      }
    },
    loadFromWorkbenchContext(context) {
      const base = emptyRecord()
      const record = context?.record || {}
      const study = context?.imagingStudies?.[0] || {}
      const report = study?.aiReport || {}
      this.record = {
        ...base,
        recordId: record.recordId || null,
        caseId: record.recordId ? `MR${record.recordId}` : '',
        studyId: study.studyId || null,
        chiefComplaint: record.chiefComplaint || '',
        presentIllness: record.presentIllness || '',
        pastHistory: record.pastHistory || '',
        diagnosis: record.diagnosis || report.impression || '',
        imagingFindings: report.findings || '',
        imagingImpression: report.impression || '',
        recommendation: report.maskSummary || '',
        note: record.aiSuggestion || '',
        aiGenerated: Boolean(record.aiSuggestion || report.findings)
      }
      this.savedRecord = JSON.parse(JSON.stringify(this.record))
    },
    async save() {
      await ElMessageBox.confirm(
        '请确认 AI 生成内容已由医生审核。保存后仍可继续修改病历草稿。',
        '保存病历草稿',
        { type: 'warning', confirmButtonText: '已审核并保存', cancelButtonText: '取消' }
      )
      this.saving = true
      try {
        if (this.record.recordId) {
          const res = await backend.put(`/workbench/records/${this.record.recordId}/report`, {
            chiefComplaint: this.record.chiefComplaint,
            presentIllness: this.record.presentIllness,
            pastHistory: this.record.pastHistory,
            diagnosis: this.record.diagnosis || this.record.imagingImpression,
            aiSuggestion: this.record.note ? JSON.stringify({ note: this.record.note }) : '',
            status: 'DRAFT',
            studyId: this.record.studyId,
            findings: this.record.imagingFindings,
            impression: this.record.imagingImpression,
            maskSummary: this.record.recommendation,
            reportUrl: ''
          })
          this.loadFromWorkbenchContext(res.data.data)
        } else {
          const res = await backend.post(`/medical-records/${this.record.caseId}`, this.record)
          this.record = { ...emptyRecord(), ...res.data.data }
        }
        this.savedRecord = JSON.parse(JSON.stringify(this.record))
      } finally {
        this.saving = false
      }
    },
    async submitCompleted() {
      if (!this.record.recordId) {
        await this.save()
        return
      }
      this.saving = true
      try {
        const res = await backend.put(`/workbench/records/${this.record.recordId}/report`, {
          chiefComplaint: this.record.chiefComplaint,
          presentIllness: this.record.presentIllness,
          pastHistory: this.record.pastHistory,
          diagnosis: this.record.diagnosis || this.record.imagingImpression,
          aiSuggestion: this.record.note ? JSON.stringify({ note: this.record.note }) : '',
          status: 'COMPLETED',
          studyId: this.record.studyId,
          findings: this.record.imagingFindings,
          impression: this.record.imagingImpression,
          maskSummary: this.record.recommendation,
          reportUrl: ''
        })
        this.loadFromWorkbenchContext(res.data.data)
      } finally {
        this.saving = false
      }
    },
    clear() {
      const caseId = this.record.caseId
      this.record = { ...emptyRecord(), caseId }
    },
    restore() {
      this.record = JSON.parse(JSON.stringify(this.savedRecord))
    },
    insertTemplate(template, target = 'imagingFindings') {
      const resolvedTarget = resolveTemplateTarget(target)
      const text = normalizeTemplateText(template, resolvedTarget)
      if (!text) {
        ElMessage.warning('当前模板暂无可插入内容')
        return false
      }
      const current = String(this.record[resolvedTarget] || '').trimEnd()
      const nextValue = current ? `${current}\n${text}` : text
      this.record = { ...this.record, [resolvedTarget]: nextValue }
      ElMessage.success('模板内容已插入')
      return true
    },
    insertAnalysis(analysis, target = 'imagingImpression') {
      if (!analysis) return
      const findings = (analysis.findings || [])
        .map((item) => `${item.name}：${item.basis || item.confidence || '需结合原始影像复核'}`)
        .join('\n')
      const text = [
        analysis.summary,
        findings,
        'AI 辅助分析结果仅供医生参考，最终诊断以医生审核为准。'
      ].filter(Boolean).join('\n')
      const current = this.record[target] || ''
      this.record[target] = current ? `${current}\n${text}` : text
      this.record.aiGenerated = true
    },
    async generateDraft(pageContext) {
      this.drafting = true
      try {
        const res = await backend.post('/ai/record/draft', {
          caseId: pageContext?.caseId || '',
          pageContext,
          currentRecord: this.record
        })
        this.record = { ...this.record, ...res.data.data, aiGenerated: true }
        return this.record
      } finally {
        this.drafting = false
      }
    }
  }
})
