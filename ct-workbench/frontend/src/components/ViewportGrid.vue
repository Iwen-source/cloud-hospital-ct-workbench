<template>
  <section class="viewport-grid viewer-layout" :class="[store.viewerLayoutMode, `active-${store.activeViewport.plane}`]">
    <ImageViewport class="axial-card viewport-axial" title="Axial 轴位" :subtitle="`Im: ${store.zIndex}/${store.zMax}`" :src="planeUrl('axial', store.zIndex)" />
    <ImageViewport class="coronal-card viewport-coronal" title="Coronal 冠状位" :subtitle="`Im: ${store.yIndex}/${store.yMax}`" :src="planeUrl('coronal', store.yIndex)" />
    <ImageViewport class="sagittal-card viewport-sagittal" title="Sagittal 矢状位" :subtitle="`Im: ${store.xIndex}/${store.xMax}`" :src="planeUrl('sagittal', store.xIndex)" />
    <section class="mpr-control-strip" v-if="store.volumeInfo && store.linkEnabled">
      <div class="mpr-control-header">
        <div>
          <h3>影像联动调节</h3>
          <p>用于调整冠状位和矢状位参考切片位置</p>
        </div>
      </div>
      <div class="mpr-slider-grid">
        <div class="mpr-slider-item">
          <div class="slider-row-header">
            <span>冠状位切片</span>
            <span class="slider-value">{{ store.yIndex }} / {{ store.yMax }}</span>
          </div>
          <el-slider v-model="store.yIndex" :min="0" :max="store.yMax" :step="1" />
          <div class="slider-desc">调整前后方向参考层面，便于对照轴位与冠状位影像。</div>
        </div>
        <div class="mpr-slider-item">
          <div class="slider-row-header">
            <span>矢状位切片</span>
            <span class="slider-value">{{ store.xIndex }} / {{ store.xMax }}</span>
          </div>
          <el-slider v-model="store.xIndex" :min="0" :max="store.xMax" :step="1" />
          <div class="slider-desc">调整左右方向参考层面，便于观察侧向连续位置。</div>
        </div>
      </div>
    </section>
    <ImageViewport class="volume-card" title="3D Volume 三维重建" :subtitle="volumeSubtitle">
      <div class="volume-toolbar">
        <el-segmented v-model="store.viewerMode" :options="viewerModeOptions" />
        <el-select v-model="renderMode" class="volume-toolbar-select" size="small" title="重建类型">
          <el-option v-for="item in renderModeOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-select v-model="renderQuality" class="volume-toolbar-select" size="small" title="重建质量">
          <el-option v-for="item in renderQualityOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-button :icon="FullScreen" @click="store.openVolumeImmersive">最大化</el-button>
        <el-button :icon="Refresh" :loading="loading3d" @click="manualRender3d">生成/刷新</el-button>
      </div>
      <div v-if="effective3dMode === 'plotly' && store.render3dRequested" class="volume-stage">
        <iframe v-if="plotly3dObjectUrl" ref="volumeFrame" class="volume-frame" :key="plotly3dObjectUrl" :src="plotly3dObjectUrl" title="Interactive 3D CT viewer" @load="resizeIframe" />
        <div v-else-if="loading3d" class="viewport-empty">{{ reconstructionMessage }}</div>
      </div>
      <img v-else-if="store.render3dRequested && static3dObjectUrl" :src="static3dObjectUrl" alt="Static 3D preview" />
      <div v-else-if="loading3d" class="viewport-empty">{{ reconstructionMessage }}</div>
      <div v-else-if="render3dError" class="viewport-empty">
        <span>{{ render3dError }}</span>
        <el-button size="small" :icon="Refresh" @click="manualRender3d">重新生成</el-button>
      </div>
      <div v-else class="viewport-empty">{{ store.currentInputPath ? '点击生成3D重建' : '请选择病例' }}</div>
    </ImageViewport>
  </section>
  <teleport to="body">
    <div v-if="store.isVolumeImmersive" class="volume-immersive">
      <header class="volume-immersive-header">
        <div>
          <strong>3D Volume 三维重建</strong>
          <span>{{ store.selectedCase?.id || '未选择病例' }} / {{ store.selectedSequence || '未选择序列' }} / {{ volumeSubtitle }}</span>
        </div>
        <div class="volume-immersive-actions">
          <el-segmented v-model="store.viewerMode" :options="viewerModeOptions" />
          <el-select v-model="renderMode" class="volume-toolbar-select" size="small">
            <el-option v-for="item in renderModeOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
          <el-select v-model="renderQuality" class="volume-toolbar-select" size="small">
            <el-option v-for="item in renderQualityOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
          <el-button @click="manualRender3d">重置视角</el-button>
          <el-button :icon="Refresh" :loading="loading3d" @click="manualRender3d">刷新</el-button>
          <el-button type="primary" @click="store.closeVolumeImmersive">还原</el-button>
        </div>
      </header>
      <main class="volume-immersive-stage">
        <iframe
          v-if="effective3dMode === 'plotly' && store.currentInputPath && store.render3dRequested && plotly3dObjectUrl"
          class="volume-frame"
          :key="`immersive-${plotly3dObjectUrl}`"
          :src="plotly3dObjectUrl"
          title="Immersive interactive 3D CT viewer"
          @load="resizeIframe"
        />
        <img v-else-if="store.render3dRequested && static3dObjectUrl" :src="static3dObjectUrl" alt="Immersive static 3D preview" />
        <div v-else-if="loading3d" class="viewport-empty">{{ reconstructionMessage }}</div>
        <div v-else-if="render3dError" class="viewport-empty">{{ render3dError }}</div>
        <div v-else class="viewport-empty">{{ store.currentInputPath ? '点击生成3D重建' : '请选择病例' }}</div>
      </main>
    </div>
  </teleport>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { FullScreen, Refresh } from '@element-plus/icons-vue'
