<template>
  <figure class="image-viewport">
    <div class="viewport-meta">
      <strong>{{ title }}</strong>
      <span>{{ subtitle }}</span>
    </div>
    <slot>
      <div
        v-if="src"
        ref="containerRef"
        class="viewport-container"
        :class="{ 'tool-active': store.activeImageTool }"
        @pointerdown="handlePointerDown"
        @pointermove="handlePointerMove"
        @pointerup="handlePointerUp"
        @pointerleave="handlePointerUp"
        @dblclick="handleDoubleClick"
      >
        <img ref="imageRef" :src="resolvedSrc" :alt="title" @load="syncCanvasSize" />
        <canvas ref="toolCanvasRef" class="tool-layer"></canvas>
        <canvas ref="annotationCanvasRef" class="annotation-layer"></canvas>
        <canvas ref="aiCanvasRef" class="ai-layer"></canvas>
        <canvas ref="lesionCanvasRef" class="lesion-layer"></canvas>
      </div>
      <div v-else class="viewport-empty">
        <strong>{{ emptyTitle }}</strong>
        <span v-if="emptyDetail">{{ emptyDetail }}</span>
      </div>
    </slot>
    <div v-if="store.showImageInfo" class="viewport-footer">
      <span>WW {{ viewportWindow.ww }} / WL {{ viewportWindow.wl }}</span>
      <span v-if="store.volumeInfo?.spacing">Spacing {{ spacingText }}</span>
    </div>
  </figure>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchObjectUrl, isRequestCanceled } from '../api/client'
import { drawBoundingBox, drawRiskTag } from '../modules/ai/aiOverlayEngine'
import { getCachedSliceObjectUrl, putCachedSliceObjectUrl } from '../modules/imaging/sliceObjectUrlCache'
import { toolEngine } from '../modules/tools/ToolEngine'
import { useToolStore } from '../modules/tools/toolStore'
import { useWorkstationStore } from '../stores/workstation'

const props = defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: '' },
  src: { type: String, default: '' }
})

const store = useWorkstationStore()
const toolStore = useToolStore()
const containerRef = ref(null)
const imageRef = ref(null)
const toolCanvasRef = ref(null)
const annotationCanvasRef = ref(null)
const aiCanvasRef = ref(null)
const lesionCanvasRef = ref(null)
const resolvedSrc = ref('')
const spacingText = computed(() => (store.volumeInfo?.spacing || []).map((item) => Number(item).toFixed(2)).join(' x '))
const emptyTitle = computed(() => {
  if (store.imageLoadState.status === 'metadata-loading' || store.imageLoadState.status === 'volume-loading') return '影像加载中'
  if (store.imageLoadState.status === 'error') return '影像加载失败'
  if (store.imageLoadState.status === 'cancelled') return '影像加载已取消'
  return '暂无影像'
})
const emptyDetail = computed(() => {
  if (store.imageLoadState.status === 'metadata-loading') return '正在读取影像元数据'
  if (store.imageLoadState.status === 'volume-loading') return '正在准备切片'
  if (store.imageLoadState.errorMessage) return store.imageLoadState.errorMessage
  return ''
})
const viewportWindow = computed(() => {
  const plane = viewportContext.value.plane
  return store.syncEnabled ? { ww: store.ww, wl: store.wl } : (store.windowByPlane[plane] || { ww: store.ww, wl: store.wl })
})
const interactionState = ref({
  points: [],
  drawing: false,
  draft: null,
  hoverPoint: null
})
const windowDragState = ref({
  active: false,
  startX: 0,
  startY: 0,
  startWw: 80,
  startWl: 40
})

let resizeObserver
let sourceAbortController = null
let activeCacheKey = ''
let windowDragRaf = 0
let pendingWindowDrag = null

function clearObjectUrl() {
  activeCacheKey = ''
  resolvedSrc.value = ''
}

