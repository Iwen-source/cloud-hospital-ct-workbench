import { defineStore } from 'pinia'
import { backend, python, setPythonBase, isRequestCanceled, imageUrl } from '../api/client'
import { DEFAULT_ENABLED_IMAGE_TOOLS } from '../modules/tools/imageToolConfig'
import { defaultPresetForAnatomy, isLumbarAnatomy, LUMBAR_ONLY_WINDOW_PRESETS, normalizeAnatomy } from '../modules/imaging/anatomy'
import { clearSliceObjectUrlCache, sliceObjectUrlCacheSize } from '../modules/imaging/sliceObjectUrlCache'

const ENABLED_IMAGE_TOOLS_STORAGE_KEY = 'ct-enabled-image-tools'
export const CT_WINDOW_PRESETS = {
  brain: { name: '脑窗', windowWidth: 80, windowLevel: 40 },
  lung: { name: '肺窗', windowWidth: 1500, windowLevel: -600 },
  bone: { name: '骨窗', windowWidth: 1500, windowLevel: 450 },
  softTissue: { name: '软组织窗', windowWidth: 400, windowLevel: 50 },
  lumbarBone: { name: '腰椎骨窗', windowWidth: 1800, windowLevel: 650, minHU: -250, maxHU: 1550 },
  strongBone: { name: '强骨窗', windowWidth: 2200, windowLevel: 750 },
  lumbarSoft: { name: '腰椎软窗', windowWidth: 400, windowLevel: 50, minHU: -150, maxHU: 250 },
  disc: { name: '椎间盘窗', windowWidth: 600, windowLevel: 100 }
}
function loadEnabledImageTools() {
  try {
    const saved = JSON.parse(localStorage.getItem(ENABLED_IMAGE_TOOLS_STORAGE_KEY) || '{}')
    return { ...DEFAULT_ENABLED_IMAGE_TOOLS, ...saved }
  } catch {
    return { ...DEFAULT_ENABLED_IMAGE_TOOLS }
  }
}

function normalizeVolumeInfo(payload) {
  const data = payload?.data && !Array.isArray(payload.data) ? payload.data : payload
  const shape = Array.isArray(data?.shape)
    ? data.shape.map((item) => Number(item) || 0)
    : [
        Number(data?.axial?.sliceCount ?? data?.sliceCount ?? data?.depth ?? 0) || 0,
        Number(data?.coronal?.sliceCount ?? data?.height ?? 0) || 0,
        Number(data?.sagittal?.sliceCount ?? data?.width ?? 0) || 0
      ]
  const safeShape = shape.length >= 3 && shape.every((item) => item > 0) ? shape : [0, 0, 0]
  return {
    ...data,
    shape: safeShape,
    sliceCount: Number(data?.sliceCount ?? safeShape[0]) || 0,
    axial: { ...(data?.axial || {}), sliceCount: Number(data?.axial?.sliceCount ?? safeShape[0]) || 0 },
    coronal: { ...(data?.coronal || {}), sliceCount: Number(data?.coronal?.sliceCount ?? safeShape[1]) || 0 },
    sagittal: { ...(data?.sagittal || {}), sliceCount: Number(data?.sagittal?.sliceCount ?? safeShape[2]) || 0 }
  }
}