import { fetchObjectUrl, imageUrl, isRequestCanceled } from '../api/client'
import { useWorkstationStore } from '../stores/workstation'
import ImageViewport from './ImageViewport.vue'

const store = useWorkstationStore()
const volumeFrame = ref(null)
const static3dObjectUrl = ref('')
const plotly3dObjectUrl = ref('')
const loading3d = ref(false)
const render3dError = ref('')
const renderFallbackToStatic = ref(false)
const renderMode = ref('auto')
const renderQuality = ref('standard')
const reconstructionState = ref({
  requestId: '',
  status: 'idle',
  progress: 0,
  mode: 'surface',
  quality: 'standard',
  errorMessage: ''
})
const renderWindow = ref({
  ww: store.ww,
  wl: store.wl,
  windowByPlane: store.windowByPlane
})
let windowRenderTimer = 0
let activeStatic3dObjectUrl = ''
let activePlotly3dObjectUrl = ''
let staticAbortController = null
let plotlyAbortController = null
let renderRequestId = 0

const viewerModeOptions = [
  { label: '交互3D', value: 'plotly' },
  { label: '静态3D', value: 'static' }
]
const renderModeOptions = [
  { label: '自动', value: 'auto' },
  { label: '骨骼', value: 'bone' },
  { label: '肺部', value: 'lung' },
  { label: '软组织', value: 'soft' },
  { label: '颅骨', value: 'skull' },
  { label: '体绘制', value: 'volume' }
]
const renderQualityOptions = [
  { label: '快速预览', value: 'preview' },
  { label: '标准', value: 'standard' },
  { label: '高质量', value: 'high' }
]

const effective3dMode = computed(() => (renderFallbackToStatic.value ? 'static' : store.viewerMode))
const volumeSubtitle = computed(() => {
  const mode = viewerModeOptions.find((item) => item.value === effective3dMode.value)?.label || '3D'
  const type = renderModeOptions.find((item) => item.value === renderMode.value)?.label || '自动'
  const quality = renderQualityOptions.find((item) => item.value === renderQuality.value)?.label || '标准'
  return `${mode} / ${type} / ${quality}`
})
const reconstructionMessage = computed(() => {
  if (reconstructionState.value.errorMessage) return reconstructionState.value.errorMessage
  if (renderFallbackToStatic.value && loading3d.value) return '交互3D生成失败，正在切换静态/MIP预览'
  if (reconstructionState.value.status === 'loading-model') return '正在加载三维模型'
  if (reconstructionState.value.status === 'generating') return renderQuality.value === 'high' ? '正在生成高质量三维重建，请稍候' : '正在生成三维重建，请稍候'
  if (reconstructionState.value.status === 'preparing') return '三维数据准备中'
  return '正在生成三维重建，请稍候'
})

const baseSliceParams = computed(() => ({
  inputPath: store.currentInputPath,
  caseId: store.selectedCase?.id || '',
  seriesId: store.selectedSequence || store.currentStudy?.studyId || '',
  filterMode: store.filterMode,
  variance: store.variance,
  resultMode: store.resultMode,
  edgeMethod: 'sobel',
  edgeThreshold: 80,
  overlayMaskPath: store.overlayMaskPath,
  autoWindow: store.autoWindowEnabled,
  autoCrop: store.autoCropEnabled
}))