async function resolveSource() {
  sourceAbortController?.abort('viewport-source-changed')
  sourceAbortController = new AbortController()
  clearObjectUrl()
  if (!props.src) return
  activeCacheKey = props.src
  const cachedUrl = getCachedSliceObjectUrl(props.src)
  if (cachedUrl) {
    resolvedSrc.value = cachedUrl
    return
  }
  try {
    const objectUrl = await fetchObjectUrl(props.src, 'image/png', {
      signal: sourceAbortController.signal,
      timeout: 30000
    })
    if (sourceAbortController.signal.aborted || activeCacheKey !== props.src) {
      URL.revokeObjectURL(objectUrl)
      return
    }
    putCachedSliceObjectUrl(props.src, objectUrl)
    resolvedSrc.value = objectUrl
  } catch (error) {
    if (isRequestCanceled(error)) return
    console.warn('[ct] slice image fetch failed', {
      url: props.src,
      status: error?.response?.status,
      message: error?.message
    })
  }
}

const viewportContext = computed(() => ({
  viewportId: props.title,
  plane: props.title.split(' ')[0]?.toLowerCase(),
  index: Number(props.subtitle.match(/\d+/)?.[0] || 0),
  canvas: toolCanvasRef.value,
  image: imageRef.value
}))

function syncCanvasSize() {
  nextTick(() => {
    const container = containerRef.value
    if (!container) return
    const rect = container.getBoundingClientRect()
    ;[toolCanvasRef.value, annotationCanvasRef.value, aiCanvasRef.value, lesionCanvasRef.value].forEach((canvas) => {
      if (!canvas) return
      canvas.width = Math.max(1, Math.round(rect.width))
      canvas.height = Math.max(1, Math.round(rect.height))
    })
    renderAiOverlayMock()
    renderViewportAnnotations()
  })
}

function clearCanvas(canvas) {
  const ctx = canvas?.getContext?.('2d')
  if (!ctx) return null
  ctx.clearRect(0, 0, canvas.width, canvas.height)
  return ctx
}

function renderAiOverlayMock() {
  const ctx = clearCanvas(aiCanvasRef.value)
  if (!ctx || (toolStore.activeTool !== 'aiOverlay' && !store.showAiOverlay)) return
  const x = Math.max(18, ctx.canvas.width * 0.35)
  const y = Math.max(18, ctx.canvas.height * 0.28)
  drawBoundingBox(ctx, {
    x,
    y,
    w: Math.max(70, ctx.canvas.width * 0.18),
    h: Math.max(52, ctx.canvas.height * 0.16),
    label: 'AI ROI',
    confidence: 0.82
  })
  drawRiskTag(ctx, { x, y: y + Math.max(58, ctx.canvas.height * 0.17) }, 'medium')
  console.debug('[aiOverlayEngine] mock overlay rendered')
}

function canvasPoint(event) {
  const rect = containerRef.value?.getBoundingClientRect()
  const width = Math.max(1, rect?.width || 1)
  const height = Math.max(1, rect?.height || 1)
  const x = Math.min(width, Math.max(0, event.clientX - (rect?.left || 0)))
  const y = Math.min(height, Math.max(0, event.clientY - (rect?.top || 0)))
  return { x, y, xn: x / width, yn: y / height }
}

function toCanvasPoint(point, canvas = annotationCanvasRef.value) {
  return {
    x: point.xn * (canvas?.width || 1),
    y: point.yn * (canvas?.height || 1)
  }
}

function planeSpacing() {
  const spacing = store.volumeInfo?.spacing || []
  const x = Number(spacing[0] || 1)
  const y = Number(spacing[1] || 1)
  const z = Number(spacing[2] || 1)
  if (viewportContext.value.plane === 'coronal') return [x, z]
  if (viewportContext.value.plane === 'sagittal') return [y, z]
  return [x, y]
}

function imagePixelSize() {
  const image = imageRef.value
  return {
    width: Math.max(1, image?.naturalWidth || annotationCanvasRef.value?.width || 1),
    height: Math.max(1, image?.naturalHeight || annotationCanvasRef.value?.height || 1)
  }
}

