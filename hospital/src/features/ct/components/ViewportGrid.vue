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
    <ImageViewport class="volume-card" title="3D Volume 三维重建" :subtitle="store.viewerMode === 'plotly' ? 'Interactive' : 'Static'">
      <div class="volume-toolbar">
        <el-segmented v-model="store.viewerMode" :options="viewerModeOptions" />
        <el-button :icon="FullScreen" @click="store.openVolumeImmersive">最大化</el-button>
        <el-button :icon="Refresh" :loading="loading3d" @click="manualRender3d">生成/刷新</el-button>
      </div>
      <div v-if="effective3dMode === 'plotly' && store.render3dRequested" class="volume-stage">
        <iframe v-if="plotly3dObjectUrl" ref="volumeFrame" class="volume-frame" :key="plotly3dObjectUrl" :src="plotly3dObjectUrl" title="Interactive 3D CT viewer" @load="resizeIframe" />
        <div v-else-if="loading3d" class="viewport-empty">正在生成三维重建，请稍候</div>
      </div>
      <img v-else-if="store.render3dRequested && static3dObjectUrl" :src="static3dObjectUrl" alt="Static 3D preview" />
      <div v-else-if="loading3d" class="viewport-empty">正在生成三维重建，请稍候</div>
      <div v-else-if="render3dError" class="viewport-empty">
        <span>{{ render3dError }}</span>
        <el-button size="small" :icon="Refresh" @click="manualRender3d">重新生成</el-button>
      </div>
      <div v-else class="viewport-empty">{{ store.currentInputPath ? '三视图加载后将自动生成 3D' : '请选择病例' }}</div>
    </ImageViewport>
  </section>
  <teleport to="body">
    <div v-if="store.isVolumeImmersive" class="volume-immersive">
      <header class="volume-immersive-header">
        <div>
          <strong>3D Volume 三维重建</strong>
          <span>{{ store.selectedCase?.id || '未选择病例' }} / {{ store.selectedSequence || '未选择序列' }}</span>
        </div>
        <div class="volume-immersive-actions">
          <el-segmented v-model="store.viewerMode" :options="viewerModeOptions" />
          <el-button @click="manualRender3d">重置视角</el-button>
          <el-button :icon="Refresh" :loading="loading3d" @click="manualRender3d">刷新</el-button>
          <el-button type="primary" @click="store.closeVolumeImmersive">还原</el-button>
        </div>
      </header>
      <main class="volume-immersive-stage">
        <iframe
          v-if="effective3dMode === 'plotly' && store.currentInputPath && store.render3dRequested"
          class="volume-frame"
          :key="`immersive-${plotly3dObjectUrl}`"
          :src="plotly3dObjectUrl"
          title="Immersive interactive 3D CT viewer"
          @load="resizeIframe"
        />
        <img v-else-if="store.render3dRequested && static3dObjectUrl" :src="static3dObjectUrl" alt="Immersive static 3D preview" />
        <div v-else-if="loading3d" class="viewport-empty">正在生成三维重建，请稍候</div>
        <div v-else-if="render3dError" class="viewport-empty">{{ render3dError }}</div>
        <div v-else class="viewport-empty">请选择病例</div>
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
let activeStatic3dObjectUrl = ''
let activePlotly3dObjectUrl = ''
let staticAbortController = null
let plotlyAbortController = null
let autoRenderTimer = null
let renderRequestId = 0

const viewerModeOptions = [
  { label: '交互3D', value: 'plotly' },
  { label: '静态3D', value: 'static' }
]

const effective3dMode = computed(() => (renderFallbackToStatic.value ? 'static' : store.viewerMode))

const renderReadyKey = computed(() => {
  if (!store.pythonReady || !store.currentInputPath || !store.volumeInfo?.shape?.every((item) => Number(item) > 0)) return ''
  return [
    store.volumeLoadToken,
    store.currentInputPath,
    store.selectedSequence || '',
    store.volumeInfo.shape.join('x')
  ].join('|')
})

const baseSliceParams = computed(() => ({
  inputPath: store.currentInputPath,
  filterMode: store.filterMode,
  variance: store.variance,
  resultMode: store.resultMode,
  edgeMethod: 'sobel',
  edgeThreshold: 80,
  overlayMaskPath: store.overlayMaskPath,
  autoWindow: store.autoWindowEnabled,
  autoCrop: store.autoCropEnabled
}))