const static3dUrl = computed(() => imageUrl(store.pythonBase, '/api/render/static-3d.png', {
  inputPath: store.currentInputPath,
  caseId: store.selectedCase?.id || '',
  seriesId: store.selectedSequence || store.currentStudy?.studyId || '',
  maskPath: store.overlayMaskPath,
  boneIso: 450,
  softIso: 80,
  softOpacity: 0.22,
  renderMode: renderMode.value,
  quality: renderQuality.value,
  background: '#0a0e14',
  v: `${store.volumeInfo?.resolvedCtPath || store.currentInputPath}-${store.volumeInfo?.sourceVersion || ''}-${store.refresh3d}-${renderMode.value}-${renderQuality.value}`
}))

const guardedStatic3dUrl = computed(() => {
  if (!store.render3dRequested || effective3dMode.value !== 'static' || !store.pythonReady || !store.currentInputPath || !store.volumeInfo) return ''
  return static3dUrl.value
})

const plotly3dUrl = computed(() => imageUrl(store.pythonBase, '/api/render/plotly-3d.html', {
  inputPath: store.currentInputPath,
  caseId: store.selectedCase?.id || '',
  seriesId: store.selectedSequence || store.currentStudy?.studyId || '',
  maskPath: store.overlayMaskPath,
  boneIso: 450,
  softIso: 80,
  softOpacity: 0.22,
  renderMode: renderMode.value,
  quality: renderQuality.value,
  background: '#0a0e14',
  v: `${store.volumeInfo?.resolvedCtPath || store.currentInputPath}-${store.volumeInfo?.sourceVersion || ''}-${store.refresh3d}-${renderMode.value}-${renderQuality.value}`
}))

const guardedPlotly3dUrl = computed(() => {
  if (!store.render3dRequested || effective3dMode.value !== 'plotly' || !store.pythonReady || !store.currentInputPath || !store.volumeInfo) return ''
  return plotly3dUrl.value
})

function clearRenderObject(kind) {
  const activeUrl = kind === 'static' ? activeStatic3dObjectUrl : activePlotly3dObjectUrl
  if (activeUrl) URL.revokeObjectURL(activeUrl)
  if (kind === 'static') {
    activeStatic3dObjectUrl = ''
    static3dObjectUrl.value = ''
  } else {
    activePlotly3dObjectUrl = ''
    plotly3dObjectUrl.value = ''
  }
}

function resetRenderState() {
  renderRequestId += 1
  staticAbortController?.abort('3d-reset')
  plotlyAbortController?.abort('3d-reset')
  clearRenderObject('static')
  clearRenderObject('plotly')
  render3dError.value = ''
  renderFallbackToStatic.value = false
  loading3d.value = false
  reconstructionState.value = {
    requestId: '',
    status: 'idle',
    progress: 0,
    mode: 'surface',
    quality: renderQuality.value,
    errorMessage: ''
  }
}

function manualRender3d() {
  resetRenderState()
  reconstructionState.value.status = 'preparing'
  store.request3dRender()
}

function planeUrl(plane, index) {
  if (!canRequestSlice(plane, index)) return ''
  if (store.volumeInfo?.missingOriginalCt) return ''
  const window = store.syncEnabled
    ? { ww: renderWindow.value.ww, wl: renderWindow.value.wl }
    : (renderWindow.value.windowByPlane?.[plane] || { ww: renderWindow.value.ww, wl: renderWindow.value.wl })
  return imageUrl(store.pythonBase, '/api/volume/slice.png', {
    ...baseSliceParams.value,
    ww: window.ww,
    wl: window.wl,
    plane,
    index
  })
}

function canRequestSlice(plane, index) {
  if (!store.pythonReady || !store.currentInputPath || !store.volumeInfo?.shape) return false
  if (!['axial', 'coronal', 'sagittal'].includes(plane)) return false
  const numericIndex = Number(index)
  if (!Number.isInteger(numericIndex)) return false
  const maxByPlane = { axial: store.zMax, coronal: store.yMax, sagittal: store.xMax }
  return numericIndex >= 0 && numericIndex <= maxByPlane[plane]
}