function distanceLabel(points) {
  const [a, b] = points
  const size = imagePixelSize()
  const [sx, sy] = planeSpacing()
  const dxPx = (b.xn - a.xn) * size.width
  const dyPx = (b.yn - a.yn) * size.height
  const pixelDistance = Math.sqrt(dxPx * dxPx + dyPx * dyPx)
  const mmDistance = Math.sqrt((dxPx * sx) ** 2 + (dyPx * sy) ** 2)
  return `${mmDistance.toFixed(1)} mm / ${pixelDistance.toFixed(0)} px`
}

function angleLabel(points) {
  const [a, b, c] = points
  const ab = { x: a.xn - b.xn, y: a.yn - b.yn }
  const cb = { x: c.xn - b.xn, y: c.yn - b.yn }
  const dot = ab.x * cb.x + ab.y * cb.y
  const mag = Math.hypot(ab.x, ab.y) * Math.hypot(cb.x, cb.y)
  const value = Math.acos(Math.min(1, Math.max(-1, dot / Math.max(mag, 0.000001)))) * 180 / Math.PI
  return `${value.toFixed(1)}°`
}

function lineAngle(a, b) {
  return Math.atan2(b.yn - a.yn, b.xn - a.xn) * 180 / Math.PI
}

function cobbLabel(points) {
  const first = lineAngle(points[0], points[1])
  const second = lineAngle(points[2], points[3])
  let value = Math.abs(first - second) % 180
  if (value > 90) value = 180 - value
  return `Cobb ${value.toFixed(1)}°`
}

function roiLabel(points) {
  const [a, b] = points
  const size = imagePixelSize()
  const [sx, sy] = planeSpacing()
  const widthPx = Math.abs((b.xn - a.xn) * size.width)
  const heightPx = Math.abs((b.yn - a.yn) * size.height)
  const area = widthPx * sx * heightPx * sy
  return `ROI ${area.toFixed(1)} mm² / HU 待接入`
}

function baseAnnotation(type, extra = {}) {
  return {
    type,
    plane: viewportContext.value.plane,
    index: viewportContext.value.index,
    viewportId: viewportContext.value.viewportId,
    ...extra
  }
}

function addPointTool(type, point, requiredPoints) {
  store.setActiveViewport(viewportContext.value)
  interactionState.value.points = [...interactionState.value.points, point]
  if (interactionState.value.points.length < requiredPoints) {
    renderViewportAnnotations()
    return
  }
  const points = interactionState.value.points
  const label = type === 'measure' ? distanceLabel(points) : type === 'angle' ? angleLabel(points) : type === 'cobb' ? cobbLabel(points) : ''
  store.addViewportAnnotation(baseAnnotation(type, { points, label }))
  interactionState.value.points = []
  interactionState.value.hoverPoint = null
  renderViewportAnnotations()
}

async function addTextAnnotation(point) {
  try {
    const result = await ElMessageBox.prompt('请输入影像备注', '文本标注', {
      confirmButtonText: '添加',
      cancelButtonText: '取消',
      inputPlaceholder: '例如：可疑低密度灶'
    })
    const text = String(result.value || '').trim()
    if (text) {
      store.addViewportAnnotation(baseAnnotation('text', { points: [point], text }))
    }
  } catch {
    // User cancelled text input.
  }
}

function nearestAnnotationId(point) {
  const canvas = annotationCanvasRef.value
  const click = toCanvasPoint(point, canvas)
  let nearest = null
  for (const annotation of store.annotationsForCurrentCase()) {
    if (annotation.plane !== viewportContext.value.plane || annotation.index !== viewportContext.value.index) continue
    const candidates = annotation.points || []
    for (const candidate of candidates) {
      const pos = toCanvasPoint(candidate, canvas)
      const distance = Math.hypot(pos.x - click.x, pos.y - click.y)
      if (!nearest || distance < nearest.distance) nearest = { id: annotation.id, distance }
    }
  }
  return nearest?.distance <= 44 ? nearest.id : null
}