export const useWorkstationStore = defineStore('workstation', {
  state: () => ({
    config: null,
    navCollapsed: localStorage.getItem('ct_nav_collapsed') === 'true',
    cases: [],
    records: [],
    recordsTotal: 0,
    recordPage: 1,
    recordSize: 20,
    patients: [],
    patientsTotal: 0,
    patientPage: 1,
    patientSize: 20,
    patientSearch: {
      keyword: '',
      patientId: '',
      bodyPart: '',
      modality: '',
      sourceType: '',
      dateRange: []
    },
    activePatientId: localStorage.getItem('ct_active_patient_id') || '',
    selectedPatient: null,
    patientRecords: [],
    patientImagingStudies: [],
    patientLoading: false,
    patientError: '',
    patientLoadToken: 0,
    recordSearch: {
      recordId: '',
      appointmentId: '',
      patientId: '',
      patientName: '',
      doctorId: '',
      studyId: '',
      examOrderId: '',
      keyword: '',
      status: ''
    },
    currentRecordContext: null,
    currentRecord: null,
    currentStudy: null,
    currentExamOrder: null,
    workbenchMode: 'database',
    total: 0,
    page: 1,
    size: 30,
    keyword: '',
    selectedCase: null,
    selectedSequence: '',
    volumeInfo: null,
    loading: false,
    volumeLoading: false,
    volumeLoadToken: 0,
    activeVolumeAbortController: null,
    selectionDebounceTimer: null,
    selectionDebounceReject: null,
    lastSelectionKey: '',
    imageLoadState: {
      requestId: '',
      studyId: '',
      seriesId: '',
      status: 'idle',
      progress: 0,
      errorMessage: ''
    },
    pythonReady: false,
    lastMaskPath: '',
    lastMetalPath: '',
    trameUrl: '',
    trameRunning: false,
    statusText: '',
    windowPreset: 'brain',
    windowMode: 'auto-preset',
    autoWindowAppliedKey: '',
    ww: 80,
    wl: 40,
    windowSettingsByContext: {},
    windowByPlane: {
      axial: { ww: 80, wl: 40 },
      coronal: { ww: 80, wl: 40 },
      sagittal: { ww: 80, wl: 40 }
    },
    filterMode: 'gaussian',
    variance: 0.3,
    resultMode: 'normal',
    zIndex: 0,
    yIndex: 0,
    xIndex: 0,
    viewerMode: 'plotly',
    viewerLayoutMode: 'diagnostic',
    activeImageTool: null,
    toolbarCollapsed: localStorage.getItem('ct-toolbar-collapsed') === 'true',
    syncEnabled: localStorage.getItem('ct-toolbar-sync-enabled') !== 'false',
    linkEnabled: localStorage.getItem('ct-toolbar-link-enabled') !== 'false',
    showImageInfo: localStorage.getItem('ct-toolbar-show-image-info') !== 'false',
    showAiOverlay: false,
    showSegmentationOverlay: true,
    currentVertebraIndex: 0,
    spineFocusMode: 'spine',
    autoWindowEnabled: false,
    autoCropEnabled: false,
    annotationsByCase: {},
    annotationRevision: 0,
    enabledImageTools: loadEnabledImageTools(),
    activeViewport: {
      plane: 'axial',
      index: 0
    },
    isVolumeImmersive: false,
    refresh3d: 0,
    render3dRequested: false,
    activeModule: 'imaging',
    assistantPanelVisible: false,
    assistantPanelTab: 'aiDiagnosis'
  }),
  getters: {
    pythonBase: (state) => state.config?.pythonServiceUrl || 'http://127.0.0.1:8018',
    currentInputPath: (state) => {
      if (state.selectedCase?.dbSeriesPaths && state.selectedSequence) {
        const dbPath = state.selectedCase.dbSeriesPaths[state.selectedSequence]
        if (dbPath) return dbPath
      }
      if (state.currentStudy?.baseImagePath) return state.currentStudy.baseImagePath
      if (state.currentStudy?.filePath) return state.currentStudy.filePath
      if (state.currentStudy?.studyPath) return state.currentStudy.studyPath
      if (!state.selectedCase) return ''
      const sequence = state.selectedSequence || state.selectedCase.sequences?.[0]
      if (!sequence) return state.selectedCase.preferredInputPath || ''
      return `${state.selectedCase.path}/Unknown Study/${sequence}`
    },
    zMax: (state) => Math.max((state.volumeInfo?.shape?.[0] || 1) - 1, 0),
    yMax: (state) => Math.max((state.volumeInfo?.shape?.[1] || 1) - 1, 0),
    xMax: (state) => Math.max((state.volumeInfo?.shape?.[2] || 1) - 1, 0),
    overlayMaskPath: (state) => {
      if (!state.showSegmentationOverlay) return ''
      return state.lastMetalPath || state.lastMaskPath || state.volumeInfo?.labelOverlayPath || state.currentStudy?.labelMapPath || ''
    },
    windowContextKey: (state) => {
      const caseId = state.selectedCase?.id || state.currentRecord?.recordId || 'no-case'
      const studyId = state.currentStudy?.studyId || state.selectedCase?.studyId || 'no-study'
      const seriesId = state.selectedSequence || state.currentStudy?.seriesDescription || 'default'
      return `${caseId}::${studyId}::${seriesId}`
    },
    anatomyCandidates: (state) => [
      state.currentStudy?.bodyPart,
      state.currentStudy?.examPart,
      state.currentStudy?.studyBodyPart,
      state.currentStudy?.bodyPartExamined,
      state.currentExamOrder?.itemName,
      state.currentExamOrder?.examPosition,
      state.currentExamOrder?.examNotes,
      state.currentStudy?.modality,
      state.currentStudy?.studyDescription,
      state.currentStudy?.seriesDescription,
      state.currentStudy?.protocolName,
      state.selectedSequence,
      state.selectedCase?.bodyPart,
      state.selectedCase?.category,
      state.selectedCase?.summary,
      state.selectedCase?.folder,
      state.selectedCase?.path,
      state.volumeInfo?.resolvedCtPath,
      state.volumeInfo?.filePath,
      state.volumeInfo?.bodyPartHint,
      state.volumeInfo?.spine?.anatomy
    ].filter(Boolean),
    bodyPartText() {
      return this.anatomyCandidates.join(' ')
    },
    currentAnatomy() {
      if (this.volumeInfo?.missingOriginalCt || this.volumeInfo?.volumeType === 'label_map' || this.volumeInfo?.labelLike) return 'unknown'
      return normalizeAnatomy(this.anatomyCandidates)
    },
    isLumbarStudy() {
      return isLumbarAnatomy(this.currentAnatomy)
    },
    isSpineStudy() {
      return this.isLumbarStudy || this.currentAnatomy === 'cervical-spine' || this.currentAnatomy === 'thoracic-spine' || this.currentAnatomy === 'other-bone' || Boolean(this.volumeInfo?.spineMode)
    },
    vertebraCenters: (state) => state.volumeInfo?.spine?.centers || [],
    currentVertebra() {
      return this.vertebraCenters[this.currentVertebraIndex] || null
    },
    hasSpineOverlay: (state) => Boolean(state.volumeInfo?.labelOverlayPath || state.volumeInfo?.spine?.maskPath),
    imageRegion() {
      if (this.currentAnatomy === 'brain') return 'brain'
      if (this.currentAnatomy === 'lung') return 'lung'
      if (this.isSpineStudy) return 'spine'
      return 'general'
    },
    activeWindowPresets() {
      const entries = Object.entries(CT_WINDOW_PRESETS).filter(([value]) => this.isSpineStudy || !LUMBAR_ONLY_WINDOW_PRESETS.includes(value))
      return [
        ...entries.map(([value, item]) => ({
          value,
          label: item.name,
          ww: item.windowWidth,
          wl: item.windowLevel
        })),
        { value: 'custom', label: '自定义', ww: this.ww, wl: this.wl }
      ]
    },
    activeWindowRange: (state) => {
      const ww = Math.max(1, Number(state.ww) || 1)
      const wl = Number(state.wl) || 0
      return {
        min: Math.round(wl - ww / 2),
        max: Math.round(wl + ww / 2)
      }
    },
    spacingText: (state) => (state.volumeInfo?.spacing || []).map((item) => Number(item).toFixed(3).replace(/0+$/, '').replace(/\.$/, '')).join(' × '),
    volumeTypeLabel: (state) => {
      const type = state.volumeInfo?.volumeType
      if (type === 'ct_hu') return 'CT HU'
      if (type === 'normalized_image') return '归一化灰度影像'
      if (type === 'label_map') return '分割标注'
      return '未加载'
    },
    dataStatusLines() {
      const info = this.volumeInfo
      if (!info) return []
      if (info.missingOriginalCt || info.volumeType === 'label_map') {
        return [
          '数据类型：分割标注',
          '当前显示为标签叠加层，不能作为原始 CT 诊断图像。',
          info.dataStatusMessage || '当前文件为分割标注，未找到对应原始 CT 影像。'
        ]
      }
      if (info.volumeType === 'ct_hu') {
        const rawMin = Number(info.diagnostics?.rawRange?.[0] ?? info.minValue ?? info.min ?? 0)
        const rawMax = Number(info.diagnostics?.rawRange?.[1] ?? info.maxValue ?? info.max ?? 0)
        return [
          '数据类型：CT HU',
          `原始范围：${rawMin.toFixed(0)} ～ ${rawMax.toFixed(0)} HU`,
        `窗源：${this.windowMode}:${this.windowPreset}`,
          `当前窗宽：WW ${this.ww} / WL ${this.wl}`,
          `显示范围：${this.activeWindowRange.min} ～ ${this.activeWindowRange.max} HU`
        ]
      }
      const p1 = Number(info.intensity?.p1 ?? info.windowSuggestion?.wl ?? 0)
      const p995 = Number(info.intensity?.p995 ?? p1)
      return [
        '数据类型：归一化灰度影像',
        `当前模式：${this.imageRegion === 'spine' ? '脊柱窗（自适应）' : '自适应灰度窗'}`,
        `显示范围：P1 ～ P99.5 (${p1.toFixed(1)} ～ ${p995.toFixed(1)})`
      ]
    }
  },
  actions: {
    async loadConfig() {
      const res = await backend.get('/config')
      this.config = res.data.data
      setPythonBase(this.config.pythonServiceUrl)
    },
    async checkPython() {
      try {
        await python.get('/health')
        this.pythonReady = true
      } catch {
        this.pythonReady = false
      }
    },
    async loadCases() {
      this.loading = true
      try {
        const res = await backend.get('/cases', { params: { keyword: this.keyword, page: this.page, size: this.size } })
        this.cases = res.data.data.items
        this.total = res.data.data.total
        if (!this.selectedCase && this.cases.length) {
          await this.selectCase(this.cases[0].id)
        }
      } finally {
        this.loading = false
      }
    },
    async searchPatients() {
      this.patientLoading = true
      this.patientError = ''
      try {
        const params = { page: this.patientPage, size: this.patientSize }
        Object.entries(this.patientSearch).forEach(([key, value]) => {
          if (key === 'dateRange') return
          if (value !== undefined && value !== null && String(value).trim() !== '') {
            params[key] = value
          }
        })
        if (Array.isArray(this.patientSearch.dateRange) && this.patientSearch.dateRange.length === 2) {
          params.dateFrom = this.patientSearch.dateRange[0]
          params.dateTo = this.patientSearch.dateRange[1]
        }
        const res = await backend.get('/workbench/patients', { params })
        this.patients = res.data.data.items || []
        this.patientsTotal = res.data.data.total || 0
        const active = this.activePatientId
          ? this.patients.find((item) => String(item.patientId) === String(this.activePatientId))
          : null
        if (!this.selectedPatient && active) {
          await this.loadPatientDetail(active.patientId, { silent: true })
        } else if (!this.selectedPatient && this.patients.length) {
          await this.loadPatientDetail(this.patients[0].patientId, { silent: true })
        }
      } catch (error) {
        this.patientError = error?.response?.data?.message || error?.message || '患者列表加载失败'
        throw error
      } finally {
        this.patientLoading = false
      }
    },
    async loadPatientDetail(patientId, options = {}) {
      if (!patientId) return null
      const token = ++this.patientLoadToken
      if (!options.silent) {
        this.patientLoading = true
        this.patientError = ''
      }
      try {
        const res = await backend.get(`/workbench/patients/${patientId}`)
        if (token !== this.patientLoadToken) return null
        const detail = res.data.data
        this.activePatientId = String(detail.patientId || patientId)
        localStorage.setItem('ct_active_patient_id', this.activePatientId)
        this.selectedPatient = detail
        this.patientRecords = detail.records || []
        this.patientImagingStudies = detail.imagingStudies || []
        return detail
      } catch (error) {
        if (token === this.patientLoadToken) {
          this.patientError = error?.response?.data?.message || error?.message || '患者详情加载失败'
          this.selectedPatient = null
          this.patientRecords = []
          this.patientImagingStudies = []
        }
        throw error
      } finally {
        if (token === this.patientLoadToken) {
          this.patientLoading = false
        }
      }
    },
    async openPatientStudy(study) {
      if (!study?.recordId) return null
      this.activePatientId = String(study.patientId || this.activePatientId || '')
      if (this.activePatientId) localStorage.setItem('ct_active_patient_id', this.activePatientId)
      const context = await this.openRecordStudyDebounced(study.recordId, study.studyId)
      this.activeModule = 'imaging'
      return context
    },
    async searchRecords() {
      this.loading = true
      try {
        const params = { page: this.recordPage, size: this.recordSize }
        Object.entries(this.recordSearch).forEach(([key, value]) => {
          if (value !== undefined && value !== null && String(value).trim() !== '') {
            params[key] = value
          }
        })
        const res = await backend.get('/workbench/records/search', { params })
        this.records = res.data.data.items || []
        this.recordsTotal = res.data.data.total || 0
      } finally {
        this.loading = false
      }
    },
    async openRecord(recordId, options = {}) {
      const preferredStudyId = options?.studyId || options?.preferredStudyId || null
      const selectionKey = `database:${recordId}:${preferredStudyId || ''}`
      if (this.lastSelectionKey === selectionKey && (this.volumeLoading || (this.currentRecord?.recordId === recordId && this.volumeInfo))) {
        return this.currentRecordContext
      }
      this.lastSelectionKey = selectionKey
      const token = this.beginVolumeSwitch('database', recordId)
      try {
        const res = await backend.get(`/workbench/records/${recordId}`, {
          signal: this.activeVolumeAbortController?.signal
        })
        if (!this.isActiveVolumeToken(token)) return null
        const context = res.data.data
        if (preferredStudyId && Array.isArray(context.imagingStudies)) {
          const preferred = context.imagingStudies.find((item) => String(item.studyId) === String(preferredStudyId))
          if (preferred) {
            context.imagingStudies = [
              preferred,
              ...context.imagingStudies.filter((item) => String(item.studyId) !== String(preferredStudyId))
            ]
          }
        }
        this.currentRecordContext = context
        this.currentRecord = context.record
        this.currentExamOrder = preferredStudyId
          ? (context.examOrders?.find((item) => String(item.examOrderId) === String(context.imagingStudies?.[0]?.examOrderId)) || context.examOrders?.[0] || null)
          : (context.examOrders?.[0] || null)
        this.currentStudy = context.imagingStudies?.[0] || null
        this.activePatientId = String(context.record?.patientId || '')
        if (this.activePatientId) localStorage.setItem('ct_active_patient_id', this.activePatientId)
        this.workbenchMode = 'database'
        this.applyRecordContextAsCase(context)
        if (this.activeModule === 'patient' && context.record?.patientId) {
          this.loadPatientDetail(context.record.patientId, { silent: true }).catch(() => {})
        }
        await this.loadVolumeInfo(token)
        return context
      } catch (error) {
        if (isRequestCanceled(error)) {
          this.setImageLoadStatus(token, 'cancelled', '影像加载已取消')
          return null
        }
        if (this.isActiveVolumeToken(token)) this.volumeLoading = false
        throw error
      }
    },
    applyRecordContextAsCase(context) {
      const record = context.record || {}
      const study = context.imagingStudies?.[0] || {}
      const dicomFiles = study.dicomFiles || []
      const isNifti = String(study.sourceType || '').toLowerCase() === 'nifti' || Boolean(study.baseImagePath || study.labelMapPath)
      const seriesNames = [...new Set(dicomFiles.map((item) => item.seriesDescription || (isNifti ? 'NIfTI Volume' : 'DICOM序列')))]
      const sequences = seriesNames.length ? seriesNames : [isNifti ? 'NIfTI Volume' : 'DICOM序列']
      const primaryPath = study.baseImagePath || study.filePath || study.studyPath || context.imageLoadPaths?.[0] || ''
      const dbSeriesPaths = {}
      for (const seq of sequences) {
        const matched = dicomFiles.find((item) => (item.seriesDescription || (isNifti ? 'NIfTI Volume' : 'DICOM序列')) === seq)
        dbSeriesPaths[seq] = isNifti ? primaryPath : (matched?.originalPath || primaryPath || '')
      }
      this.selectedCase = {
        id: `MR${record.recordId}`,
        recordId: record.recordId,
        studyId: study.studyId,
        patientId: record.patientId,
        patientName: record.patientName,
        category: study.status || record.status || 'DRAFT',
        summary: record.diagnosis || study.studyDescription || '',
        folder: `MR${record.recordId}`,
        path: primaryPath,
        sourceType: study.sourceType || (isNifti ? 'nifti' : 'dicom'),
        bodyPart: study.bodyPart || '',
        sequences,
        dbSeriesPaths,
        probabilities: {},
        consensus: [],
        hasArtifactMask: false,
        aiReport: study.aiReport || null
      }
      this.selectedSequence = sequences[0] || ''
    },
    async selectCase(caseId) {
      if (caseId === this.selectedCase?.id && this.volumeInfo && !this.volumeLoading) return this.selectedCase
      const selectionKey = `dataset:${caseId}`
      if (this.lastSelectionKey === selectionKey && this.volumeLoading) return this.selectedCase
      this.lastSelectionKey = selectionKey
      const token = this.beginVolumeSwitch('dataset', caseId)
      this.currentRecordContext = null
      this.currentRecord = null
      this.currentStudy = null
      this.currentExamOrder = null
      this.workbenchMode = 'dataset'
      try {
        const res = await backend.get(`/cases/${caseId}`, {
          signal: this.activeVolumeAbortController?.signal
        })
        if (!this.isActiveVolumeToken(token)) return null
        this.selectedCase = res.data.data
        this.selectedSequence = this.selectedCase.sequences?.includes('CT Plain') ? 'CT Plain' : (this.selectedCase.sequences?.[0] || '')
        this.lastMetalPath = this.selectedCase.hasArtifactMask ? this.selectedCase.artifactMaskPath : ''
        await this.loadVolumeInfo(token)
        return this.selectedCase
      } catch (error) {
        if (isRequestCanceled(error)) {
          this.setImageLoadStatus(token, 'cancelled', '影像加载已取消')
          return null
        }
        if (this.isActiveVolumeToken(token)) this.volumeLoading = false
        throw error
      }
    },
    beginVolumeSwitch(mode = '', entityId = '') {
      this.saveWindowForCurrentContext()
      this.activeVolumeAbortController?.abort('volume-switch')
      this.activeVolumeAbortController = new AbortController()
      this.volumeLoadToken += 1
      this.volumeLoading = true
      this.imageLoadState = {
        requestId: `${Date.now()}-${this.volumeLoadToken}`,
        studyId: String(entityId || ''),
        seriesId: '',
        status: 'metadata-loading',
        progress: 5,
        errorMessage: ''
      }
      this.resetImageSourceState()
      clearSliceObjectUrlCache()
      this.render3dRequested = false
      this.autoWindowAppliedKey = ''
      this.refresh3d++
      return this.volumeLoadToken
    },
    debounceSelection(loader) {
      if (this.selectionDebounceTimer) {
        clearTimeout(this.selectionDebounceTimer)
        this.selectionDebounceTimer = null
      }
      if (this.selectionDebounceReject) {
        this.selectionDebounceReject(new DOMException('Selection superseded', 'AbortError'))
        this.selectionDebounceReject = null
      }
      return new Promise((resolve, reject) => {
        this.selectionDebounceReject = reject
        this.selectionDebounceTimer = setTimeout(async () => {
          this.selectionDebounceTimer = null
          this.selectionDebounceReject = null
          try {
            resolve(await loader())
          } catch (error) {
            reject(error)
          }
        }, 220)
      })
    },
    openRecordDebounced(recordId) {
      return this.debounceSelection(() => this.openRecord(recordId))
    },
    openRecordStudyDebounced(recordId, studyId) {
      return this.debounceSelection(() => this.openRecord(recordId, { studyId }))
    },
    selectCaseDebounced(caseId) {
      return this.debounceSelection(() => this.selectCase(caseId))
    },
    cancelActiveRequests(reason = 'cancelled') {
      if (this.selectionDebounceTimer) {
        clearTimeout(this.selectionDebounceTimer)
        this.selectionDebounceTimer = null
      }
      this.selectionDebounceReject?.(new DOMException('Selection cancelled', 'AbortError'))
      this.selectionDebounceReject = null
      this.activeVolumeAbortController?.abort(reason)
      clearSliceObjectUrlCache()
      this.imageLoadState = {
        ...this.imageLoadState,
        status: 'cancelled',
        progress: 0,
        errorMessage: '影像加载已取消'
      }
      this.volumeLoading = false
    },
    isActiveVolumeToken(token) {
      return token === this.volumeLoadToken
    },
    setImageLoadStatus(token, status, errorMessage = '') {
      if (!this.isActiveVolumeToken(token)) return
      this.imageLoadState = {
        ...this.imageLoadState,
        status,
        progress: status === 'ready' ? 100 : status === 'error' ? 0 : this.imageLoadState.progress,
        errorMessage
      }
      this.volumeLoading = status === 'metadata-loading' || status === 'volume-loading'
    },
    resetImageSourceState() {
      this.volumeInfo = null
      this.lastMaskPath = ''
      this.lastMetalPath = ''
      this.showSegmentationOverlay = true
      this.currentVertebraIndex = 0
      this.spineFocusMode = 'spine'
      this.autoWindowEnabled = false
      this.autoCropEnabled = false
      this.trameRunning = false
      this.trameUrl = ''
      this.activeImageTool = null
      this.windowMode = 'auto-preset'
      this.statusText = ''
      this.zIndex = 0
      this.yIndex = 0
      this.xIndex = 0
      this.activeViewport = { plane: 'axial', index: 0 }
    },
    async loadVolumeInfo(token = this.volumeLoadToken) {
      if (!this.currentInputPath) {
        this.setImageLoadStatus(token, 'idle')
        return null
      }
      const requestedInputPath = this.currentInputPath
      let res
      try {
        this.setImageLoadStatus(token, 'metadata-loading')
        res = await python.get('/volume/info', {
          params: {
            inputPath: requestedInputPath,
            caseId: this.selectedCase?.id || '',
            seriesId: this.selectedSequence || this.currentStudy?.studyId || ''
          },
          signal: this.activeVolumeAbortController?.signal
        })
      } catch (error) {
        if (isRequestCanceled(error)) {
          this.setImageLoadStatus(token, 'cancelled', '影像加载已取消')
          return null
        }
        const detail = error?.response?.data?.detail || {}
        if (detail.code === 'ORIGINAL_CT_NOT_FOUND') {
          if (!this.isActiveVolumeToken(token) || requestedInputPath !== this.currentInputPath) return null
          this.volumeInfo = {
            volumeType: 'label_map',
            requestedRole: detail.requestedRole || 'label_map',
            requestedPath: detail.requestedPath || this.currentInputPath,
            missingOriginalCt: true,
            inputWasLabel: true,
            dataStatusMessage: detail.message || '当前序列绑定的是分割标签文件，未找到对应原始 CT。请重新导入或修复原始 CT 文件关联。'
          }
          this.statusText = this.volumeInfo.dataStatusMessage
          this.setImageLoadStatus(token, 'error', this.statusText)
          return
        }
        if (this.isActiveVolumeToken(token)) {
          this.volumeInfo = null
          this.statusText = `影像加载失败：${detail.message || error?.response?.data?.message || error?.message || '未知错误'}`
          this.setImageLoadStatus(token, 'error', this.statusText)
        }
        throw error
      }
      if (!this.isActiveVolumeToken(token) || requestedInputPath !== this.currentInputPath) return null
      this.volumeInfo = normalizeVolumeInfo(res.data)
      if (this.volumeInfo?.inputWasLabel && this.volumeInfo?.labelOverlayPath && !this.lastMaskPath) {
        this.lastMaskPath = this.volumeInfo.labelOverlayPath
      }
      if (!this.lastMaskPath && this.currentStudy?.labelMapPath) {
        this.lastMaskPath = this.currentStudy.labelMapPath
      }
      this.resetIndices()
      this.initializeWindowForCurrentContext()
      this.ensureActiveToolsMatchAnatomy()
      if (this.volumeInfo?.labelOverlayPath && !this.lastMaskPath) {
        this.lastMaskPath = this.volumeInfo.labelOverlayPath
      }
      if (this.isSpineStudy) {
        this.autoCropEnabled = Boolean(this.volumeInfo?.autoCrop?.bbox)
        this.viewerLayoutMode = 'masterDetail'
        this.activeViewport = { plane: 'sagittal', index: this.xIndex }
      }
      this.statusText = '影像加载完成'
      if (import.meta.env.DEV) {
        console.info('[ct] volume ready', {
          caseId: this.selectedCase?.id,
          studyId: this.currentStudy?.studyId,
          seriesId: this.selectedSequence,
          status: this.imageLoadState.status,
          sliceObjectUrls: sliceObjectUrlCacheSize(),
          shape: this.volumeInfo?.shape,
          dtype: this.volumeInfo?.dtype,
          resolvedCtPath: this.volumeInfo?.resolvedCtPath
        })
      }
      this.setImageLoadStatus(token, 'ready')
      return this.volumeInfo
    },
    async changeSequence(sequence) {
      if (sequence === this.selectedSequence && this.volumeInfo && !this.volumeLoading) return this.volumeInfo
      const token = this.beginVolumeSwitch('sequence', sequence)
      this.selectedSequence = sequence
      try {
        return await this.loadVolumeInfo(token)
      } catch (error) {
        if (isRequestCanceled(error)) return null
        throw error
      }
    },
    resetIndices() {
      const center = this.currentVertebra?.index
      if (this.isSpineStudy && center) {
        this.zIndex = Math.max(0, Math.min(this.zMax, Number(center.z) || 0))
        this.yIndex = Math.max(0, Math.min(this.yMax, Number(center.y) || 0))
        this.xIndex = Math.max(0, Math.min(this.xMax, Number(center.x) || 0))
        this.activeViewport = { plane: 'sagittal', index: this.xIndex }
        return
      }
      const bbox = this.volumeInfo?.autoCrop?.bbox
      if (bbox?.z && bbox?.y && bbox?.x) {
        this.zIndex = Math.max(0, Math.min(this.zMax, Math.floor((Number(bbox.z[0]) + Number(bbox.z[1])) / 2)))
        this.yIndex = Math.max(0, Math.min(this.yMax, Math.floor((Number(bbox.y[0]) + Number(bbox.y[1])) / 2)))
        this.xIndex = Math.max(0, Math.min(this.xMax, Math.floor((Number(bbox.x[0]) + Number(bbox.x[1])) / 2)))
      } else {
        this.zIndex = Math.floor(this.zMax / 2)
        this.yIndex = Math.floor(this.yMax / 2)
        this.xIndex = Math.floor(this.xMax / 2)
      }
      this.activeViewport = { plane: 'axial', index: this.zIndex }
    },
    saveWindowForCurrentContext() {
      if (!this.selectedCase && !this.currentRecord) return
      this.windowSettingsByContext = {
        ...this.windowSettingsByContext,
        [this.windowContextKey]: {
          preset: this.windowPreset,
          ww: this.ww,
          wl: this.wl,
          windowByPlane: this.windowByPlane,
          windowMode: this.windowMode
        }
      }
    },
    initializeWindowForCurrentContext(forceDefault = false) {
      const saved = this.windowSettingsByContext[this.windowContextKey]
      if (saved && !forceDefault) {
        this.windowPreset = saved.preset === 'spineClear' ? 'lumbarBone' : (saved.preset || 'custom')
        if (this.windowPreset !== 'custom' && !CT_WINDOW_PRESETS[this.windowPreset]) {
          this.applyDefaultWindowPresetOnce(true)
          return
        }
        this.ww = this.clampWindowWidth(saved.ww)
        this.wl = this.clampWindowLevel(saved.wl)
        this.windowMode = saved.windowMode || (this.windowPreset === 'custom' ? 'manual' : 'preset')
        this.windowByPlane = saved.windowByPlane || {
          axial: { ww: this.ww, wl: this.wl },
          coronal: { ww: this.ww, wl: this.wl },
          sagittal: { ww: this.ww, wl: this.wl }
        }
        return
      }
      this.applyDefaultWindowPresetOnce(forceDefault)
    },
    applyDefaultWindowPresetOnce(force = false) {
      if (!this.volumeInfo || this.volumeInfo.missingOriginalCt || this.volumeInfo.volumeType === 'label_map') return
      const key = this.windowContextKey
      if (!force && this.autoWindowAppliedKey === key) return
      let preset = defaultPresetForAnatomy(this.currentAnatomy, '')
      if (this.isSpineStudy && !['cervical-spine', 'thoracic-spine'].includes(this.currentAnatomy)) {
        preset = 'lumbarBone'
      }
      if (preset && CT_WINDOW_PRESETS[preset]) {
        this.applyWindowPreset(preset, { source: 'auto-preset', save: false })
        this.autoWindowAppliedKey = key
        this.saveWindowForCurrentContext()
        return
      }
      if (this.volumeInfo?.windowSuggestion) {
        this.ww = this.clampWindowWidth(this.volumeInfo.windowSuggestion.ww)
        this.wl = this.clampWindowLevel(this.volumeInfo.windowSuggestion.wl)
        this.windowPreset = 'custom'
        this.windowMode = 'metadata-default'
        this.syncWindowToActiveViewport()
        this.autoWindowAppliedKey = key
        this.saveWindowForCurrentContext()
        return
      }
      this.applyWindowPreset('softTissue', { source: 'auto-preset', save: false })
      this.autoWindowAppliedKey = key
      this.saveWindowForCurrentContext()
    },
    clampWindowWidth(value) {
      const numeric = Number(value)
      if (!Number.isFinite(numeric)) return 80
      return Math.min(5000, Math.max(1, Math.round(numeric)))
    },
    clampWindowLevel(value) {
      const numeric = Number(value)
      if (!Number.isFinite(numeric)) return 40
      return Math.min(3000, Math.max(-1500, Math.round(numeric)))
    },
    setWindowValue(kind, value) {
      if (kind === 'ww') this.ww = this.clampWindowWidth(value)
      else this.wl = this.clampWindowLevel(value)
      this.windowPreset = 'custom'
      this.windowMode = 'manual'
      this.syncWindowToActiveViewport()
      this.saveWindowForCurrentContext()
    },
    adjustWindow(deltaWw = 0, deltaWl = 0) {
      this.setWindowValue('ww', this.ww + deltaWw)
      this.setWindowValue('wl', this.wl + deltaWl)
    },
    applyWindowPreset(preset, options = {}) {
      if (preset === 'spineClear') preset = 'lumbarBone'
      if (LUMBAR_ONLY_WINDOW_PRESETS.includes(preset) && !this.isSpineStudy) {
        preset = defaultPresetForAnatomy(this.currentAnatomy, 'bone') || 'bone'
      }
      this.windowPreset = preset
      if (preset === 'custom') {
        this.windowMode = options.source || 'manual'
        this.syncWindowToActiveViewport()
        if (options.save !== false) this.saveWindowForCurrentContext()
        return
      }
      const allPresets = {
        ...CT_WINDOW_PRESETS
      }
      const config = allPresets[preset]
      if (config) {
        if (this.volumeInfo?.volumeType === 'normalized_image' && this.volumeInfo?.windowSuggestion) {
          this.ww = this.clampWindowWidth(this.volumeInfo.windowSuggestion.ww)
          this.wl = this.clampWindowLevel(this.volumeInfo.windowSuggestion.wl)
        } else {
          this.ww = this.clampWindowWidth(config.windowWidth)
          this.wl = this.clampWindowLevel(config.windowLevel)
        }
        this.windowMode = options.source || 'preset'
        this.syncWindowToActiveViewport()
        if (options.save !== false) this.saveWindowForCurrentContext()
      }
    },
    toggleAutoWindow() {
      if (this.volumeInfo?.volumeType === 'label_map') {
        this.statusText = '当前文件为分割标注，自动窗宽不可用于原始 CT 诊断。'
        return
      }
      this.autoWindowEnabled = !this.autoWindowEnabled
      if (this.autoWindowEnabled && this.volumeInfo?.windowSuggestion) {
        this.ww = this.clampWindowWidth(this.volumeInfo.windowSuggestion.ww)
        this.wl = this.clampWindowLevel(this.volumeInfo.windowSuggestion.wl)
        this.windowPreset = 'custom'
        this.windowMode = 'metadata-default'
        this.syncWindowToActiveViewport()
      }
      this.refresh3d++
    },
    toggleAutoCrop() {
      this.autoCropEnabled = !this.autoCropEnabled
      this.spineFocusMode = this.autoCropEnabled ? 'spine' : 'full'
      this.refresh3d++
    },
    applySpineLayout() {
      if (!this.isSpineStudy) return
      this.resetIndices()
      this.viewerLayoutMode = 'masterDetail'
      this.activeViewport = { plane: 'sagittal', index: this.xIndex }
      this.refresh3d++
    },
    resetSpineView() {
      this.autoWindowEnabled = false
      this.autoCropEnabled = Boolean(this.volumeInfo?.autoCrop?.bbox)
      this.spineFocusMode = this.autoCropEnabled ? 'spine' : 'full'
      this.applyDefaultWindowPresetOnce(true)
      this.resetIndices()
      this.viewerLayoutMode = this.isSpineStudy ? 'masterDetail' : 'diagnostic'
      this.refresh3d++
    },
    setSpineFocusMode(mode) {
      if (!this.isSpineStudy) return
      this.spineFocusMode = mode || 'spine'
      this.autoCropEnabled = this.spineFocusMode !== 'full' && Boolean(this.volumeInfo?.autoCrop?.bbox)
      if (this.spineFocusMode === 'vertebra') this.focusCurrentVertebra()
      else this.resetIndices()
      this.refresh3d++
    },
    toggleSegmentationOverlay() {
      if (!this.hasSpineOverlay) return
      this.showSegmentationOverlay = !this.showSegmentationOverlay
      this.refresh3d++
    },
    focusCurrentVertebra() {
      const center = this.currentVertebra?.index
      if (!center) return
      this.zIndex = Math.max(0, Math.min(this.zMax, Number(center.z) || 0))
      this.yIndex = Math.max(0, Math.min(this.yMax, Number(center.y) || 0))
      this.xIndex = Math.max(0, Math.min(this.xMax, Number(center.x) || 0))
      this.activeViewport = { plane: 'sagittal', index: this.xIndex }
      this.spineFocusMode = 'vertebra'
      this.autoCropEnabled = Boolean(this.volumeInfo?.autoCrop?.bbox)
      this.refresh3d++
    },
    focusVertebra(index) {
      if (!this.vertebraCenters.length) return
      this.currentVertebraIndex = Math.max(0, Math.min(this.vertebraCenters.length - 1, Number(index) || 0))
      this.focusCurrentVertebra()
    },
    focusNextVertebra(direction = 1) {
      if (!this.vertebraCenters.length) return
      this.focusVertebra(this.currentVertebraIndex + direction)
    },
    setActiveModule(module) {
      this.activeModule = module
    },
    toggleNavCollapsed() {
      this.navCollapsed = !this.navCollapsed
      localStorage.setItem('ct_nav_collapsed', String(this.navCollapsed))
    },
    toggleAssistantPanel(tab = 'aiDiagnosis') {
      if (!this.assistantPanelVisible) {
        this.assistantPanelVisible = true
        this.assistantPanelTab = tab
        return
      }
      if (this.assistantPanelTab === tab) {
        this.assistantPanelVisible = false
        return
      }
      this.assistantPanelTab = tab
    },
    openAssistantPanel(tab = 'aiDiagnosis') {
      this.assistantPanelVisible = true
      this.assistantPanelTab = tab
    },
    closeRightPanel() {
      this.assistantPanelVisible = false
    },
    openVolumeImmersive() {
      this.isVolumeImmersive = true
      this.request3dRender()
    },
    closeVolumeImmersive() {
      this.isVolumeImmersive = false
    },
    request3dRender() {
      if (!this.currentInputPath || !this.volumeInfo) return
      this.render3dRequested = true
      this.refresh3d++
    },
    currentAnnotationKey() {
      return `${this.selectedCase?.id || 'no-case'}::${this.selectedSequence || 'default'}`
    },
    annotationsForCurrentCase() {
      return this.annotationsByCase[this.currentAnnotationKey()] || []
    },
    annotationsForViewport(plane = this.activeViewport.plane, index = this.activeViewport.index) {
      return this.annotationsForCurrentCase().filter((item) => item.plane === plane && Number(item.index) === Number(index))
    },
    setActiveViewport(viewport) {
      this.activeViewport = {
        plane: viewport?.plane || this.activeViewport.plane || 'axial',
        index: Number(viewport?.index ?? this.activeViewport.index ?? 0)
      }
    },
    setActiveImageTool(tool) {
      if (tool && !this.isImageToolEnabled(tool)) return
      this.activeImageTool = this.activeImageTool === tool ? null : tool
    },
    ensureActiveToolsMatchAnatomy() {
      if (!this.isSpineStudy) {
        if (LUMBAR_ONLY_WINDOW_PRESETS.includes(this.windowPreset)) {
          this.applyDefaultWindowPresetOnce(true)
        }
        if (this.viewerLayoutMode === 'masterDetail') {
          this.viewerLayoutMode = 'diagnostic'
        }
        this.autoCropEnabled = false
      }
    },
    clearActiveImageTool() {
      this.activeImageTool = null
    },
    setToolbarCollapsed(value) {
      this.toolbarCollapsed = Boolean(value)
      localStorage.setItem('ct-toolbar-collapsed', String(this.toolbarCollapsed))
    },
    toggleToolbarCollapsed() {
      this.setToolbarCollapsed(!this.toolbarCollapsed)
    },
    setViewerLayoutMode(mode) {
      if (!this.isImageToolEnabled('layout')) return
      this.viewerLayoutMode = mode || 'diagnostic'
    },
    toggleSyncEnabled() {
      if (!this.isImageToolEnabled('sync')) return
      if (this.syncEnabled) {
        this.windowByPlane = {
          axial: { ww: this.ww, wl: this.wl },
          coronal: { ww: this.ww, wl: this.wl },
          sagittal: { ww: this.ww, wl: this.wl }
        }
      }
      this.syncEnabled = !this.syncEnabled
      localStorage.setItem('ct-toolbar-sync-enabled', String(this.syncEnabled))
    },
    syncWindowToActiveViewport() {
      if (this.syncEnabled) {
        this.windowByPlane = {
          axial: { ww: this.ww, wl: this.wl },
          coronal: { ww: this.ww, wl: this.wl },
          sagittal: { ww: this.ww, wl: this.wl }
        }
        return
      }
      const plane = this.activeViewport.plane || 'axial'
      this.windowByPlane = {
        ...this.windowByPlane,
        [plane]: { ww: this.ww, wl: this.wl }
      }
    },
    toggleLinkEnabled() {
      if (!this.isImageToolEnabled('link')) return
      this.linkEnabled = !this.linkEnabled
      localStorage.setItem('ct-toolbar-link-enabled', String(this.linkEnabled))
    },
    toggleImageInfo() {
      this.showImageInfo = !this.showImageInfo
      localStorage.setItem('ct-toolbar-show-image-info', String(this.showImageInfo))
      this.annotationRevision++
    },
    toggleAiOverlay() {
      this.showAiOverlay = !this.showAiOverlay
      this.annotationRevision++
    },
    addViewportAnnotation(annotation) {
      if (annotation?.type && !this.isImageToolEnabled(annotation.type)) return
      const key = this.currentAnnotationKey()
      const current = this.annotationsByCase[key] || []
      this.annotationsByCase[key] = [
        ...current,
        {
          id: `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
          createdAt: Date.now(),
          ...annotation
        }
      ]
      this.annotationRevision++
    },
    clearCurrentAnnotations() {
      this.annotationsByCase[this.currentAnnotationKey()] = []
      this.annotationRevision++
    },
    clearCurrentViewportAnnotations() {
      const key = this.currentAnnotationKey()
      const plane = this.activeViewport.plane
      const index = Number(this.activeViewport.index)
      this.annotationsByCase[key] = (this.annotationsByCase[key] || []).filter((item) => item.plane !== plane || Number(item.index) !== index)
      this.annotationRevision++
    },
    removeAnnotation(annotationId) {
      const key = this.currentAnnotationKey()
      this.annotationsByCase[key] = (this.annotationsByCase[key] || []).filter((item) => item.id !== annotationId)
      this.annotationRevision++
    },
    resetImageView() {
      if (!this.isImageToolEnabled('resetView')) return
      this.initializeWindowForCurrentContext(true)
      this.resetIndices()
      this.ensureActiveToolsMatchAnatomy()
      this.refresh3d++
    },
    isImageToolEnabled(key) {
      return this.enabledImageTools[key] !== false
    },
    setImageToolEnabled(key, enabled) {
      this.enabledImageTools = {
        ...this.enabledImageTools,
        [key]: Boolean(enabled)
      }
      localStorage.setItem(ENABLED_IMAGE_TOOLS_STORAGE_KEY, JSON.stringify(this.enabledImageTools))
      if (this.activeImageTool === key && !enabled) {
        this.activeImageTool = null
      }
    },
    resetImageToolSettings() {
      this.enabledImageTools = { ...DEFAULT_ENABLED_IMAGE_TOOLS }
      localStorage.setItem(ENABLED_IMAGE_TOOLS_STORAGE_KEY, JSON.stringify(this.enabledImageTools))
    },
    toggleViewerLayout(mode) {
      if (mode === 'volumeImmersive') {
        if (this.isVolumeImmersive) {
          this.closeVolumeImmersive()
        } else {
          this.openVolumeImmersive()
        }
        return
      }
      this.viewerLayoutMode = this.viewerLayoutMode === mode ? 'diagnostic' : mode
      this.refresh3d++
    },
    maskPathForContext(value) {
      if (!value) return ''
      return value.split('/').slice(-3).join('/')
    },
    sanitizeInputPath(value) {
      if (!value) return ''
      return {
        caseId: this.selectedCase?.id || '',
        sequence: this.selectedSequence || '',
        basename: value.split('/').filter(Boolean).slice(-3).join('/')
      }
    },
    buildAiPageContext() {
      const consensus = this.selectedCase?.consensus || []
      const contextKey = [
        this.currentRecord?.patientId || this.selectedCase?.patientId || '',
        this.currentRecord?.appointmentId || '',
        this.currentRecord?.recordId || this.selectedCase?.recordId || '',
        this.currentStudy?.studyId || this.selectedCase?.studyId || '',
        this.selectedSequence || this.currentStudy?.seriesDescription || '',
        this.windowPreset,
        this.zIndex,
        this.yIndex,
        this.xIndex
      ].join(':')
      return {
        contextKey,
        caseId: this.selectedCase?.id || '',
        recordId: this.currentRecord?.recordId || this.selectedCase?.recordId || null,
        studyId: this.currentStudy?.studyId || this.selectedCase?.studyId || null,
        seriesId: this.selectedSequence || this.currentStudy?.seriesDescription || '',
        appointmentId: this.currentRecord?.appointmentId || null,
        examOrderId: this.currentExamOrder?.examOrderId || this.currentStudy?.examOrderId || null,
        patientId: this.currentRecord?.patientId || this.selectedCase?.patientId || null,
        record: this.currentRecord || null,
        examOrder: this.currentExamOrder || null,
        imagingStudy: this.currentStudy || null,
        existingReport: this.currentStudy?.aiReport || this.currentStudy?.report || null,
        caseNumber: this.selectedCase?.number || null,
        category: this.selectedCase?.category || '',
        selectedSequence: this.selectedSequence || '',
        currentInputPath: this.sanitizeInputPath(this.currentInputPath),
        volumeInfo: this.volumeInfo ? {
          shape: this.volumeInfo.shape,
          size: this.volumeInfo.size,
          spacing: this.volumeInfo.spacing,
          pixelType: this.volumeInfo.pixelType,
          dtype: this.volumeInfo.dtype,
          min: this.volumeInfo.min,
          max: this.volumeInfo.max,
          volumeType: this.volumeInfo.volumeType,
          baseImageRole: this.volumeInfo.baseImageRole,
          isHU: this.volumeInfo.isHU,
          inputWasLabel: this.volumeInfo.inputWasLabel,
          missingOriginalCt: this.volumeInfo.missingOriginalCt,
          labelOverlayPath: this.maskPathForContext(this.volumeInfo.labelOverlayPath),
          resolvedImagePath: this.sanitizeInputPath(this.volumeInfo.resolvedImagePath),
          resolvedCtPath: this.sanitizeInputPath(this.volumeInfo.resolvedCtPath),
          hasLabelMap: Boolean(this.volumeInfo.labelOverlayPath),
          studyBaseImagePath: this.sanitizeInputPath(this.currentStudy?.baseImagePath),
          studyLabelMapPath: this.maskPathForContext(this.currentStudy?.labelMapPath),
          labelRange: this.volumeInfo.labelRange,
          bodyPartHint: this.volumeInfo.bodyPartHint
        } : null,
        window: {
          ww: this.ww,
          wl: this.wl,
          preset: this.windowPreset,
          windowPreset: this.windowPreset
        },
        filterMode: this.filterMode,
        resultMode: this.resultMode,
        currentSlice: {
          axial: this.zIndex,
          coronal: this.yIndex,
          sagittal: this.xIndex
        },
        probabilities: this.selectedCase?.probabilities || {},
        consensus,
        processingOutputs: {
          segmentationMaskPath: this.maskPathForContext(this.lastMaskPath),
          metalArtifactMaskPath: this.maskPathForContext(this.lastMetalPath)
        },
        pythonReady: this.pythonReady,
        statusText: this.statusText || ''
      }
    },
    async buildCtVisionImages() {
      if (!this.pythonReady || !this.currentInputPath || !this.volumeInfo || this.volumeInfo.missingOriginalCt || this.volumeInfo.inputWasLabel || this.volumeInfo.volumeType === 'label_map') {
        return []
      }
      const common = {
        inputPath: this.currentInputPath,
        filterMode: this.filterMode,
        variance: this.variance,
        resultMode: this.resultMode,
        edgeMethod: 'sobel',
        edgeThreshold: 80,
        autoWindow: this.autoWindowEnabled,
        autoCrop: this.autoCropEnabled,
        ww: this.ww,
        wl: this.wl
      }
      const primaryPlane = this.isLumbarStudy ? 'sagittal' : 'axial'
      const planes = [
        { view: 'AXIAL', plane: 'axial', index: this.zIndex, count: this.zMax + 1, role: primaryPlane === 'axial' ? 'PRIMARY' : 'SECONDARY', note: this.isLumbarStudy ? '轴位用于复核椎间盘、椎管、侧隐窝和神经孔' : '轴位关键层面' },
        { view: 'CORONAL', plane: 'coronal', index: this.yIndex, count: this.yMax + 1, role: primaryPlane === 'coronal' ? 'PRIMARY' : 'SECONDARY', note: '冠状位辅助观察整体结构' },
        { view: 'SAGITTAL', plane: 'sagittal', index: this.xIndex, count: this.xMax + 1, role: primaryPlane === 'sagittal' ? 'PRIMARY' : 'SECONDARY', note: this.isLumbarStudy ? '腰椎矢状位主视图，用于观察椎体排列、椎间隙和椎管' : '矢状位辅助层面' }
      ]
      const images = []
      for (const item of planes) {
        const url = imageUrl(this.pythonBase, '/api/volume/slice.png', { ...common, plane: item.plane, index: item.index })
        images.push({
          view: item.view,
          sliceIndex: item.index,
          sliceCount: item.count,
          role: item.role,
          windowWidth: this.ww,
          windowLevel: this.wl,
          windowPreset: this.windowPreset,
          mimeType: 'image/png',
          dataUrl: await this.fetchVisionDataUrl(url),
          overlay: false,
          note: item.note
        })
      }
      if (this.isLumbarStudy && this.overlayMaskPath) {
        try {
          const overlayUrl = imageUrl(this.pythonBase, '/api/volume/slice.png', { ...common, plane: 'sagittal', index: this.xIndex, overlayMaskPath: this.overlayMaskPath })
          images.push({
            view: 'SAGITTAL',
            sliceIndex: this.xIndex,
            sliceCount: this.xMax + 1,
            role: 'OVERLAY_REFERENCE',
            windowWidth: this.ww,
            windowLevel: this.wl,
            windowPreset: this.windowPreset,
            mimeType: 'image/png',
            dataUrl: await this.fetchVisionDataUrl(overlayUrl),
            overlay: true,
            note: '彩色区域为系统椎体分割标签，仅作定位辅助，不代表病灶或正式诊断'
          })
        } catch (error) {
          console.warn('[ct-vision] overlay image skipped', error?.message || error)
        }
      }
      return images
    },
    async fetchVisionDataUrl(url) {
      const token = localStorage.getItem('token')
      const response = await fetch(url, {
        headers: token ? { Authorization: String(token).startsWith('Bearer ') ? token : `Bearer ${token}` } : {}
      })
      if (!response.ok) throw new Error(`影像切片准备失败：HTTP ${response.status}`)
      const blob = await response.blob()
      if (!blob.type.startsWith('image/')) throw new Error('影像切片准备失败：返回内容不是图片')
      if (blob.size > 2_000_000) throw new Error('影像切片超过 AI 分析大小限制')
      return await new Promise((resolve, reject) => {
        const reader = new FileReader()
        reader.onload = () => resolve(String(reader.result || ''))
        reader.onerror = () => reject(reader.error || new Error('图片读取失败'))
        reader.readAsDataURL(blob)
      })
    },
    async runSegmentation(params) {
      const res = await python.post('/segment/threshold', {
        inputPath: this.currentInputPath,
        caseId: this.selectedCase?.id || '',
        sequence: this.selectedSequence || '',
        ...params
      })
      this.lastMaskPath = res.data.maskPath
      this.statusText = `三维分割完成，体素数 ${res.data.voxels}`
      this.refresh3d++
      return res.data
    },
    async runMetal(params) {
      const res = await python.post('/artifact/metal', {
        inputPath: this.currentInputPath,
        caseId: this.selectedCase?.id || '',
        sequence: this.selectedSequence || '',
        ...params
      })
      this.lastMetalPath = res.data.maskPath
      const top = (res.data.topSlices || []).map((item) => `${item.index}(${item.voxels})`).join(', ')
      this.statusText = `金属伪影检测完成，体素数 ${res.data.voxels}${top ? `，明显层 ${top}` : ''}`
      this.refresh3d++
      return res.data
    },
    async exportMontage() {
      const res = await python.post('/export/montage', {
        inputPath: this.currentInputPath,
        caseId: this.selectedCase?.id || '',
        sequence: this.selectedSequence || '',
        ww: this.ww,
        wl: this.wl
      })
      this.statusText = `多切片报告已保存: ${res.data.path}`
      return res.data
    },
    async startTrame(params = {}) {
      const res = await python.post('/trame/start', {
        inputPath: this.currentInputPath,
        caseId: this.selectedCase?.id || '',
        sequence: this.selectedSequence || '',
        host: params.host || '127.0.0.1',
        port: params.port || 9590,
        forceRestart: params.forceRestart ?? false
      })
      this.trameUrl = res.data.url
      this.trameRunning = Boolean(res.data.running)
      this.statusText = `交互3D已启动: ${res.data.url}`
      return res.data
    },
    async checkTrame(params = {}) {
      const res = await python.get('/trame/status', {
        params: {
          host: params.host || '127.0.0.1',
          port: params.port || 9590
        }
      })
      this.trameUrl = res.data.url
      this.trameRunning = Boolean(res.data.running)
      return res.data
    },
    async stopTrame(params = {}) {
      const res = await python.post('/trame/stop', {
        port: params.port || 9590
      })
      this.trameRunning = false
      this.trameUrl = ''
      return res.data
    }
  }
})