async function resolveObjectUrl(sourceUrl, kind) {
  const requestId = ++renderRequestId
  if (kind === 'static') {
    staticAbortController?.abort('3d-static-changed')
    staticAbortController = new AbortController()
  } else {
    plotlyAbortController?.abort('3d-plotly-changed')
    plotlyAbortController = new AbortController()
  }
  clearRenderObject(kind)
  if (!sourceUrl || !store.pythonReady || !store.currentInputPath) return
  const requestInputPath = store.currentInputPath
  const requestVolumeToken = store.volumeLoadToken
  render3dError.value = ''
  reconstructionState.value = {
    requestId: `${kind}-${requestId}`,
    status: 'generating',
    progress: 30,
    mode: renderMode.value === 'volume' ? 'mip' : 'surface',
    quality: renderQuality.value,
    errorMessage: ''
  }
  loading3d.value = true
  try {
    const objectUrl = await fetchObjectUrl(sourceUrl, kind === 'plotly' ? 'text/html' : 'image/png', {
      signal: kind === 'static' ? staticAbortController.signal : plotlyAbortController.signal,
      timeout: 90000
    })
    if (requestId !== renderRequestId || requestVolumeToken !== store.volumeLoadToken || requestInputPath !== store.currentInputPath) {
      URL.revokeObjectURL(objectUrl)
      return
    }
    reconstructionState.value.status = 'loading-model'
    if (kind === 'static') {
      activeStatic3dObjectUrl = objectUrl
      static3dObjectUrl.value = objectUrl
    } else {
      activePlotly3dObjectUrl = objectUrl
      plotly3dObjectUrl.value = objectUrl
    }
    reconstructionState.value.status = 'ready'
    reconstructionState.value.progress = 100
  } catch (error) {
    if (isRequestCanceled(error)) {
      reconstructionState.value.status = 'cancelled'
      return
    }
    const message = error?.response?.data?.detail || error?.response?.data?.message || error?.message || '三维重建失败'
    console.warn('[ct] 3d fetch failed', { kind, status: error?.response?.status, message })
    if (requestId !== renderRequestId || requestVolumeToken !== store.volumeLoadToken || requestInputPath !== store.currentInputPath) return
    if (kind === 'plotly') {
      renderFallbackToStatic.value = true
      reconstructionState.value.errorMessage = '交互3D生成失败，正在切换静态/MIP预览'
      loading3d.value = true
      nextTick(() => {
        if (requestVolumeToken === store.volumeLoadToken && requestInputPath === store.currentInputPath) {
          resolveObjectUrl(static3dUrl.value, 'static')
        }
      })
      return
    }
    render3dError.value = `三维重建失败：${message}`
    reconstructionState.value.status = 'error'
    reconstructionState.value.errorMessage = render3dError.value
  } finally {
    if (requestId === renderRequestId) loading3d.value = false
  }
}

function resizeIframe(event) {
  setTimeout(() => {
    try {
      event?.target?.contentWindow?.dispatchEvent(new Event('resize'))
    } catch {
      // Cross-origin iframe access can be blocked; CSS and Python autosize still keep dimensions stable.
    }
  }, 120)
}

function resizeMainVolumeFrame() {
  nextTick(() => {
    requestAnimationFrame(() => {
      setTimeout(() => {
        try {
          volumeFrame.value?.contentWindow?.dispatchEvent(new Event('resize'))
        } catch {
          // Cross-origin iframe access can be blocked; the iframe still keeps its CSS size.
        }
      }, 80)
    })
  })
}

function handleKeydown(event) {
  if (event.key === 'Escape' && store.isVolumeImmersive) {
    store.closeVolumeImmersive()
  }
}

onMounted(() => {
  window.addEventListener('keydown', handleKeydown)
})

watch(
  () => store.assistantPanelVisible,
  resizeMainVolumeFrame
)

watch(guardedStatic3dUrl, (url) => resolveObjectUrl(url, 'static'), { immediate: true })
watch(guardedPlotly3dUrl, (url) => resolveObjectUrl(url, 'plotly'), { immediate: true })

watch(
  () => store.volumeLoadToken,
  resetRenderState
)

watch(
  () => store.viewerMode,
  () => {
    renderFallbackToStatic.value = false
    render3dError.value = ''
    if (store.render3dRequested) store.request3dRender()
  }
)

watch(
  () => [renderMode.value, renderQuality.value],
  () => {
    renderFallbackToStatic.value = false
    render3dError.value = ''
    if (store.render3dRequested) manualRender3d()
  }
)

watch(
  () => [store.ww, store.wl, store.activeViewport.plane, store.syncEnabled],
  () => {
    store.syncWindowToActiveViewport()
    window.clearTimeout(windowRenderTimer)
    windowRenderTimer = window.setTimeout(() => {
      renderWindow.value = {
        ww: store.ww,
        wl: store.wl,
        windowByPlane: store.windowByPlane
      }
    }, 80)
  },
  { deep: true }
)

onBeforeUnmount(() => {
  window.clearTimeout(windowRenderTimer)
  staticAbortController?.abort('3d-static-unmount')
  plotlyAbortController?.abort('3d-plotly-unmount')
  window.removeEventListener('keydown', handleKeydown)
  clearRenderObject('static')
  clearRenderObject('plotly')
})
</script>