function handleImageToolPointerDown(event) {
  const tool = store.activeImageTool
  if (!tool) return false
  event.preventDefault()
  try {
    event.currentTarget?.setPointerCapture?.(event.pointerId)
  } catch {
    // Pointer capture is best-effort; viewport interaction still works without it.
  }
  store.setActiveViewport(viewportContext.value)
  const point = canvasPoint(event)

  if (tool === 'measure') addPointTool('measure', point, 2)
  else if (tool === 'annotation') store.addViewportAnnotation(baseAnnotation('annotation', { points: [point], text: `标注 ${store.annotationsForCurrentCase().length + 1}` }))
  else if (tool === 'angle') addPointTool('angle', point, 3)
  else if (tool === 'cobb') addPointTool('cobb', point, 4)
  else if (tool === 'text') addTextAnnotation(point)
  else if (tool === 'arrow') addPointTool('arrow', point, 2)
  else if (tool === 'eraser') {
    const id = nearestAnnotationId(point)
    if (id) store.removeAnnotation(id)
    else ElMessage.info('未命中可删除的标注')
  } else if (tool === 'roi' || tool === 'brush') {
    interactionState.value.drawing = true
    interactionState.value.points = [point]
    interactionState.value.draft = tool === 'brush' ? { type: 'brush', points: [point] } : { type: 'roi', points: [point, point] }
  }
  renderViewportAnnotations()
  return true
}

function handleImageToolPointerMove(event) {
  if (!store.activeImageTool) return false
  store.setActiveViewport(viewportContext.value)
  const point = canvasPoint(event)
  if (!interactionState.value.drawing && interactionState.value.points.length) {
    interactionState.value.hoverPoint = point
    renderViewportAnnotations()
    return true
  }
  if (!interactionState.value.drawing) return false
  if (store.activeImageTool === 'brush') {
    interactionState.value.draft = {
      type: 'brush',
      points: [...(interactionState.value.draft?.points || []), point]
    }
  } else if (store.activeImageTool === 'roi') {
    interactionState.value.draft = { type: 'roi', points: [interactionState.value.points[0], point] }
  }
  renderViewportAnnotations()
  return true
}

function handleImageToolPointerUp(event) {
  if (!store.activeImageTool || !interactionState.value.drawing) return false
  try {
    event.currentTarget?.releasePointerCapture?.(event.pointerId)
  } catch {
    // Pointer may already be released by the browser.
  }
  store.setActiveViewport(viewportContext.value)
  const draft = interactionState.value.draft
  if (draft?.type === 'brush' && draft.points.length > 1) {
    store.addViewportAnnotation(baseAnnotation('brush', { points: draft.points }))
  } else if (draft?.type === 'roi') {
    store.addViewportAnnotation(baseAnnotation('roi', { points: draft.points, label: roiLabel(draft.points) }))
  }
  interactionState.value.drawing = false
  interactionState.value.draft = null
  interactionState.value.points = []
  interactionState.value.hoverPoint = null
  renderViewportAnnotations()
  return true
}

function drawTextBox(ctx, text, x, y) {
  ctx.font = '12px Inter, Arial, sans-serif'
  const width = Math.min(Math.max(42, ctx.measureText(text).width + 12), Math.max(42, ctx.canvas.width - 16))
  const left = Math.min(Math.max(8, x), Math.max(8, ctx.canvas.width - width - 8))
  const top = Math.min(Math.max(20, y), Math.max(20, ctx.canvas.height - 8))
  ctx.fillStyle = 'rgba(3, 105, 161, 0.86)'
  ctx.fillRect(left, top - 18, width, 20)
  ctx.fillStyle = '#ffffff'
  ctx.fillText(text, left + 6, top - 4)
}

function drawArrow(ctx, start, end) {
  ctx.beginPath()
  ctx.moveTo(start.x, start.y)
  ctx.lineTo(end.x, end.y)
  ctx.stroke()
  const angle = Math.atan2(end.y - start.y, end.x - start.x)
  const size = 12
  ctx.beginPath()
  ctx.moveTo(end.x, end.y)
  ctx.lineTo(end.x - size * Math.cos(angle - Math.PI / 6), end.y - size * Math.sin(angle - Math.PI / 6))
  ctx.lineTo(end.x - size * Math.cos(angle + Math.PI / 6), end.y - size * Math.sin(angle + Math.PI / 6))
  ctx.closePath()
  ctx.fill()
}