const static3dUrl = computed(() => {
  if (!store.render3dRequested || effective3dMode.value !== 'static' || !store.pythonReady || !store.currentInputPath) return ''
  return imageUrl(store.pythonBase, '/api/render/static-3d.png', {
    inputPath: store.currentInputPath,
    maskPath: store.overlayMaskPath,
    boneIso: 450,
    softIso: 80,
    softOpacity: 0.22,
    background: '#0a0e14',
    cache: store.refresh3d
  })
})

const plotly3dUrl = computed(() => {
  if (!store.render3dRequested || effective3dMode.value !== 'plotly' || !store.pythonReady || !store.currentInputPath) return ''
  return imageUrl(store.pythonBase, '/api/render/plotly-3d.html', {
    inputPath: store.currentInputPath,
    maskPath: store.overlayMaskPath,
    boneIso: 450,
    softIso: 80,
    softOpacity: 0.22,
    background: '#0a0e14',
    zIndex: store.zIndex,
    yIndex: store.yIndex,
    xIndex: store.xIndex,
    cache: store.refresh3d
  })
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
}

function manualRender3d() {
  resetRenderState()
  store.request3dRender()
}

function planeUrl(plane, index) {
  if (!canRequestSlice(plane, index)) return ''
  const window = store.syncEnabled ? { ww: store.ww, wl: store.wl } : (store.windowByPlane[plane] || { ww: store.ww, wl: store.wl })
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

async function resolveObjectUrl(sourceUrl, targetRef, kind) {
  const requestId = ++renderRequestId
  const controllerRef = kind === 'static' ? 'static' : 'plotly'
  if (controllerRef === 'static') {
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
  loading3d.value = true
  try {
    const objectUrl = await fetchObjectUrl(sourceUrl, kind === 'plotly' ? 'text/html' : 'image/png', {
      signal: kind === 'static' ? staticAbortController.signal : plotlyAbortController.signal,
      requestKey: `${kind}:${sourceUrl}`,
      timeout: 90000
    })
    if (requestId !== renderRequestId || requestVolumeToken !== store.volumeLoadToken || requestInputPath !== store.currentInputPath) {
      URL.revokeObjectURL(objectUrl)
      return
    }
    if (kind === 'static') {
      activeStatic3dObjectUrl = objectUrl
      static3dObjectUrl.value = objectUrl
    } else {
      activePlotly3dObjectUrl = objectUrl
      plotly3dObjectUrl.value = objectUrl
    }
  } catch (error) {
    if (isRequestCanceled(error)) return
    const message = error?.response?.data?.detail || error?.response?.data?.message || error?.message || '三维重建失败'
    console.warn('[ct] 3d fetch failed', { kind, url: sourceUrl, status: error?.response?.status, message })
    if (requestId !== renderRequestId || requestVolumeToken !== store.volumeLoadToken || requestInputPath !== store.currentInputPath) return
    if (kind === 'plotly') {
      renderFallbackToStatic.value = true
      loading3d.value = true
      nextTick(() => {
        if (requestVolumeToken === store.volumeLoadToken && requestInputPath === store.currentInputPath) {
          resolveObjectUrl(static3dUrl.value, 'static')
        }
      })
      return
    }
    render3dError.value = `三维重建失败：${message}`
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

watch(static3dUrl, (url) => resolveObjectUrl(url, static3dObjectUrl, 'static'), { immediate: true })
watch(plotly3dUrl, (url) => resolveObjectUrl(url, plotly3dObjectUrl, 'plotly'), { immediate: true })

watch(
  renderReadyKey,
  (key) => {
    if (autoRenderTimer) {
      clearTimeout(autoRenderTimer)
      autoRenderTimer = null
    }
    resetRenderState()
    if (!key) return
    autoRenderTimer = window.setTimeout(() => {
      if (key !== renderReadyKey.value) return
      store.request3dRender()
    }, 500)
  },
  { immediate: true }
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
  () => [store.ww, store.wl, store.activeViewport.plane, store.syncEnabled],
  () => store.syncWindowToActiveViewport()
)

onBeforeUnmount(() => {
  if (autoRenderTimer) clearTimeout(autoRenderTimer)
  staticAbortController?.abort('3d-static-unmount')
  plotlyAbortController?.abort('3d-plotly-unmount')
  window.removeEventListener('keydown', handleKeydown)
  if (activeStatic3dObjectUrl) URL.revokeObjectURL(activeStatic3dObjectUrl)
  if (activePlotly3dObjectUrl) URL.revokeObjectURL(activePlotly3dObjectUrl)
})
</script>
