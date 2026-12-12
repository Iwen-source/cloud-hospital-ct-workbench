import { defineStore } from 'pinia'
import {
  backend,
  python,
  getPythonPublicBase,
  pythonBaseCandidates,
  setPythonBase,
  unwrapItems,
  unwrapResponse,
  isRequestCanceled,
  imageUrl
} from '../api/client'
import { cancelRequestGroup } from '../../../api/requestControl'
import { DEFAULT_ENABLED_IMAGE_TOOLS } from '../modules/tools/imageToolConfig'
import { defaultPresetForAnatomy, isLumbarAnatomy, LUMBAR_ONLY_WINDOW_PRESETS, normalizeAnatomy } from '../modules/imaging/anatomy'
import { clearSliceObjectUrlCache, sliceObjectUrlCacheSize } from '../modules/imaging/sliceObjectUrlCache'

const ENABLED_IMAGE_TOOLS_STORAGE_KEY = 'ct-enabled-image-tools'
const CT_WINDOW_PRESETS = {
  brain: [80, 40],
  soft: [350, 50],
  bone: [2000, 400],
  lung: [1500, -600],
  lumbarBone: [1800, 400],
  strongBone: [2500, 500],
  lumbarSoft: [400, 40],
  disc: [600, 100]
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
  const data = unwrapResponse(payload) || payload || {}
  const shape = Array.isArray(data.shape)
    ? data.shape.map((item) => Number(item) || 0)
    : [
        Number(data.axial?.sliceCount ?? data.sliceCount ?? data.depth ?? 0) || 0,
        Number(data.coronal?.sliceCount ?? data.height ?? 0) || 0,
        Number(data.sagittal?.sliceCount ?? data.width ?? 0) || 0
      ]
  const safeShape = shape.length >= 3 && shape.every((item) => item > 0) ? shape : [0, 0, 0]
  return {
    ...data,
    shape: safeShape,
    sliceCount: Number(data.sliceCount ?? safeShape[0]) || 0,
    axial: { ...(data.axial || {}), sliceCount: Number(data.axial?.sliceCount ?? safeShape[0]) || 0 },
    coronal: { ...(data.coronal || {}), sliceCount: Number(data.coronal?.sliceCount ?? safeShape[1]) || 0 },
    sagittal: { ...(data.sagittal || {}), sliceCount: Number(data.sagittal?.sliceCount ?? safeShape[2]) || 0 }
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
    pythonServiceUrl: '',
    lastMaskPath: '',
    lastMetalPath: '',
    trameUrl: '',
    trameRunning: false,
    statusText: '',
    windowPreset: 'brain',
    windowSource: 'preset:brain',
    windowMode: 'auto-preset',
    autoWindowAppliedKey: '',
    windowSettingsByContext: {},
    autoWindowEnabled: false,
    autoCropEnabled: false,
    ww: 80,
    wl: 40,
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
    pythonBase: (state) => state.pythonServiceUrl || getPythonPublicBase(),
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
    overlayMaskPath: (state) => state.lastMetalPath || state.lastMaskPath || state.volumeInfo?.labelOverlayPath || state.currentStudy?.labelMapPath || '',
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
      state.currentStudy?.studyDescription,
      state.currentStudy?.seriesDescription,
      state.currentStudy?.protocolName,
      state.currentStudy?.studyPath,
      state.currentStudy?.filePath,
      state.selectedCase?.bodyPart,
      state.selectedCase?.summary,
      state.selectedCase?.path,
      state.selectedSequence,
      state.volumeInfo?.resolvedCtPath,
      state.volumeInfo?.filePath,
      state.volumeInfo?.bodyPartHint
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
    activeWindowPresets() {
      const labels = {
        brain: '脑窗',
        lung: '肺窗',
        bone: '骨窗',
        soft: '软组织',
        lumbarBone: '腰椎骨窗',
        strongBone: '强骨窗',
        lumbarSoft: '腰椎软窗',
        disc: '椎间盘窗'
      }
      const entries = Object.keys(CT_WINDOW_PRESETS).filter((value) => this.isLumbarStudy || !LUMBAR_ONLY_WINDOW_PRESETS.includes(value))
      return [
        ...entries.map((value) => ({ value, label: labels[value] || value })),
        { value: 'custom', label: '自定义' }
      ]
    }
  },
  actions: {
    async loadConfig() {
      try {
        const res = await backend.get('/config')
        this.config = unwrapResponse(res.data)
        this.pythonServiceUrl = setPythonBase(this.config?.pythonServiceUrl)
      } catch (error) {
        if (isRequestCanceled(error)) return null
        if (this.isActiveVolumeToken(token)) this.volumeLoading = false
        throw error
      }
    },
    async checkPython() {
      for (const baseUrl of pythonBaseCandidates(this.config?.pythonServiceUrl || this.pythonServiceUrl)) {
        try {
          this.pythonServiceUrl = setPythonBase(baseUrl)
          await python.get('/health', { requestGroup: 'ct-python-health', dedupeKey: `health:${baseUrl}` })
          this.pythonReady = true
          this.statusText = 'Python 影像服务连接正常'
          return true
        } catch (error) {
          if (isRequestCanceled(error)) return this.pythonReady
        }
      }
      this.pythonReady = false
      this.statusText = 'Python 影像服务未连接，请确认 8018 服务或网关转发状态'
      return false
    },
    async loadCases() {
      this.loading = true
      try {
        const res = await backend.get('/cases', { params: { keyword: this.keyword, page: this.page, size: this.size } })
        const page = unwrapItems(res.data)
        this.cases = page.items
        this.total = page.total
        if (!this.selectedCase && this.cases.length) {
          await this.selectCase(this.cases[0].id)
        }
      } catch (error) {
        if (isRequestCanceled(error)) return
        throw error
      } finally {
        this.loading = false
      }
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
        const page = unwrapItems(res.data)
        this.records = page.items || []
        this.recordsTotal = page.total || 0
      } catch (error) {
        if (isRequestCanceled(error)) return
        throw error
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
        const context = unwrapResponse(res.data)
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
        this.workbenchMode = 'database'
        this.applyRecordContextAsCase(context)
        this.lastMaskPath = ''
        this.lastMetalPath = ''
        this.trameRunning = false
        this.trameUrl = ''
        this.volumeInfo = null
        this.activeImageTool = null
        await this.loadVolumeInfo(token)
        this.resetIndices()
        return context
      } catch (error) {
        if (isRequestCanceled(error)) return null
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
        sourceType: study.sourceType || 'dicom',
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
    async openPatientImaging(patientId) {
      if (!patientId) return null
      const res = await backend.get(`/workbench/patients/${patientId}/imaging`)
      const data = unwrapResponse(res.data)
      if (!data?.hasImaging || !data.recordId) return data
      await this.openRecord(data.recordId)
      return data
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
        this.selectedCase = unwrapResponse(res.data)
        this.selectedSequence = this.selectedCase.sequences?.includes('CT Plain') ? 'CT Plain' : (this.selectedCase.sequences?.[0] || '')
        this.lastMaskPath = ''
        this.lastMetalPath = this.selectedCase.hasArtifactMask ? this.selectedCase.artifactMaskPath : ''
        this.activeImageTool = null
        await this.loadVolumeInfo(token)
        this.resetIndices()
      } catch (error) {
        if (isRequestCanceled(error)) return null
        if (this.isActiveVolumeToken(token)) this.volumeLoading = false
        throw error
      }
    },
    beginVolumeSwitch(mode = '', entityId = '') {
      this.saveWindowForCurrentContext()
      this.volumeLoadToken += 1
      this.activeVolumeAbortController?.abort('volume-switch')
      this.activeVolumeAbortController = new AbortController()
      cancelRequestGroup('ct-python-volume')
      cancelRequestGroup('ct-blob')
      clearSliceObjectUrlCache()
      this.volumeLoading = true
      this.imageLoadState = {
        requestId: `${Date.now()}-${this.volumeLoadToken}`,
        studyId: String(entityId || ''),
        seriesId: '',
        status: 'metadata-loading',
        progress: 5,
        errorMessage: ''
      }
      this.render3dRequested = false
      this.autoWindowAppliedKey = ''
      this.windowMode = 'auto-preset'
      this.refresh3d += 1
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
    async openEntryContext(params = {}) {
      const patientId = params.patientId
      if (!patientId) return null
      const selectionKey = `entry:${patientId}:${params.appointmentId || ''}:${params.recordId || ''}:${params.examOrderId || ''}:${params.studyId || ''}:${params.seriesId || ''}`
      this.lastSelectionKey = selectionKey
      const token = this.beginVolumeSwitch('entry', selectionKey)
      try {
        const res = await backend.get('/workbench/entry-context', {
          params: {
            patientId,
            appointmentId: params.appointmentId || undefined,
            recordId: params.recordId || undefined,
            examOrderId: params.examOrderId || undefined,
            studyId: params.studyId || undefined,
            seriesId: params.seriesId || undefined,
            caseId: params.caseId || undefined
          },
          signal: this.activeVolumeAbortController?.signal
        })
        if (!this.isActiveVolumeToken(token)) return null
        const context = unwrapResponse(res.data)
        this.currentRecordContext = context
        this.currentRecord = context.record
        this.currentStudy = context.imagingStudies?.[0] || null
        this.currentExamOrder = context.examOrders?.find((item) => String(item.examOrderId) === String(this.currentStudy?.examOrderId)) || context.examOrders?.[0] || null
        this.workbenchMode = 'database'
        this.applyRecordContextAsCase(context)
        if (params.seriesId && this.selectedCase?.sequences?.includes(params.seriesId)) {
          this.selectedSequence = params.seriesId
        }
        this.lastMaskPath = ''
        this.lastMetalPath = ''
        this.trameRunning = false
        this.trameUrl = ''
        this.volumeInfo = null
        this.activeImageTool = null
        await this.loadVolumeInfo(token)
        this.resetIndices()
        return context
      } catch (error) {
        if (isRequestCanceled(error)) return null
        if (this.isActiveVolumeToken(token)) this.volumeLoading = false
        throw error
      }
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
      cancelRequestGroup('ct-python-volume')
      cancelRequestGroup('ct-blob')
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
    async loadVolumeInfo(token = this.volumeLoadToken) {
      if (!this.currentInputPath) {
        if (this.isActiveVolumeToken(token)) this.volumeLoading = false
        return null
      }
      const requestedInputPath = this.currentInputPath
      let lastError = null
      for (const baseUrl of pythonBaseCandidates(this.config?.pythonServiceUrl || this.pythonServiceUrl)) {
        try {
          if (!this.isActiveVolumeToken(token) || requestedInputPath !== this.currentInputPath) return null
          this.pythonServiceUrl = setPythonBase(baseUrl)
          const res = await python.get('/volume/info', {
            params: { inputPath: requestedInputPath },
            signal: this.activeVolumeAbortController?.signal,
            requestGroup: 'ct-python-volume',
            dedupeKey: `volume-info:${baseUrl}:${requestedInputPath}`
          })
          if (!this.isActiveVolumeToken(token) || requestedInputPath !== this.currentInputPath) return null
          this.volumeInfo = normalizeVolumeInfo(res.data)
          this.pythonReady = true
          this.statusText = '影像加载完成'
          this.imageLoadState = {
            ...this.imageLoadState,
            status: 'ready',
            progress: 100,
            errorMessage: ''
          }
          if (import.meta.env.DEV) {
            console.info('[ct] volume ready', {
              caseId: this.selectedCase?.id,
              studyId: this.currentStudy?.studyId,
              seriesId: this.selectedSequence,
              sliceObjectUrls: sliceObjectUrlCacheSize(),
              shape: this.volumeInfo?.shape,
              dtype: this.volumeInfo?.dtype,
              resolvedCtPath: this.volumeInfo?.resolvedCtPath
            })
          }
          this.applyStudyDisplayDefaults()
          this.resetIndices()
          this.ensureActiveToolsMatchAnatomy()
          return this.volumeInfo
        } catch (error) {
          if (isRequestCanceled(error)) return null
          lastError = error
        } finally {
          if (this.isActiveVolumeToken(token)) {
            this.volumeLoading = false
          }
        }
      }
      if (!this.isActiveVolumeToken(token)) return null
      this.pythonReady = false
      this.statusText = `影像加载失败：${lastError?.response?.data?.detail || lastError?.response?.data?.message || lastError?.message || 'Python 服务不可用'}`
      this.imageLoadState = {
        ...this.imageLoadState,
        status: 'error',
        progress: 0,
        errorMessage: this.statusText
      }
      this.volumeInfo = null
      this.resetIndices()
      throw lastError
    },
    async changeSequence(sequence) {
      const token = this.beginVolumeSwitch()
      this.selectedSequence = sequence
      this.lastMaskPath = ''
      this.trameRunning = false
      this.trameUrl = ''
      this.activeImageTool = null
      try {
        await this.loadVolumeInfo(token)
      } catch (error) {
        if (isRequestCanceled(error)) return null
        throw error
      }
    },
    resetIndices() {
      this.zIndex = Math.floor(this.zMax / 2)
      this.yIndex = Math.floor(this.yMax / 2)
      this.xIndex = Math.floor(this.xMax / 2)
      this.activeViewport = this.viewerLayoutMode === 'lumbar' ? { plane: 'sagittal', index: this.xIndex } : { plane: 'axial', index: this.zIndex }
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
          windowMode: this.windowMode,
          windowSource: this.windowSource
        }
      }
    },
    applyStudyDisplayDefaults() {
      const saved = this.windowSettingsByContext[this.windowContextKey]
      if (saved) {
        this.windowPreset = saved.preset || 'custom'
        this.ww = Math.max(1, Math.round(Number(saved.ww || this.ww)))
        this.wl = Math.round(Number(saved.wl || this.wl))
        this.windowByPlane = saved.windowByPlane || {
          axial: { ww: this.ww, wl: this.wl },
          coronal: { ww: this.ww, wl: this.wl },
          sagittal: { ww: this.ww, wl: this.wl }
        }
        this.windowMode = saved.windowMode || (this.windowPreset === 'custom' ? 'manual' : 'preset')
        this.windowSource = saved.windowSource || `${this.windowMode}:${this.windowPreset}`
        return
      }
      this.applyDefaultWindowPresetOnce(true)
      this.autoCropEnabled = this.isLumbarStudy
      this.viewerLayoutMode = this.isLumbarStudy ? 'lumbar' : 'diagnostic'
      if (this.isLumbarStudy) this.activeViewport = { plane: 'sagittal', index: this.xIndex }
    },
    applyDefaultWindowPresetOnce(force = false) {
      if (!this.volumeInfo || this.volumeInfo.missingOriginalCt || this.volumeInfo.volumeType === 'label_map' || this.volumeInfo.labelLike) return
      const key = this.windowContextKey
      if (!force && this.autoWindowAppliedKey === key) return
      const preset = defaultPresetForAnatomy(this.currentAnatomy, '')
      if (preset && CT_WINDOW_PRESETS[preset]) {
        this.applyWindowPreset(preset, { source: 'auto-preset', save: false })
      } else if (this.volumeInfo?.windowSuggestion || this.volumeInfo?.intensity?.window) {
        this.applyAutoWindow({ source: 'metadata-default', save: false })
      } else {
        this.applyWindowPreset('soft', { source: 'auto-preset', save: false })
      }
      this.autoWindowAppliedKey = key
      this.saveWindowForCurrentContext()
    },
    applyWindowPreset(preset, options = {}) {
      if (LUMBAR_ONLY_WINDOW_PRESETS.includes(preset) && !this.isLumbarStudy) {
        preset = defaultPresetForAnatomy(this.currentAnatomy, 'bone') || 'bone'
      }
      this.windowPreset = preset
      this.autoWindowEnabled = false
      if (CT_WINDOW_PRESETS[preset]) {
        this.ww = CT_WINDOW_PRESETS[preset][0]
        this.wl = CT_WINDOW_PRESETS[preset][1]
        this.windowMode = options.source || 'preset'
        this.windowSource = `${this.windowMode}:${preset}`
        this.syncWindowToActiveViewport()
        if (options.save !== false) this.saveWindowForCurrentContext()
      }
    },
    setWindowValue(kind, value) {
      const numeric = Number(value)
      if (!Number.isFinite(numeric)) return
      if (kind === 'ww') this.ww = Math.min(5000, Math.max(1, Math.round(numeric)))
      else this.wl = Math.min(3000, Math.max(-1500, Math.round(numeric)))
      this.windowPreset = 'custom'
      this.windowMode = 'manual'
      this.windowSource = 'manual:custom'
      this.autoWindowEnabled = false
      this.syncWindowToActiveViewport()
      this.saveWindowForCurrentContext()
    },
    applyAutoWindow(options = {}) {
      const suggestion = this.volumeInfo?.windowSuggestion || this.volumeInfo?.intensity?.window
      if (!suggestion) return
      this.windowPreset = 'auto'
      this.autoWindowEnabled = true
      this.ww = Math.max(1, Math.round(Number(suggestion.ww || 1)))
      this.wl = Math.round(Number(suggestion.wl || 0))
      this.windowMode = options.source || 'metadata-default'
      this.windowSource = this.volumeInfo?.windowSource || this.volumeInfo?.intensity?.windowSource || this.windowMode
      this.syncWindowToActiveViewport()
      if (options.save !== false) this.saveWindowForCurrentContext()
    },
    toggleAutoCrop() {
      this.autoCropEnabled = !this.autoCropEnabled
      this.refresh3d++
    },
    applyLumbarLayout() {
      if (!this.isLumbarStudy) return
      this.viewerLayoutMode = 'lumbar'
      this.activeViewport = { plane: 'sagittal', index: this.xIndex }
    },
    resetLumbarDisplay() {
      if (!this.isLumbarStudy) {
        this.applyDefaultWindowPresetOnce(true)
        this.ensureActiveToolsMatchAnatomy()
        return
      }
      this.applyWindowPreset(this.volumeInfo?.isHu === false ? 'lumbarBone' : 'lumbarBone')
      if (this.volumeInfo?.isHu === false) this.applyAutoWindow()
      this.autoCropEnabled = true
      this.applyLumbarLayout()
      this.refresh3d++
    },
    ensureActiveToolsMatchAnatomy() {
      if (this.isLumbarStudy) return
      if (LUMBAR_ONLY_WINDOW_PRESETS.includes(this.windowPreset)) {
        this.applyDefaultWindowPresetOnce(true)
      }
      if (this.viewerLayoutMode === 'lumbar') {
        this.viewerLayoutMode = 'diagnostic'
      }
      this.autoCropEnabled = false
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
      if (mode === 'lumbar' && !this.isLumbarStudy) {
        this.viewerLayoutMode = 'diagnostic'
        return
      }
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
      this.applyDefaultWindowPresetOnce(true)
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
      this.ensureActiveToolsMatchAnatomy()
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
    lumbarClinicalContext() {
      const record = this.currentRecord || {}
      const fields = ['chiefComplaint', 'presentIllness', 'pastHistory', 'diagnosis', 'presentTreat', 'proposal', 'note']
      const keywords = ['腰痛', '腰疼', '下肢麻木', '腿麻', '坐骨神经痛', '椎间盘突出', '椎管狭窄', '脊柱', '腰椎']
      const snippets = []
      fields.forEach((field) => {
        const text = String(record[field] || '').trim()
        if (text && keywords.some((keyword) => text.includes(keyword))) {
          snippets.push({ field, text })
        }
      })
      return snippets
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
        sourceType: this.currentStudy?.sourceType || this.selectedCase?.sourceType || this.volumeInfo?.sourceType || 'dicom',
        bodyPart: this.currentStudy?.bodyPart || this.selectedCase?.bodyPart || '',
        imageFilePath: this.currentStudy?.filePath || this.currentStudy?.studyPath || this.selectedCase?.path || '',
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
          intensityMin: this.volumeInfo.intensityMin,
          intensityMax: this.volumeInfo.intensityMax,
          intensity: this.volumeInfo.intensity,
          isHu: this.volumeInfo.isHu,
          windowSource: this.volumeInfo.windowSource,
          windowSuggestion: this.volumeInfo.windowSuggestion,
          labelLike: this.volumeInfo.labelLike,
          warnings: this.volumeInfo.warnings,
          sourceType: this.volumeInfo.sourceType,
          filePath: this.volumeInfo.filePath,
          affineFallback: this.volumeInfo.affineFallback
        } : null,
        window: {
          ww: this.ww,
          wl: this.wl,
          preset: this.windowPreset,
          source: this.windowSource,
          autoWindow: this.autoWindowEnabled
        },
        mainView: this.activeViewport?.plane || 'axial',
        autoCrop: this.autoCropEnabled,
        lumbarMode: this.isLumbarStudy,
        lumbarClinicalContext: this.lumbarClinicalContext(),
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
      if (!this.pythonReady || !this.currentInputPath || !this.volumeInfo || this.volumeInfo.missingOriginalCt || this.volumeInfo.labelLike || this.volumeInfo.volumeType === 'label_map') {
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
        const dataUrl = await this.fetchVisionDataUrl(url)
        images.push({
          view: item.view,
          sliceIndex: item.index,
          sliceCount: item.count,
          role: item.role,
          windowWidth: this.ww,
          windowLevel: this.wl,
          windowPreset: this.windowPreset,
          mimeType: 'image/png',
          dataUrl,
          overlay: false,
          note: item.note
        })
      }
      if (this.isLumbarStudy && this.overlayMaskPath) {
        const overlayUrl = imageUrl(this.pythonBase, '/api/volume/slice.png', {
          ...common,
          plane: 'sagittal',
          index: this.xIndex,
          overlayMaskPath: this.overlayMaskPath
        })
        try {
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
      if (!response.ok) {
        throw new Error(`影像切片准备失败：HTTP ${response.status}`)
      }
      const blob = await response.blob()
      if (!blob.type.startsWith('image/')) {
        throw new Error('影像切片准备失败：返回内容不是图片')
      }
      if (blob.size > 2_000_000) {
        throw new Error('影像切片超过 AI 分析大小限制')
      }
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
        sequence: this.selectedSequence || ''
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