function drawAnnotation(ctx, annotation, options = {}) {
  const points = (annotation.points || []).map((point) => toCanvasPoint(point, ctx.canvas))
  if (!points.length) return
  ctx.save()
  ctx.lineWidth = options.draft ? 1.5 : 2
  ctx.strokeStyle = options.draft ? '#f59e0b' : '#22d3ee'
  ctx.fillStyle = options.draft ? '#f59e0b' : '#22d3ee'
  ctx.setLineDash(options.draft ? [5, 4] : [])

  if (annotation.type === 'measure') {
    ctx.beginPath()
    ctx.moveTo(points[0].x, points[0].y)
    ctx.lineTo(points[1].x, points[1].y)
    ctx.stroke()
    drawTextBox(ctx, annotation.label || distanceLabel(annotation.points), (points[0].x + points[1].x) / 2 + 6, (points[0].y + points[1].y) / 2)
  } else if (annotation.type === 'annotation') {
    ctx.beginPath()
    ctx.arc(points[0].x, points[0].y, 5, 0, Math.PI * 2)
    ctx.fill()
    drawTextBox(ctx, annotation.text || '标注', points[0].x + 8, points[0].y)
  } else if (annotation.type === 'angle') {
    ctx.beginPath()
    ctx.moveTo(points[0].x, points[0].y)
    ctx.lineTo(points[1].x, points[1].y)
    if (points[2]) ctx.lineTo(points[2].x, points[2].y)
    ctx.stroke()
    if (annotation.points?.length >= 3) {
      drawTextBox(ctx, annotation.label || angleLabel(annotation.points), points[1].x + 8, points[1].y)
    }
  } else if (annotation.type === 'cobb') {
    ctx.strokeStyle = options.draft ? '#f59e0b' : '#a3e635'
    ctx.fillStyle = options.draft ? '#f59e0b' : '#a3e635'
    ctx.beginPath()
    ctx.moveTo(points[0].x, points[0].y)
    ctx.lineTo(points[1].x, points[1].y)
    if (points[2]) {
      ctx.moveTo(points[2].x, points[2].y)
      ctx.lineTo((points[3] || points[2]).x, (points[3] || points[2]).y)
    }
    ctx.stroke()
    if (annotation.points?.length >= 4) {
      drawTextBox(ctx, annotation.label || cobbLabel(annotation.points), points[3].x + 8, points[3].y)
    }
  } else if (annotation.type === 'arrow') {
    drawArrow(ctx, points[0], points[1])
  } else if (annotation.type === 'roi') {
    const x = Math.min(points[0].x, points[1].x)
    const y = Math.min(points[0].y, points[1].y)
    const w = Math.abs(points[1].x - points[0].x)
    const h = Math.abs(points[1].y - points[0].y)
    ctx.strokeRect(x, y, w, h)
    drawTextBox(ctx, annotation.label || roiLabel(annotation.points), x + 6, y + 18)
  } else if (annotation.type === 'text') {
    drawTextBox(ctx, annotation.text || '文本', points[0].x, points[0].y)
  } else if (annotation.type === 'brush') {
    ctx.beginPath()
    points.forEach((point, index) => {
      if (index === 0) ctx.moveTo(point.x, point.y)
      else ctx.lineTo(point.x, point.y)
    })
    ctx.stroke()
  }
  ctx.restore()
}

function renderViewportAnnotations() {
  const ctx = clearCanvas(annotationCanvasRef.value)
  if (!ctx) return
  const plane = viewportContext.value.plane
  const index = viewportContext.value.index
  store.annotationsForCurrentCase()
    .filter((annotation) => annotation.plane === plane && annotation.index === index)
    .forEach((annotation) => drawAnnotation(ctx, annotation))

  interactionState.value.points.forEach((point) => {
    const pos = toCanvasPoint(point, ctx.canvas)
    ctx.save()
    ctx.fillStyle = '#f59e0b'
    ctx.beginPath()
    ctx.arc(pos.x, pos.y, 4, 0, Math.PI * 2)
    ctx.fill()
    ctx.restore()
  })
  if (interactionState.value.hoverPoint && interactionState.value.points.length) {
    const previewPoints = [...interactionState.value.points, interactionState.value.hoverPoint]
    const previewType = store.activeImageTool === 'cobb' ? 'cobb' : store.activeImageTool
    drawAnnotation(ctx, { type: previewType, points: previewPoints }, { draft: true })
  }
  if (interactionState.value.draft) {
    drawAnnotation(ctx, interactionState.value.draft, { draft: true })
  }
  if (store.showImageInfo) {
    ctx.save()
    ctx.font = '12px Inter, Arial, sans-serif'
    ctx.fillStyle = 'rgba(15, 23, 42, 0.68)'
    ctx.fillRect(10, ctx.canvas.height - 48, 205, 34)
    ctx.fillStyle = '#e2e8f0'
    ctx.fillText(`WW ${viewportWindow.value.ww} / WL ${viewportWindow.value.wl}`, 20, ctx.canvas.height - 29)
    ctx.fillText(`Slice ${index} / ${spacingText.value || 'Spacing N/A'}`, 20, ctx.canvas.height - 14)
    ctx.restore()
  }
}

function handlePointerDown(event) {
  if (handleImageToolPointerDown(event)) return
  if (!store.activeImageTool && event.button === 0) {
    event.preventDefault()
    try {
      event.currentTarget?.setPointerCapture?.(event.pointerId)
    } catch {
      // Pointer capture is best-effort.
    }
    store.setActiveViewport(viewportContext.value)
    windowDragState.value = {
      active: true,
      startX: event.clientX,
      startY: event.clientY,
      startWw: store.ww,
      startWl: store.wl
    }
    return
  }
  toolEngine.onPointerDown(toolStore.activeTool, event, viewportContext.value)
}

function handleDoubleClick(event) {
  if (store.activeImageTool !== 'eraser') return
  event.preventDefault()
  store.setActiveViewport(viewportContext.value)
  store.clearCurrentViewportAnnotations()
  ElMessage.success('已清除当前视图标注')
}

function handlePointerMove(event) {
  if (handleImageToolPointerMove(event)) return
  if (windowDragState.value.active) {
    const dx = event.clientX - windowDragState.value.startX
    const dy = event.clientY - windowDragState.value.startY
    pendingWindowDrag = {
      ww: windowDragState.value.startWw + dx * 4,
      wl: windowDragState.value.startWl - dy * 2
    }
    if (!windowDragRaf) {
      windowDragRaf = requestAnimationFrame(() => {
        windowDragRaf = 0
        if (!pendingWindowDrag) return
        store.setWindowValue('ww', pendingWindowDrag.ww)
        store.setWindowValue('wl', pendingWindowDrag.wl)
        pendingWindowDrag = null
      })
    }
    return
  }
  toolEngine.onPointerMove(toolStore.activeTool, event, viewportContext.value)
}

function handlePointerUp(event) {
  try {
    event.currentTarget?.releasePointerCapture?.(event.pointerId)
  } catch {
    // Pointer may already be released by the browser.
  }
  if (handleImageToolPointerUp(event)) return
  if (windowDragState.value.active) {
    windowDragState.value.active = false
    store.saveWindowForCurrentContext()
    return
  }
  toolEngine.onPointerUp(toolStore.activeTool, event, viewportContext.value)
}

onMounted(() => {
  resizeObserver = new ResizeObserver(syncCanvasSize)
  if (containerRef.value) resizeObserver.observe(containerRef.value)
  resolveSource()
  syncCanvasSize()
})

watch(() => props.src, resolveSource)
watch(() => [props.src, toolStore.activeTool, store.activeImageTool, store.annotationRevision, store.ww, store.wl, store.syncEnabled], syncCanvasSize)

onBeforeUnmount(() => {
  sourceAbortController?.abort('viewport-unmount')
  if (windowDragRaf) cancelAnimationFrame(windowDragRaf)
  resizeObserver?.disconnect()
  clearObjectUrl()
})
</script>
